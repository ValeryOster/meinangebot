package de.angebot.main.services;

import de.angebot.main.enities.services.GatherRun;
import de.angebot.main.gathering.MainGather;
import de.angebot.main.repositories.services.GatherRunRepo;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Zeigt je Discounter den letzten Sammel-Lauf und löscht auf Wunsch genau die Angebote dieses Laufs
 * (alle Zeilen mit {@code created_at} zwischen Start und Ende des Laufs).
 */
@Slf4j
@Service
public class LastRunService {

    /** Discounter-Name (wie in {@code Gathering#getDiscountName}) → JPA-Entitäten mit seinen Angeboten. */
    private static final Map<String, List<String>> ENTITIES = new LinkedHashMap<>();

    static {
        ENTITIES.put("Penny", List.of("Penny"));
        ENTITIES.put("Aldi-Nord", List.of("Aldi", "Offer"));
        ENTITIES.put("Netto", List.of("Netto"));
        ENTITIES.put("Edeka", List.of("Edeka"));
        ENTITIES.put("Kaufland", List.of("Kaufland"));
    }

    @PersistenceContext
    private EntityManager entityManager;

    private final GatherRunRepo gatherRunRepo;
    private final MainGather mainGather;

    public LastRunService(GatherRunRepo gatherRunRepo, MainGather mainGather) {
        this.gatherRunRepo = gatherRunRepo;
        this.mainGather = mainGather;
    }

    /** Übersicht für die Verwaltung: ein Eintrag je Discounter. */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> overview() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<String, List<String>> entry : ENTITIES.entrySet()) {
            String discounter = entry.getKey();
            String mainEntity = entry.getValue().get(0);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("discounter", discounter);
            row.put("current", entityManager.createQuery(
                            "select count(e) from " + mainEntity + " e where e.bisDate >= CURRENT_DATE", Long.class)
                    .getSingleResult());

            Optional<GatherRun> lastRun = gatherRunRepo.findFirstByDiscounterOrderByStartedAtDesc(discounter);
            if (lastRun.isPresent()) {
                GatherRun run = lastRun.get();
                row.put("startedAt", run.getStartedAt());
                row.put("finishedAt", run.getFinishedAt());
                row.put("result", run.getResult());
                row.put("deletedAt", run.getDeletedAt());
                row.put("deleted", run.getDeleted());
                row.put("deletable", run.getDeletedAt() == null
                        ? count(mainEntity, run.getStartedAt(), run.getFinishedAt()) : 0L);
            } else {
                row.put("deletable", 0L);
            }
            rows.add(row);
        }
        return rows;
    }

    /**
     * Löscht die Angebote des letzten Sammel-Laufs eines Discounters.
     *
     * @return Ergebnis mit Anzahl gelöschter Angebote und Meldung
     */
    @Transactional
    public Map<String, Object> deleteLastRun(String discounter) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("discounter", discounter);
        List<String> entities = ENTITIES.get(discounter);
        if (entities == null) {
            result.put("deleted", 0);
            result.put("message", "Unbekannter Discounter: " + discounter);
            return result;
        }
        if (mainGather.isRunning()) {
            result.put("deleted", 0);
            result.put("message", "Es läuft gerade ein Sammel-Lauf – bitte danach löschen.");
            return result;
        }
        Optional<GatherRun> lastRun = gatherRunRepo.findFirstByDiscounterOrderByStartedAtDesc(discounter);
        if (lastRun.isEmpty()) {
            result.put("deleted", 0);
            result.put("message", "Für " + discounter + " ist noch kein Sammel-Lauf protokolliert.");
            return result;
        }
        GatherRun run = lastRun.get();
        if (run.getDeletedAt() != null) {
            result.put("deleted", 0);
            result.put("message", "Der letzte Lauf von " + discounter + " wurde bereits gelöscht.");
            return result;
        }

        int deleted = 0;
        for (int i = 0; i < entities.size(); i++) {
            int count = entityManager.createQuery("delete from " + entities.get(i)
                            + " e where e.createdAt >= :from and e.createdAt <= :to")
                    .setParameter("from", run.getStartedAt())
                    .setParameter("to", run.getFinishedAt())
                    .executeUpdate();
            if (i == 0) {
                deleted = count; // Aldi: Zeilen in "offers" sind Kopien und zählen nicht doppelt
            }
        }
        run.setDeletedAt(LocalDateTime.now());
        run.setDeleted(deleted);
        gatherRunRepo.save(run);
        log.info("Letzter Sammel-Lauf von {} ({} – {}) gelöscht: {} Angebote.",
                discounter, run.getStartedAt(), run.getFinishedAt(), deleted);

        result.put("deleted", deleted);
        result.put("message", deleted + " Angebote von " + discounter + " gelöscht.");
        return result;
    }

    private long count(String entity, LocalDateTime from, LocalDateTime to) {
        return entityManager.createQuery("select count(e) from " + entity
                        + " e where e.createdAt >= :from and e.createdAt <= :to", Long.class)
                .setParameter("from", from)
                .setParameter("to", to)
                .getSingleResult();
    }
}
