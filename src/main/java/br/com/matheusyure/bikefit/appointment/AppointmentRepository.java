package br.com.matheusyure.bikefit.appointment;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {

    Optional<Appointment> findByClientIdAndIdempotencyKey(UUID clientId, String idempotencyKey);

    List<Appointment> findByClientIdOrderByStartsAtDesc(UUID clientId);

    List<Appointment> findAllByOrderByStartsAtDesc();

    List<Appointment> findByStatusOrderByStartsAtDesc(AppointmentStatus status);

    @Query("select count(a) > 0 from Appointment a where a.slotId = :slotId and a.status in :statuses")
    boolean existsActiveForSlot(@Param("slotId") UUID slotId, @Param("statuses") Collection<AppointmentStatus> statuses);

    /** Trava o agendamento durante a transicao de estado (evita aprovar e cancelar ao mesmo tempo). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Appointment a where a.id = :id")
    Optional<Appointment> findByIdForUpdate(@Param("id") UUID id);
}
