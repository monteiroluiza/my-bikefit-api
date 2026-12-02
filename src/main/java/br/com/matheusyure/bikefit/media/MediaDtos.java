package br.com.matheusyure.bikefit.media;

import java.util.UUID;

public final class MediaDtos {

    private MediaDtos() { }

    public static String urlFor(UUID mediaId) {
        return "/api/public/media/" + mediaId;
    }

    /** "video" ou "image", conforme o tipo gravado. O frontend escolhe entre &lt;video&gt; e &lt;img&gt;. */
    public static String kindOf(String mimeType) {
        return mimeType != null && mimeType.startsWith("video/") ? "video" : "image";
    }

    public record MediaResponse(UUID id, String url, String kind, String mimeType, long sizeBytes,
                                Integer width, Integer height, String altText) {
        public static MediaResponse from(Media m) {
            return new MediaResponse(m.getId(), urlFor(m.getId()), kindOf(m.getMimeType()), m.getMimeType(),
                    m.getSizeBytes(), m.getWidth(), m.getHeight(), m.getAltText());
        }
    }
}
