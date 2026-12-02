package br.com.matheusyure.bikefit.media;

import br.com.matheusyure.bikefit.common.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;

/**
 * Armazena no Supabase Storage por REST (sem SDK). O bucket deve ser publico para leitura: a API devolve
 * um redirecionamento para o endereco publico. A chave secreta so e usada aqui, para gravar.
 */
@Component
@ConditionalOnProperty(name = "app.storage.type", havingValue = "supabase")
public class SupabaseMediaStorage implements MediaStorage {

    private static final Logger log = LoggerFactory.getLogger(SupabaseMediaStorage.class);

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final String baseUrl;
    private final String bucket;
    private final String secretKey;

    public SupabaseMediaStorage(@Value("${app.storage.supabase.url}") String url,
                                @Value("${app.storage.supabase.bucket}") String bucket,
                                @Value("${app.storage.supabase.secret-key}") String secretKey) {
        if (url.isBlank() || secretKey.isBlank()) {
            throw new IllegalStateException(
                    "Defina SUPABASE_URL e SUPABASE_SECRET_KEY quando STORAGE_TYPE=supabase.");
        }
        this.baseUrl = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
        this.bucket = bucket;
        this.secretKey = secretKey;
    }

    @Override
    public void save(String key, InputStream content, long size, String contentType) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(
                        baseUrl + "/storage/v1/object/" + bucket + "/" + key))
                .timeout(Duration.ofMinutes(5))
                .header("apikey", secretKey)
                .header("Content-Type", contentType)
                .header("x-upsert", "false")
                .POST(HttpRequest.BodyPublishers.fromPublisher(
                        HttpRequest.BodyPublishers.ofInputStream(() -> content), size));
        // Chaves novas (sb_secret_...) vao so em "apikey"; a chave legada (JWT) tambem vai em Authorization.
        if (secretKey.startsWith("eyJ")) {
            request.header("Authorization", "Bearer " + secretKey);
        }
        try {
            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                log.error("Supabase Storage recusou o upload: HTTP {} {}", response.statusCode(), response.body());
                throw storageError();
            }
        } catch (IOException e) {
            log.error("Falha de rede ao gravar no Supabase Storage", e);
            throw storageError();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw storageError();
        }
    }

    /** Alternativa quando nao ha redirecionamento; normalmente nao e usada (veja publicUri). */
    @Override
    public Resource load(String key) {
        try {
            return new UrlResource(publicUri(key).orElseThrow());
        } catch (MalformedURLException e) {
            throw new IllegalStateException("Endereco do arquivo invalido.", e);
        }
    }

    @Override
    public Optional<URI> publicUri(String key) {
        return Optional.of(URI.create(baseUrl + "/storage/v1/object/public/" + bucket + "/" + key));
    }

    private static ApiException storageError() {
        return new ApiException(HttpStatus.BAD_GATEWAY, "STORAGE_ERROR",
                "Nao foi possivel salvar o arquivo. Tente novamente.");
    }
}
