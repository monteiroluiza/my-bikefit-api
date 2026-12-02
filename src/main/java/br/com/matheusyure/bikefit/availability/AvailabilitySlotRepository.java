package br.com.matheusyure.bikefit.availability;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AvailabilitySlotRepository extends JpaRepository<AvailabilitySlot, UUID> {

    /** Intervalos [inicio, termino): 10h-12h pode seguir 08h-10h. */
    @Query("""
            select count(s) > 0 from AvailabilitySlot s
            where s.providerId = :providerId and s.publicationStatus = :status
              and s.startsAt < :end and s.endsAt > :start
            """)
    boolean existsOverlap(@Param("providerId") UUID providerId, @Param("status") PublicationStatus status,
                          @Param("start") Instant start, @Param("end") Instant end);

    @Query("""
            select s from AvailabilitySlot s
            where s.providerId = :providerId and s.publicationStatus = :status
              and s.startsAt >= :from and s.startsAt < :to
            order by s.startsAt
            """)
    List<AvailabilitySlot> findInRange(@Param("providerId") UUID providerId, @Param("status") PublicationStatus status,
                                       @Param("from") Instant from, @Param("to") Instant to);

    /** Horarios publicados, futuros e sem agendamento ativo (pendente, confirmado, realizado ou nao compareceu). */
    @Query(value = """
            SELECT s.* FROM availability_slots s
            WHERE s.publication_status = 'published'
              AND s.starts_at > now()
              AND s.starts_at >= :from AND s.starts_at < :to
              AND NOT EXISTS (SELECT 1 FROM appointments a WHERE a.slot_id = s.id
                              AND a.status IN ('pending', 'confirmed', 'completed', 'no_show'))
            ORDER BY s.starts_at
            """, nativeQuery = true)
    List<AvailabilitySlot> findFree(@Param("from") Instant from, @Param("to") Instant to);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM appointments a WHERE a.slot_id = :slotId
                           AND a.status IN ('pending', 'confirmed', 'completed', 'no_show'))
            """, nativeQuery = true)
    boolean hasActiveAppointment(@Param("slotId") UUID slotId);

    @Query(value = """
            SELECT a.slot_id FROM appointments a WHERE a.slot_id IN (:ids)
              AND a.status IN ('pending', 'confirmed', 'completed', 'no_show')
            """, nativeQuery = true)
    List<UUID> findSlotIdsWithActiveAppointment(@Param("ids") Collection<UUID> ids);

    /** Ao desativar um servico: tira do calendario os horarios futuros livres dele. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE availability_slots s
               SET publication_status = 'unpublished', updated_at = now()
             WHERE s.service_id = :serviceId AND s.publication_status = 'published' AND s.starts_at > now()
               AND NOT EXISTS (SELECT 1 FROM appointments a WHERE a.slot_id = s.id
                               AND a.status IN ('pending', 'confirmed', 'completed', 'no_show'))
            """, nativeQuery = true)
    int unpublishFreeFutureSlots(@Param("serviceId") UUID serviceId);

    /** Trava a linha do horario ate o fim da transacao: solicitacoes simultaneas sao atendidas uma por vez. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from AvailabilitySlot s where s.id = :id")
    Optional<AvailabilitySlot> findByIdForUpdate(@Param("id") UUID id);
}
