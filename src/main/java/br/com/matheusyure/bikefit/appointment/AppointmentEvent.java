package br.com.matheusyure.bikefit.appointment;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Historico (auditoria): quem fez o que, quando, e a mudanca de estado. */
@Entity
@Table(name = "appointment_events")
public class AppointmentEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "appointment_id", nullable = false)
    private UUID appointmentId;

    @Column(name = "actor_user_id", nullable = false)
    private UUID actorUserId;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Convert(converter = AppointmentStatusConverter.class)
    @Column(name = "previous_status")
    private AppointmentStatus previousStatus;

    @Convert(converter = AppointmentStatusConverter.class)
    @Column(name = "new_status")
    private AppointmentStatus newStatus;

    @Column(columnDefinition = "text")
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AppointmentEvent() {
        // exigido pelo JPA
    }

    public AppointmentEvent(UUID appointmentId, UUID actorUserId, String eventType,
                            AppointmentStatus previousStatus, AppointmentStatus newStatus, String reason) {
        this.appointmentId = appointmentId;
        this.actorUserId = actorUserId;
        this.eventType = eventType;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.reason = reason;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }
}
