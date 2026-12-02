package br.com.matheusyure.bikefit.catalog;

import br.com.matheusyure.bikefit.catalog.CatalogDtos.ServiceRequest;
import br.com.matheusyure.bikefit.catalog.CatalogDtos.ServiceResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
public class CatalogController {

    private final CatalogService catalog;

    public CatalogController(CatalogService catalog) {
        this.catalog = catalog;
    }

    /** Servicos ativos, com valor e duracao, para a Home e para o agendamento. */
    @GetMapping("/api/public/services")
    public List<ServiceResponse> listActive() {
        return catalog.listActive();
    }

    @GetMapping("/api/admin/services")
    public List<ServiceResponse> listAll() {
        return catalog.listAll();
    }

    @PostMapping("/api/admin/services")
    @ResponseStatus(HttpStatus.CREATED)
    public ServiceResponse create(@Valid @RequestBody ServiceRequest req) {
        return catalog.create(req);
    }

    @PatchMapping("/api/admin/services/{id}")
    public ServiceResponse update(@PathVariable UUID id, @Valid @RequestBody ServiceRequest req) {
        return catalog.update(id, req);
    }

    @PostMapping("/api/admin/services/{id}/deactivate")
    public ServiceResponse deactivate(@PathVariable UUID id) {
        return catalog.deactivate(id);
    }

    @PostMapping("/api/admin/services/{id}/activate")
    public ServiceResponse activate(@PathVariable UUID id) {
        return catalog.activate(id);
    }
}
