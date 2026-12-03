package br.com.matheusyure.bikefit.media;

import br.com.matheusyure.bikefit.common.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Armazenamento por qualquer servico compativel com a API S3: MinIO, Cloudflare R2, S3 do Supabase, AWS S3.
 * Assinatura AWS SigV4 feita aqui mesmo (sem SDK), enderecamento "path-style": endpoint/bucket/chave.
 * Se app.storage.s3.public-url estiver definido, a API apenas redireciona para ele; senao, repassa o arquivo.
 */
@Component
@ConditionalOnProperty(name = "app.storage.type", havingValue = "s3")
public class S3MediaStorage implements MediaStorage {

    private static final Logger log = LoggerFactory.getLogger(S3MediaStorage.class);
    private static final DateTimeFormatter AMZ_DATE =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);
    private static final String EMPTY_SHA256 = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";

    private final HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private final String scheme;
    private final String host;      // valor do cabecalho Host (com porta, se nao padrao)
    private final String basePath;  // caminho do endpoint, sem barra final (ex.: /storage/v1/s3)
    private final String region;
    private final String bucket;
    private final String accessKey;
    private final String secretKey;
    private final String publicUrl;

    public S3MediaStorage(@Value("${app.storage.s3.endpoint}") String endpoint,
                          @Value("${app.storage.s3.region}") String region,
                          @Value("${app.storage.s3.bucket}") String bucket,
                          @Value("${app.storage.s3.access-key}") String accessKey,
                          @Value("${app.storage.s3.secret-key}") String secretKey,
                          @Value("${app.storage.s3.public-url}") String publicUrl) {
        if (endpoint.isBlank() || accessKey.isBlank() || secretKey.isBlank()) {
            throw new IllegalStateException(
                    "Defina S3_ENDPOINT, S3_ACCESS_KEY e S3_SECRET_KEY quando STORAGE_TYPE=s3.");
        }
        URI uri = URI.create(endpoint.strip());
        this.scheme = uri.getScheme();
        int port = uri.getPort();
        boolean defaultPort = port == -1 || (scheme.equals("https") && port == 443) || (scheme.equals("http") && port == 80);
        this.host = defaultPort ? uri.getHost() : uri.getHost() + ":" + port;
        String path = uri.getRawPath() == null ? "" : uri.getRawPath();
        this.basePath = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
        this.region = region;
        this.bucket = bucket;
        this.accessKey = accessKey;
        this.secretKey = secretKey;
        this.publicUrl = publicUrl.isBlank() ? "" : publicUrl.strip().replaceAll("/+$", "");
    }

    @Override
    public void save(String key, InputStream content, long size, String contentType) {
        // Corpo nao assinado ("UNSIGNED-PAYLOAD"): permitido por S3/MinIO/R2 sobre HTTPS e evita ler o video inteiro.
        HttpRequest request = signed("PUT", key, "UNSIGNED-PAYLOAD",
                HttpRequest.BodyPublishers.fromPublisher(HttpRequest.BodyPublishers.ofInputStream(() -> content), size))
                .timeout(Duration.ofMinutes(5))
                .header("Content-Type", contentType)
                .build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                log.error("Storage S3 recusou o upload: HTTP {} {}", response.statusCode(), response.body());
                throw storageError();
            }
        } catch (IOException e) {
            log.error("Falha de rede ao gravar no storage S3", e);
            throw storageError();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw storageError();
        }
    }

    @Override
    public Resource load(String key) {
        HttpRequest request = signed("GET", key, EMPTY_SHA256, HttpRequest.BodyPublishers.noBody())
                .timeout(Duration.ofMinutes(2)).build();
        try {
            HttpResponse<InputStream> response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() == 404) {
                response.body().close();
                throw new ApiException(HttpStatus.NOT_FOUND, "MEDIA_NOT_FOUND", "Arquivo nao encontrado.");
            }
            if (response.statusCode() / 100 != 2) {
                log.error("Storage S3 recusou a leitura: HTTP {}", response.statusCode());
                response.body().close();
                throw storageError();
            }
            return new InputStreamResource(response.body());
        } catch (IOException e) {
            log.error("Falha de rede ao ler do storage S3", e);
            throw storageError();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw storageError();
        }
    }

    @Override
    public Optional<URI> publicUri(String key) {
        return publicUrl.isEmpty() ? Optional.empty() : Optional.of(URI.create(publicUrl + "/" + key));
    }

    /** Monta a requisicao com assinatura AWS Signature V4. A chave e o bucket so tem caracteres seguros. */
    private HttpRequest.Builder signed(String method, String key, String payloadHash, HttpRequest.BodyPublisher body) {
        String path = basePath + "/" + bucket + "/" + key;
        Instant now = Instant.now();
        String amzDate = AMZ_DATE.format(now);
        String day = DAY.format(now);
        String signedHeaders = "host;x-amz-content-sha256;x-amz-date";
        String canonicalRequest = method + "\n" + path + "\n\n"
                + "host:" + host + "\n"
                + "x-amz-content-sha256:" + payloadHash + "\n"
                + "x-amz-date:" + amzDate + "\n\n"
                + signedHeaders + "\n" + payloadHash;
        String scope = day + "/" + region + "/s3/aws4_request";
        String stringToSign = "AWS4-HMAC-SHA256\n" + amzDate + "\n" + scope + "\n" + sha256Hex(canonicalRequest);
        byte[] signingKey = hmac(hmac(hmac(hmac(("AWS4" + secretKey).getBytes(StandardCharsets.UTF_8), day),
                region), "s3"), "aws4_request");
        String signature = HexFormat.of().formatHex(hmac(signingKey, stringToSign));
        String authorization = "AWS4-HMAC-SHA256 Credential=" + accessKey + "/" + scope
                + ", SignedHeaders=" + signedHeaders + ", Signature=" + signature;
        return HttpRequest.newBuilder(URI.create(scheme + "://" + host + path))
                .method(method, body)
                .header("x-amz-date", amzDate)
                .header("x-amz-content-sha256", payloadHash)
                .header("Authorization", authorization);
    }

    private static byte[] hmac(byte[] key, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String sha256Hex(String data) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(data.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ApiException storageError() {
        return new ApiException(HttpStatus.BAD_GATEWAY, "STORAGE_ERROR",
                "Nao foi possivel acessar o arquivo. Tente novamente.");
    }
}
