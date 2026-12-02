package br.com.matheusyure.bikefit.appointment;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

public enum AppointmentStatus {
    PENDING,
    CONFIRMED,
    COMPLETED,
    REJECTED,
    CANCELLED,
    NO_SHOW,
    EXPIRED;

    /** Estados que ocupam o horario. */
    public static final Set<AppointmentStatus> BLOCKING = EnumSet.of(PENDING, CONFIRMED, COMPLETED, NO_SHOW);

    /** Codigo estavel usado no banco e na API: "pending", "no_show"... */
    public String code() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static AppointmentStatus fromCode(String code) {
        return valueOf(code.toUpperCase(Locale.ROOT));
    }
}
