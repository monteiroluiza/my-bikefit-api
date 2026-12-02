package br.com.matheusyure.bikefit.common;

import java.util.Map;

/** Formato padrao de erro da API. */
public record ApiError(String code, String message, Map<String, String> fieldErrors) {

    public static ApiError of(String code, String message) {
        return new ApiError(code, message, Map.of());
    }
}
