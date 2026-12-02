package br.com.matheusyure.bikefit.appointment;

import br.com.matheusyure.bikefit.appointment.AppointmentDtos.AdminAppointmentResponse;
import br.com.matheusyure.bikefit.appointment.AppointmentDtos.AppointmentResponse;
import br.com.matheusyure.bikefit.appointment.AppointmentDtos.ReasonRequest;
import br.com.matheusyure.bikefit.appointment.AppointmentDtos.RequestAppointmentRequest;
import br.com.matheusyure.bikefit.auth.AuthenticatedUser;
import br.com.matheusyure.bikefit.common.ApiException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
public class AppointmentController {

    private final AppointmentService service;

    public AppointmentController(AppointmentService service) {
        this.service = service;
    }

    /** Cliente solicita um horario. 201 = criada; 200 = repeticao da mesma Idempotency-Key. */
    @PostMapping("/api/appointments")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<AppointmentResponse> request(
            @AuthenticationPrincipal AuthenticatedUser client,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody RequestAppointmentRequest req) {
        AppointmentService.Requested result = service.request(client.id(), req, idempotencyKey);
        return ResponseEntity.status(result.replay() ? HttpStatus.OK : HttpStatus.CREATED).body(result.appointment());
    }

    @GetMapping("/api/me/appointments")
    @PreAuthorize("hasRole('CLIENT')")
    public List<AppointmentResponse> mine(@AuthenticationPrincipal AuthenticatedUser client) {
        return service.listForClient(client.id());
    }

    /** Prestador: lista todos, ou filtra por status (pending, confirmed, rejected, cancelled...). */
    @GetMapping("/api/admin/appointments")
    public List<AdminAppointmentResponse> list(@RequestParam(required = false) String status) {
        AppointmentStatus filter = null;
        if (status != null && !status.isBlank()) {
            try {
                filter = AppointmentStatus.fromCode(status.trim());
            } catch (IllegalArgumentException e) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATUS", "Status invalido.");
            }
        }
        return service.listForProvider(filter);
    }

    @PostMapping("/api/admin/appointments/{id}/approve")
    public AdminAppointmentResponse approve(@AuthenticationPrincipal AuthenticatedUser provider, @PathVariable UUID id) {
        return service.approve(provider.id(), id);
    }

    @PostMapping("/api/admin/appointments/{id}/reject")
    public AdminAppointmentResponse reject(@AuthenticationPrincipal AuthenticatedUser provider, @PathVariable UUID id,
                                           @Valid @RequestBody(required = false) ReasonRequest body) {
        return service.reject(provider.id(), id, body == null ? null : body.reason());
    }

    @PostMapping("/api/admin/appointments/{id}/cancel")
    public AdminAppointmentResponse cancel(@AuthenticationPrincipal AuthenticatedUser provider, @PathVariable UUID id,
                                           @Valid @RequestBody(required = false) ReasonRequest body) {
        return service.cancel(provider.id(), id, body == null ? null : body.reason());
    }
}
