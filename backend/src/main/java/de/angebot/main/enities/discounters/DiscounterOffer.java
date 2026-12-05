package de.angebot.main.enities.discounters;

import de.angebot.main.enities.AbstactEneties;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/** Gemeinsame Basis der Discounter-Angebote: merkt sich, wann das Angebot gespeichert wurde. */
@MappedSuperclass
@Data
@EqualsAndHashCode(callSuper = true)
public abstract class DiscounterOffer extends AbstactEneties {

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
