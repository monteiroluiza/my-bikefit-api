package br.com.matheusyure.bikefit.availability;

import br.com.matheusyure.bikefit.availability.AvailabilityDtos.CreateSlotRequest;
import br.com.matheusyure.bikefit.availability.AvailabilityDtos.SlotResponse;
import br.com.matheusyure.bikefit.catalog.ServiceOffering;
import br.com.matheusyure.bikefit.catalog.ServiceOfferingRepository;
import br.com.matheusyure.bikefit.common.ApiException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class AvailabilityService {

    private static final Duration MAX_RANGE = Duration.ofDays(92);

    private final AvailabilitySlotRepository slots;
    private final ServiceOfferingRepository services;

    public AvailabilityService(AvailabilitySlotRepository slots, ServiceOfferingRepository services) {
        this.slots = slots;
        this.services = services;
    }

    /**
     * Cadastra um horario. O unico erro de negocio e a sobreposicao com outro horario ja cadastrado.
     * A verificacao previa da mensagem amigavel; a exclusion constraint do banco cobre concorrencia.
     */
    public SlotResponse create(UUID providerId, CreateSlotRequest req) {
        ServiceOffering service = services.findById(req.serviceId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SERVICE_NOT_FOUND", "Servico nao encontrado."));
        if (!service.isActive()) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "SERVICE_INACTIVE", "Este servico esta desativado.");
        }
        Instant start = req.startsAt();
        if (!start.isAfter(Instant.now())) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "PAST_SLOT", "Nao e possivel cadastrar horario no passado.");
        }
        Instant end = start.plus(Duration.ofMinutes(service.getDurationMinutes()));
        if (slots.existsOverlap(providerId, PublicationStatus.PUBLISHED, start, end)) {
            throw overlap();
        }
        try {
            return SlotResponse.from(slots.saveAndFlush(new AvailabilitySlot(providerId, service, start, end)), false);
        } catch (DataIntegrityViolationException e) {
            throw overlap();
        }
    }

    @Transactional
    public SlotResponse unpublish(UUID providerId, UUID slotId) {
        AvailabilitySlot slot = slots.findById(slotId)
                .filter(s -> s.getProviderId().equals(providerId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SLOT_NOT_FOUND", "Horario nao encontrado."));
        if (slot.getPublicationStatus() == PublicationStatus.PUBLISHED) {
            if (slots.hasActiveAppointment(slotId)) {
                throw new ApiException(HttpStatus.CONFLICT, "SLOT_HAS_APPOINTMENT",
                        "Este horario tem um agendamento. Resolva o agendamento antes de remover o horario.");
            }
            slot.unpublish();
        }
        return SlotResponse.from(slot, false);
    }

    /** Calendario do prestador: horarios publicados no periodo, com indicacao de ocupacao. */
    @Transactional(readOnly = true)
    public List<SlotResponse> listForProvider(UUID providerId, Instant from, Instant to) {
        validateRange(from, to);
        List<AvailabilitySlot> found = slots.findInRange(providerId, PublicationStatus.PUBLISHED, from, to);
        Set<UUID> booked = found.isEmpty() ? Set.of()
                : new HashSet<>(slots.findSlotIdsWithActiveAppointment(found.stream().map(AvailabilitySlot::getId).toList()));
        return found.stream().map(s -> SlotResponse.from(s, booked.contains(s.getId()))).toList();
    }

    /** Horarios livres que o cliente pode solicitar. */
    @Transactional(readOnly = true)
    public List<SlotResponse> listFree(Instant from, Instant to) {
        validateRange(from, to);
        return slots.findFree(from, to).stream().map(s -> SlotResponse.from(s, false)).toList();
    }

    private static void validateRange(Instant from, Instant to) {
        if (!to.isAfter(from) || Duration.between(from, to).compareTo(MAX_RANGE) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RANGE",
                    "Periodo invalido: 'to' deve ser depois de 'from', com no maximo 92 dias.");
        }
    }

    private static ApiException overlap() {
        return new ApiException(HttpStatus.CONFLICT, "SLOT_OVERLAP", "Ja existe um horario cadastrado neste periodo.");
    }
}
