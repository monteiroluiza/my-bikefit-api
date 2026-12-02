package br.com.matheusyure.bikefit.appointment;

import br.com.matheusyure.bikefit.availability.AvailabilitySlot;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "appointments")
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "client_id", nullable = false)
    private UUID clientId;

    @Column(name = "provider_id", nullable = false)
    private UUID providerId;

    @Column(name = "slot_id", nullable = false)
    private UUID slotId;

    @Column(name = "service_id", nullable = false)
    private UUID serviceId;

    @Convert(converter = AppointmentStatusConverter.class)
    @Column(nullable = false)
    private AppointmentStatus status = AppointmentStatus.PENDING;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    // Fotografia dos dados comerciais no momento da solicitacao
    @Column(name = "service_name_snapshot", nullable = false)
    private String serviceNameSnapshot;

    @Column(name = "price_cents_snapshot", nullable = false)
    private int priceCentsSnapshot;

    @Column(name = "duration_minutes_snapshot", nullable = false)
    private int durationMinutesSnapshot;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "client_notes", columnDefinition = "text")
    private String clientNotes;

    @Column(name = "internal_notes", columnDefinition = "text")
    private String internalNotes;

    @Column(name = "idempotency_key")
    private String idempotencyKey;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "cancelled_by")
    private CancelledBy cancelledBy;

    @Column(name = "cancellation_reason", columnDefinition = "text")
    private String cancellationReason;

    @Column(name = "rejection_reason", columnDefinition = "text")
    private String rejectionReason;

    @Version
    private int version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Appointment() {
        // exigido pelo JPA
    }

    /** Nova solicitacao: sempre pendente; preco e duracao vem do servico no momento da criacao. */
    public static Appointment request(UUID clientId, AvailabilitySlot slot, String clientNotes, String idempotencyKey) {
        Appointment a = new Appointment();
        a.clientId = clientId;
        a.providerId = slot.getProviderId();
        a.slotId = slot.getId();
        a.serviceId = slot.getService().getId();
        a.startsAt = slot.getStartsAt();
        a.endsAt = slot.getEndsAt();
        a.serviceNameSnapshot = slot.getService().getName();
        a.priceCentsSnapshot = slot.getService().getPriceCents();
        a.durationMinutesSnapshot = slot.getService().getDurationMinutes();
        a.currency = slot.getService().getCurrency();
        a.clientNotes = clientNotes;
        a.idempotencyKey = idempotencyKey;
        return a;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public void confirm() {
        this.status = AppointmentStatus.CONFIRMED;
        this.confirmedAt = Instant.now();
    }

    public void reject(String reason) {
        this.status = AppointmentStatus.REJECTED;
        this.rejectionReason = reason;
    }

    public void cancelByProvider(String reason) {
        this.status = AppointmentStatus.CANCELLED;
        this.cancelledBy = CancelledBy.PROVIDER;
        this.cancellationReason = reason;
        this.cancelledAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getClientId() { return clientId; }
    public UUID getProviderId() { return providerId; }
    public UUID getSlotId() { return slotId; }
    public UUID getServiceId() { return serviceId; }
    public AppointmentStatus getStatus() { return status; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public String getServiceNameSnapshot() { return serviceNameSnapshot; }
    public int getPriceCentsSnapshot() { return priceCentsSnapshot; }
    public int getDurationMinutesSnapshot() { return durationMinutesSnapshot; }
    public String getCurrency() { return currency; }
    public String getClientNotes() { return clientNotes; }
    public String getInternalNotes() { return internalNotes; }
    public Instant getConfirmedAt() { return confirmedAt; }
    public Instant getCancelledAt() { return cancelledAt; }
    public String getCancellationReason() { return cancellationReason; }
    public String getRejectionReason() { return rejectionReason; }
    public Instant getCreatedAt() { return createdAt; }
}
