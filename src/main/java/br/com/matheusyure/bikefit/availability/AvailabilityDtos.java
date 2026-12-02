package br.com.matheusyure.bikefit.availability;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

public final class AvailabilityDtos {

    private AvailabilityDtos() { }

    /** O termino nao e enviado: e calculado (inicio + duracao do servico). */
    public record CreateSlotRequest(
            @NotNull(message = "Escolha o servico.") UUID serviceId,
            @NotNull(message = "Informe a data e o horario de inicio.") Instant startsAt) { }

    public record SlotResponse(UUID id, UUID serviceId, String serviceName, int durationMinutes,
                               int priceCents, String currency, Instant startsAt, Instant endsAt,
                               String status, boolean booked) {
        public static SlotResponse from(AvailabilitySlot s, boolean booked) {
            return new SlotResponse(s.getId(), s.getService().getId(), s.getService().getName(),
                    s.getService().getDurationMinutes(), s.getService().getPriceCents(),
                    s.getService().getCurrency(), s.getStartsAt(), s.getEndsAt(),
                    s.getPublicationStatus().name().toLowerCase(), booked);
        }
    }
}
