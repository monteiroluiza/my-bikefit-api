package br.com.matheusyure.bikefit.catalog;

import br.com.matheusyure.bikefit.availability.AvailabilitySlotRepository;
import br.com.matheusyure.bikefit.catalog.CatalogDtos.ServiceRequest;
import br.com.matheusyure.bikefit.catalog.CatalogDtos.ServiceResponse;
import br.com.matheusyure.bikefit.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CatalogService {

    private final ServiceOfferingRepository services;
    private final AvailabilitySlotRepository slots;

    public CatalogService(ServiceOfferingRepository services, AvailabilitySlotRepository slots) {
        this.services = services;
        this.slots = slots;
    }

    @Transactional(readOnly = true)
    public List<ServiceResponse> listAll() {
        return services.findAllByOrderByNameAsc().stream().map(ServiceResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ServiceResponse> listActive() {
        return services.findByActiveTrueOrderByNameAsc().stream().map(ServiceResponse::from).toList();
    }

    @Transactional
    public ServiceResponse create(ServiceRequest req) {
        ServiceOffering s = new ServiceOffering(req.name().trim(), clean(req.description()),
                req.durationMinutes(), req.priceCents());
        return ServiceResponse.from(services.save(s));
    }

    @Transactional
    public ServiceResponse update(UUID id, ServiceRequest req) {
        ServiceOffering s = find(id);
        s.update(req.name().trim(), clean(req.description()), req.durationMinutes(), req.priceCents());
        return ServiceResponse.from(s);
    }

    /** Desativa o servico e remove do calendario os horarios futuros livres; pendentes e confirmados ficam. */
    @Transactional
    public ServiceResponse deactivate(UUID id) {
        ServiceOffering s = find(id);
        s.deactivate();
        services.saveAndFlush(s);
        slots.unpublishFreeFutureSlots(id);
        return ServiceResponse.from(s);
    }

    @Transactional
    public ServiceResponse activate(UUID id) {
        ServiceOffering s = find(id);
        s.activate();
        return ServiceResponse.from(s);
    }

    private ServiceOffering find(UUID id) {
        return services.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SERVICE_NOT_FOUND", "Servico nao encontrado."));
    }

    private static String clean(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
