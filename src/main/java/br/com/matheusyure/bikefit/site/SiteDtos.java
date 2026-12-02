package br.com.matheusyure.bikefit.site;

import br.com.matheusyure.bikefit.media.MediaDtos;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class SiteDtos {

    private SiteDtos() { }

    /** heroMediaId nulo remove o banner; para manter o atual, envie o id que ja esta salvo. */
    public record SiteSettingsRequest(
            @NotBlank(message = "Informe o titulo.") @Size(max = 200, message = "Titulo muito longo (maximo 200).") String heroTitle,
            @NotBlank(message = "Informe o subtitulo.") @Size(max = 400, message = "Subtitulo muito longo (maximo 400).") String heroSubtitle,
            UUID heroMediaId) { }

    /** heroMediaType e "image" ou "video" (nulo quando nao ha banner). */
    public record SiteSettingsResponse(String heroTitle, String heroSubtitle, UUID heroMediaId,
                                       String heroMediaUrl, String heroMediaType, Instant updatedAt) {
        public static SiteSettingsResponse from(SiteSettings s, String mediaType) {
            UUID media = s.getHeroMediaId();
            return new SiteSettingsResponse(s.getHeroTitle(), s.getHeroSubtitle(), media,
                    media == null ? null : MediaDtos.urlFor(media), media == null ? null : mediaType,
                    s.getUpdatedAt());
        }
    }
}
