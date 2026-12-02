package br.com.matheusyure.bikefit.site;

import br.com.matheusyure.bikefit.auth.AuthenticatedUser;
import br.com.matheusyure.bikefit.site.SiteDtos.SiteSettingsRequest;
import br.com.matheusyure.bikefit.site.SiteDtos.SiteSettingsResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SiteSettingsController {

    private final SiteSettingsService service;

    public SiteSettingsController(SiteSettingsService service) {
        this.service = service;
    }

    /** Conteudo atual da Home (titulo, subtitulo e banner). */
    @GetMapping("/api/public/site-settings")
    public SiteSettingsResponse publicSettings() {
        return service.get();
    }

    @GetMapping("/api/admin/site-settings")
    public SiteSettingsResponse adminSettings() {
        return service.get();
    }

    @PatchMapping("/api/admin/site-settings")
    public SiteSettingsResponse update(@AuthenticationPrincipal AuthenticatedUser provider,
                                       @Valid @RequestBody SiteSettingsRequest req) {
        return service.update(provider.id(), req);
    }
}
