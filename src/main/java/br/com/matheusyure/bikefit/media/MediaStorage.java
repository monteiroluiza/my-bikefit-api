package br.com.matheusyure.bikefit.media;

import org.springframework.core.io.Resource;

import java.io.InputStream;
import java.net.URI;
import java.util.Optional;

/**
 * Abstracao do armazenamento. Implementacoes: disco local (desenvolvimento) e Supabase Storage (producao,
 * escolhida por app.storage.type). Para outro servico (MinIO, S3), basta uma nova implementacao.
 */
public interface MediaStorage {

    /** Grava em fluxo (sem carregar o arquivo inteiro na memoria). size e contentType servem a storages remotos. */
    void save(String key, InputStream content, long size, String contentType);

    Resource load(String key);

    /**
     * Endereco publico do arquivo, quando o storage o serve diretamente (ex.: bucket publico do Supabase).
     * Nesse caso a API apenas redireciona para ele e nao trafega o arquivo.
     */
    default Optional<URI> publicUri(String key) {
        return Optional.empty();
    }
}
