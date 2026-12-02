package br.com.matheusyure.bikefit.appointment;

import br.com.matheusyure.bikefit.appointment.AppointmentDtos.AdminAppointmentResponse;
import br.com.matheusyure.bikefit.appointment.AppointmentDtos.AppointmentResponse;
import br.com.matheusyure.bikefit.appointment.AppointmentDtos.ClientInfo;
import br.com.matheusyure.bikefit.appointment.AppointmentDtos.RequestAppointmentRequest;
import br.com.matheusyure.bikefit.availability.AvailabilitySlot;
import br.com.matheusyure.bikefit.availability.AvailabilitySlotRepository;
import br.com.matheusyure.bikefit.availability.PublicationStatus;
import br.com.matheusyure.bikefit.common.ApiException;
import br.com.matheusyure.bikefit.user.User;
import br.com.matheusyure.bikefit.user.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AppointmentService {

    /** Resultado da solicitacao; replay = true quando a mesma Idempotency-Key ja tinha sido processada. */
    public record Requested(AppointmentResponse appointment, boolean replay) { }

    private final AppointmentRepository appointments;
    private final AppointmentEventRepository events;
    private final AvailabilitySlotRepository slots;
    private final UserRepository users;

    public AppointmentService(AppointmentRepository appointments, AppointmentEventRepository events,
                              AvailabilitySlotRepository slots, UserRepository users) {
        this.appointments = appointments;
        this.events = events;
        this.slots = slots;
        this.users = users;
    }

    /**
     * Cliente solicita um horario. Tudo em uma transacao: a linha do horario e travada, a disponibilidade
     * e verificada e o agendamento nasce "pendente" (que ja ocupa o horario). O indice unico parcial do
     * banco e a ultima barreira contra reserva dupla.
     */
    @Transactional
    public Requested request(UUID clientId, RequestAppointmentRequest req, String idempotencyKey) {
        String key = normalizeKey(idempotencyKey);
        Optional<Appointment> replay = findByKey(clientId, key);
        if (replay.isPresent()) {
            return new Requested(AppointmentResponse.from(replay.get()), true);
        }

        AvailabilitySlot slot = slots.findByIdForUpdate(req.slotId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SLOT_NOT_FOUND", "Horario nao encontrado."));

        // Outra tentativa com a mesma chave pode ter terminado enquanto esperavamos a trava
        replay = findByKey(clientId, key);
        if (replay.isPresent()) {
            return new Requested(AppointmentResponse.from(replay.get()), true);
        }

        boolean available = slot.getPublicationStatus() == PublicationStatus.PUBLISHED
                && slot.getStartsAt().isAfter(Instant.now())
                && slot.getService().isActive()
                && !appointments.existsActiveForSlot(slot.getId(), AppointmentStatus.BLOCKING);
        if (!available) {
            throw unavailable();
        }

        Appointment appointment;
        try {
            appointment = appointments.saveAndFlush(
                    Appointment.request(clientId, slot, clean(req.clientNotes()), key));
        } catch (DataIntegrityViolationException e) {
            throw unavailable();
        }
        events.save(new AppointmentEvent(appointment.getId(), clientId, "CREATED",
                null, AppointmentStatus.PENDING, null));
        return new Requested(AppointmentResponse.from(appointment), false);
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponse> listForClient(UUID clientId) {
        return appointments.findByClientIdOrderByStartsAtDesc(clientId).stream()
                .map(AppointmentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<AdminAppointmentResponse> listForProvider(AppointmentStatus status) {
        List<Appointment> found = status == null
                ? appointments.findAllByOrderByStartsAtDesc()
                : appointments.findByStatusOrderByStartsAtDesc(status);
        Map<UUID, User> clients = users.findAllById(found.stream().map(Appointment::getClientId).distinct().toList())
                .stream().collect(Collectors.toMap(User::getId, Function.identity()));
        return found.stream().map(a -> AdminAppointmentResponse.from(a, clientInfo(clients.get(a.getClientId())))).toList();
    }

    @Transactional
    public AdminAppointmentResponse approve(UUID providerId, UUID id) {
        Appointment a = lock(id);
        if (a.getStatus() != AppointmentStatus.CONFIRMED) { // repetir a aprovacao nao gera novo evento
            requireStatus(a, AppointmentStatus.PENDING);
            if (!a.getStartsAt().isAfter(Instant.now())) {
                throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "PAST_APPOINTMENT",
                        "Este horario ja passou e nao pode mais ser aprovado.");
            }
            AppointmentStatus previous = a.getStatus();
            a.confirm();
            audit(a, providerId, "APPROVED", previous, null);
        }
        return admin(a);
    }

    @Transactional
    public AdminAppointmentResponse reject(UUID providerId, UUID id, String reason) {
        Appointment a = lock(id);
        if (a.getStatus() != AppointmentStatus.REJECTED) {
            requireStatus(a, AppointmentStatus.PENDING);
            AppointmentStatus previous = a.getStatus();
            a.reject(clean(reason));
            audit(a, providerId, "REJECTED", previous, clean(reason));
        }
        return admin(a);
    }

    /** O prestador cancela solicitacoes pendentes ou atendimentos confirmados (o cliente nao cancela na v1). */
    @Transactional
    public AdminAppointmentResponse cancel(UUID providerId, UUID id, String reason) {
        Appointment a = lock(id);
        if (a.getStatus() != AppointmentStatus.CANCELLED) {
            if (a.getStatus() != AppointmentStatus.PENDING && a.getStatus() != AppointmentStatus.CONFIRMED) {
                throw invalidState(a);
            }
            AppointmentStatus previous = a.getStatus();
            a.cancelByProvider(clean(reason));
            audit(a, providerId, "CANCELLED", previous, clean(reason));
        }
        return admin(a);
    }

    private Appointment lock(UUID id) {
        return appointments.findByIdForUpdate(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "APPOINTMENT_NOT_FOUND", "Agendamento nao encontrado."));
    }

    private void requireStatus(Appointment a, AppointmentStatus expected) {
        if (a.getStatus() != expected) {
            throw invalidState(a);
        }
    }

    private void audit(Appointment a, UUID actor, String type, AppointmentStatus previous, String reason) {
        events.save(new AppointmentEvent(a.getId(), actor, type, previous, a.getStatus(), reason));
    }

    private AdminAppointmentResponse admin(Appointment a) {
        return AdminAppointmentResponse.from(a, clientInfo(users.findById(a.getClientId()).orElse(null)));
    }

    private static ClientInfo clientInfo(User u) {
        return u == null ? null : new ClientInfo(u.getId(), u.getName(), u.getEmail(), u.getPhone());
    }

    private Optional<Appointment> findByKey(UUID clientId, String key) {
        return key == null ? Optional.empty() : appointments.findByClientIdAndIdempotencyKey(clientId, key);
    }

    private static String normalizeKey(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        String trimmed = key.trim();
        if (trimmed.length() > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_IDEMPOTENCY_KEY", "Idempotency-Key muito longa.");
        }
        return trimmed;
    }

    private static String clean(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.CONFLICT, "SLOT_UNAVAILABLE",
                "Este horario acabou de ficar indisponivel. Escolha outra opcao.");
    }

    private static ApiException invalidState(Appointment a) {
        return new ApiException(HttpStatus.CONFLICT, "INVALID_STATE",
                "Esta acao nao e possivel para um agendamento " + a.getStatus().code() + ".");
    }
}
