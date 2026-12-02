package br.com.matheusyure.bikefit.site;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Linha unica (id = 1) com o conteudo editavel da Home. Criada pela migracao V1. */
@Entity
@Table(name = "site_settings")
public class SiteSettings {

    public static final short SINGLETON_ID = 1;

    @Id
    private Short id;

    @Column(name = "hero_title", nullable = false)
    private String heroTitle;

    @Column(name = "hero_subtitle", nullable = false)
    private String heroSubtitle;

    @Column(name = "hero_media_id")
    private UUID heroMediaId;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SiteSettings() {
        // exigido pelo JPA
    }

    public void update(String heroTitle, String heroSubtitle, UUID heroMediaId, UUID updatedBy) {
        this.heroTitle = heroTitle;
        this.heroSubtitle = heroSubtitle;
        this.heroMediaId = heroMediaId;
        this.updatedBy = updatedBy;
        this.updatedAt = Instant.now();
    }

    public String getHeroTitle() { return heroTitle; }
    public String getHeroSubtitle() { return heroSubtitle; }
    public UUID getHeroMediaId() { return heroMediaId; }
    public Instant getUpdatedAt() { return updatedAt; }
}
