package br.com.matheusyure.bikefit.appointment;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class AppointmentStatusConverter implements AttributeConverter<AppointmentStatus, String> {

    @Override
    public String convertToDatabaseColumn(AppointmentStatus status) {
        return status == null ? null : status.code();
    }

    @Override
    public AppointmentStatus convertToEntityAttribute(String value) {
        return value == null ? null : AppointmentStatus.fromCode(value);
    }
}
