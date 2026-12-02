package br.com.matheusyure.bikefit.catalog;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public final class CatalogDtos {

    private CatalogDtos() { }

    public record ServiceRequest(
            @NotBlank(message = "Informe o nome do servico.") @Size(max = 120, message = "Nome muito longo.") String name,
            @Size(max = 2000, message = "Descricao muito longa.") String description,
            @NotNull(message = "Informe a duracao em minutos.")
            @Min(value = 1, message = "A duracao deve ser maior que zero.")
            @Max(value = 1440, message = "A duracao maxima e de 1440 minutos.") Integer durationMinutes,
            @NotNull(message = "Informe o valor em centavos.")
            @Min(value = 1, message = "O valor deve ser maior que zero.") Integer priceCents) { }

    public record ServiceResponse(UUID id, String name, String description, int durationMinutes,
                                  int priceCents, String currency, boolean active) {
        public static ServiceResponse from(ServiceOffering s) {
            return new ServiceResponse(s.getId(), s.getName(), s.getDescription(), s.getDurationMinutes(),
                    s.getPriceCents(), s.getCurrency(), s.isActive());
        }
    }
}
