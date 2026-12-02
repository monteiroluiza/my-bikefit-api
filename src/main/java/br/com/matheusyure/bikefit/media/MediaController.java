package br.com.matheusyure.bikefit.media;

import br.com.matheusyure.bikefit.auth.AuthenticatedUser;
import br.com.matheusyure.bikefit.media.MediaDtos.MediaResponse;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
public class MediaController {

    private final MediaService mediaService;

    public MediaController(MediaService mediaService) {
        this.mediaService = mediaService;
    }

    /** Upload do banner (multipart, campo "file"). Devolve o id para referenciar nas configuracoes da Home. */
    @PostMapping("/api/admin/media")
    @ResponseStatus(HttpStatus.CREATED)
    public MediaResponse upload(@AuthenticationPrincipal AuthenticatedUser provider,
                                @RequestParam("file") MultipartFile file,
                                @RequestParam(value = "altText", required = false) String altText) {
        return mediaService.upload(provider.id(), file, altText);
    }

    /** Imagem publica. O id muda a cada upload, entao o cache longo e seguro. */
    @GetMapping("/api/public/media/{id}")
    public ResponseEntity<Resource> download(@PathVariable UUID id) {
        MediaService.StoredMedia stored = mediaService.load(id);
        if (stored.redirect() != null) {
            // Storage com endereco publico (Supabase): o navegador baixa de la, com Range para video.
            return ResponseEntity.status(HttpStatus.FOUND)
                    .location(stored.redirect())
                    .header(HttpHeaders.CACHE_CONTROL, "public, max-age=3600")
                    .build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(stored.mimeType()))
                .header(HttpHeaders.CACHE_CONTROL, "public, max-age=31536000, immutable")
                .header("X-Content-Type-Options", "nosniff")
                .body(stored.resource());
    }
}
