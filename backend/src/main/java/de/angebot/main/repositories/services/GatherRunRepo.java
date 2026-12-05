package de.angebot.main.repositories.services;

import de.angebot.main.enities.services.GatherRun;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface GatherRunRepo extends CrudRepository<GatherRun, Long> {

    /** Letzter Lauf eines Discounters (auch ohne neue Angebote oder bereits gelöscht). */
    Optional<GatherRun> findFirstByDiscounterOrderByStartedAtDesc(String discounter);
}
