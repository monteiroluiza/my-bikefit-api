package br.com.matheusyure.bikefit.appointment;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class AppointmentDtos {

    private AppointmentDtos() { }

    /** O cliente envia so o horario e as observacoes; preco, status e dono sao definidos pelo servidor. */
    public record RequestAppointmentRequest(
            @NotNull(message = "Escolha um horario.") UUID slotId,
            @Size(max = 1000, message = "Observacoes muito longas (maximo 1000 caracteres).") String clientNotes) { }

    public record ReasonRequest(@Size(max = 500, message = "Motivo muito longo (maximo 500 caracteres).") String reason) { }

    /** Visao do cliente: nunca inclui anotacoes internas do prestador. */
    public record AppointmentResponse(UUID id, String status, Instant startsAt, Instant endsAt, String serviceName,
                                      int durationMinutes, int priceCents, String currency, String clientNotes,
                                      String rejectionReason, String cancellationReason,
                                      Instant createdAt, Instant confirmedAt, Instant cancelledAt) {
        public static AppointmentResponse from(Appointment a) {
            return new AppointmentResponse(a.getId(), a.getStatus().code(), a.getStartsAt(), a.getEndsAt(),
                    a.getServiceNameSnapshot(), a.getDurationMinutesSnapshot(), a.getPriceCentsSnapshot(),
                    a.getCurrency(), a.getClientNotes(), a.getRejectionReason(), a.getCancellationReason(),
                    a.getCreatedAt(), a.getConfirmedAt(), a.getCancelledAt());
        }
    }

    public record ClientInfo(UUID id, String name, String email, String phone) { }

    /** Visao do prestador: inclui dados do cliente e anotacoes internas. */
    public record AdminAppointmentResponse(UUID id, String status, Instant startsAt, Instant endsAt,
                                           String serviceName, int durationMinutes, int priceCents, String currency,
                                           String clientNotes, String internalNotes, String rejectionReason,
                                           String cancellationReason, Instant createdAt, Instant confirmedAt,
                                           Instant cancelledAt, ClientInfo client) {
        public static AdminAppointmentResponse from(Appointment a, ClientInfo client) {
            return new AdminAppointmentResponse(a.getId(), a.getStatus().code(), a.getStartsAt(), a.getEndsAt(),
                    a.getServiceNameSnapshot(), a.getDurationMinutesSnapshot(), a.getPriceCentsSnapshot(),
                    a.getCurrency(), a.getClientNotes(), a.getInternalNotes(), a.getRejectionReason(),
                    a.getCancellationReason(), a.getCreatedAt(), a.getConfirmedAt(), a.getCancelledAt(), client);
        }
    }
}
