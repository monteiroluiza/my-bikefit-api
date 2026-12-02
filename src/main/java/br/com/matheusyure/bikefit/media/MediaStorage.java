package br.com.matheusyure.bikefit.media;

import org.springframework.core.io.Resource;

import java.io.InputStream;

/**
 * Abstracao do armazenamento: disco local na v1. Para trocar por MinIO (compativel com S3), basta uma
 * nova implementacao desta interface; o restante do sistema nao muda.
 */
public interface MediaStorage {

    /** Grava em fluxo (sem carregar o arquivo inteiro na memoria). size e contentType servem a storages remotos. */
    void save(String key, InputStream content, long size, String contentType);

    Resource load(String key);
}
