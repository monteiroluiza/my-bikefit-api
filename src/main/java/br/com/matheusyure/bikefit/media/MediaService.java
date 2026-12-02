package br.com.matheusyure.bikefit.media;

import br.com.matheusyure.bikefit.common.ApiException;
import br.com.matheusyure.bikefit.media.MediaDtos.MediaResponse;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class MediaService {

    /** Ou o arquivo (resource) ou, quando o storage o serve direto, o endereco para onde redirecionar. */
    public record StoredMedia(Resource resource, String mimeType, URI redirect) { }

    /** Tipo detectado pelos primeiros bytes do arquivo. */
    private record Detected(String mime, String extension, boolean video) { }

    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    private static final long MAX_VIDEO_BYTES = 50L * 1024 * 1024;
    private static final int MAX_SIDE = 6000;
    private static final long MAX_PIXELS = 24_000_000L;
    private static final Set<String> MP4_BRANDS =
            Set.of("isom", "iso2", "iso3", "iso4", "iso5", "iso6", "mp41", "mp42", "avc1", "dash", "M4V ");

    private final MediaRepository media;
    private final MediaStorage storage;

    public MediaService(MediaRepository media, MediaStorage storage) {
        this.media = media;
        this.storage = storage;
    }

    /**
     * Valida no servidor: tipo real (pelos primeiros bytes, ignorando o que o navegador declara), tamanho
     * e, para imagens, as dimensoes. Aceita JPEG e PNG (ate 5 MB) e MP4 e WebM (ate 50 MB).
     * O nome do arquivo e sempre gerado pelo servidor.
     */
    public MediaResponse upload(UUID uploadedBy, MultipartFile file, String altText) {
        if (file == null || file.isEmpty()) {
            throw invalid("Envie uma imagem ou um video.");
        }
        Detected type = detect(readHead(file));
        if (type == null) {
            throw invalid("Formato nao suportado. Envie JPEG, PNG, MP4 ou WebM.");
        }
        long limit = type.video() ? MAX_VIDEO_BYTES : MAX_IMAGE_BYTES;
        if (file.getSize() > limit) {
            throw new ApiException(HttpStatus.valueOf(413), "FILE_TOO_LARGE", type.video()
                    ? "Video muito grande (maximo 50 MB)." : "Imagem muito grande (maximo 5 MB).");
        }

        String key = UUID.randomUUID() + "." + type.extension();
        Integer width = null;
        Integer height = null;
        try {
            if (type.video()) {
                try (InputStream in = file.getInputStream()) {
                    storage.save(key, in, file.getSize(), type.mime());
                }
            } else {
                byte[] bytes = file.getBytes(); // imagens tem no maximo 5 MB
                int[] size = readSize(bytes);
                if (size[0] > MAX_SIDE || size[1] > MAX_SIDE || (long) size[0] * size[1] > MAX_PIXELS) {
                    throw invalid("Imagem muito grande (maximo " + MAX_SIDE + " pixels por lado).");
                }
                width = size[0];
                height = size[1];
                storage.save(key, new ByteArrayInputStream(bytes), bytes.length, type.mime());
            }
        } catch (IOException e) {
            throw invalid("Nao foi possivel ler o arquivo.");
        }

        String alt = altText == null || altText.isBlank() ? null : altText.trim();
        if (alt != null && alt.length() > 255) {
            alt = alt.substring(0, 255);
        }
        return MediaResponse.from(media.save(
                new Media(key, type.mime(), file.getSize(), width, height, alt, uploadedBy)));
    }

    public StoredMedia load(UUID id) {
        Media m = media.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MEDIA_NOT_FOUND", "Arquivo nao encontrado."));
        Optional<URI> publicUri = storage.publicUri(m.getStorageKey());
        if (publicUri.isPresent()) {
            return new StoredMedia(null, m.getMimeType(), publicUri.get());
        }
        Resource resource = storage.load(m.getStorageKey());
        if (!resource.exists()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "MEDIA_NOT_FOUND", "Arquivo nao encontrado.");
        }
        return new StoredMedia(resource, m.getMimeType(), null);
    }

    public boolean exists(UUID id) {
        return media.existsById(id);
    }

    public Optional<String> mimeTypeOf(UUID id) {
        return media.findById(id).map(Media::getMimeType);
    }

    private static byte[] readHead(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            return in.readNBytes(16);
        } catch (IOException e) {
            throw invalid("Nao foi possivel ler o arquivo.");
        }
    }

    private static Detected detect(byte[] b) {
        if (b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return new Detected("image/jpeg", "jpg", false);
        }
        if (b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
                && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) {
            return new Detected("image/png", "png", false);
        }
        if (b.length >= 12 && b[4] == 'f' && b[5] == 't' && b[6] == 'y' && b[7] == 'p'
                && MP4_BRANDS.contains(new String(b, 8, 4, StandardCharsets.ISO_8859_1))) {
            return new Detected("video/mp4", "mp4", true);
        }
        if (b.length > 4 && (b[0] & 0xFF) == 0x1A && (b[1] & 0xFF) == 0x45
                && (b[2] & 0xFF) == 0xDF && (b[3] & 0xFF) == 0xA3) {
            return new Detected("video/webm", "webm", true);
        }
        return null;
    }

    /** Le largura e altura pelo cabecalho, sem decodificar a imagem inteira. */
    private static int[] readSize(byte[] bytes) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (in == null) {
                throw invalid("Imagem invalida.");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw invalid("Imagem invalida.");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in);
                return new int[]{reader.getWidth(0), reader.getHeight(0)};
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof ApiException api) {
                throw api;
            }
            throw invalid("Imagem invalida.");
        }
    }

    private static ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_MEDIA", message);
    }
}
