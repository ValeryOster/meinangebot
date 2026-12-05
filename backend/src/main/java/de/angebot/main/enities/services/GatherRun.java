package de.angebot.main.enities.services;

import de.angebot.main.enities.AbstactEneties;
import jakarta.persistence.Entity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * Ein Sammel-Lauf eines Discounters. Alle Angebote, die zwischen {@code startedAt} und {@code finishedAt}
 * gespeichert wurden ({@code created_at}), gehören zu diesem Lauf und können gemeinsam gelöscht werden.
 */
@Entity
@Data
@EqualsAndHashCode(callSuper = true)
public class GatherRun extends AbstactEneties {

    private String discounter;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private int saved;
    private String result;
    /** Zeitpunkt, zu dem die Angebote dieses Laufs gelöscht wurden, sonst {@code null}. */
    private LocalDateTime deletedAt;
    private Integer deleted;
}
