package br.com.matheusyure.bikefit.availability;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.Locale;

/** O banco guarda 'published' / 'unpublished' em minusculas. */
@Converter
public class PublicationStatusConverter implements AttributeConverter<PublicationStatus, String> {

    @Override
    public String convertToDatabaseColumn(PublicationStatus status) {
        return status == null ? null : status.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public PublicationStatus convertToEntityAttribute(String value) {
        return value == null ? null : PublicationStatus.valueOf(value.toUpperCase(Locale.ROOT));
    }
}
