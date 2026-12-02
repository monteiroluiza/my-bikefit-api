package br.com.matheusyure.bikefit.availability;

import br.com.matheusyure.bikefit.auth.AuthenticatedUser;
import br.com.matheusyure.bikefit.availability.AvailabilityDtos.CreateSlotRequest;
import br.com.matheusyure.bikefit.availability.AvailabilityDtos.SlotResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
public class AvailabilityController {

    private final AvailabilityService availability;

    public AvailabilityController(AvailabilityService availability) {
        this.availability = availability;
    }

    /** Cliente logado: horarios livres no periodo. Datas em ISO-8601 UTC, ex.: 2026-12-01T00:00:00Z. */
    @GetMapping("/api/availability")
    public List<SlotResponse> free(@RequestParam Instant from, @RequestParam Instant to) {
        return availability.listFree(from, to);
    }

    @GetMapping("/api/admin/availability")
    public List<SlotResponse> calendar(@AuthenticationPrincipal AuthenticatedUser provider,
                                       @RequestParam Instant from, @RequestParam Instant to) {
        return availability.listForProvider(provider.id(), from, to);
    }

    @PostMapping("/api/admin/availability")
    @ResponseStatus(HttpStatus.CREATED)
    public SlotResponse create(@AuthenticationPrincipal AuthenticatedUser provider,
                               @Valid @RequestBody CreateSlotRequest req) {
        return availability.create(provider.id(), req);
    }

    @PostMapping("/api/admin/availability/{id}/unpublish")
    public SlotResponse unpublish(@AuthenticationPrincipal AuthenticatedUser provider, @PathVariable UUID id) {
        return availability.unpublish(provider.id(), id);
    }
}
