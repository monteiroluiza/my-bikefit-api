package br.com.matheusyure.bikefit.catalog;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ServiceOfferingRepository extends JpaRepository<ServiceOffering, UUID> {

    List<ServiceOffering> findAllByOrderByNameAsc();

    List<ServiceOffering> findByActiveTrueOrderByNameAsc();
}
