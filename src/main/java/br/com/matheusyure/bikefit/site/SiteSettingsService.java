package br.com.matheusyure.bikefit.site;

import br.com.matheusyure.bikefit.common.ApiException;
import br.com.matheusyure.bikefit.media.MediaDtos;
import br.com.matheusyure.bikefit.media.MediaService;
import br.com.matheusyure.bikefit.site.SiteDtos.SiteSettingsRequest;
import br.com.matheusyure.bikefit.site.SiteDtos.SiteSettingsResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class SiteSettingsService {

    private final SiteSettingsRepository settings;
    private final MediaService media;

    public SiteSettingsService(SiteSettingsRepository settings, MediaService media) {
        this.settings = settings;
        this.media = media;
    }

    @Transactional(readOnly = true)
    public SiteSettingsResponse get() {
        return toResponse(load());
    }

    @Transactional
    public SiteSettingsResponse update(UUID providerId, SiteSettingsRequest req) {
        if (req.heroMediaId() != null && !media.exists(req.heroMediaId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "MEDIA_NOT_FOUND", "Arquivo nao encontrado. Envie o arquivo novamente.");
        }
        SiteSettings s = load();
        s.update(req.heroTitle().trim(), req.heroSubtitle().trim(), req.heroMediaId(), providerId);
        return toResponse(s);
    }

    private SiteSettingsResponse toResponse(SiteSettings s) {
        String type = s.getHeroMediaId() == null ? null
                : media.mimeTypeOf(s.getHeroMediaId()).map(MediaDtos::kindOf).orElse(null);
        return SiteSettingsResponse.from(s, type);
    }

    private SiteSettings load() {
        return settings.findById(SiteSettings.SINGLETON_ID)
                .orElseThrow(() -> new IllegalStateException("Linha site_settings (id = 1) ausente: rode as migracoes."));
    }
}
