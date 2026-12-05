package de.angebot.main.repositories.discounters;

import de.angebot.main.enities.discounters.Kaufland;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface KauflandRepo extends CrudRepository<Kaufland, Long> {

    @Query("SELECT k FROM Kaufland k WHERE k.bisDate >= CURRENT_DATE")
    List<Kaufland> findCurrentOffers();

    boolean existsByProduktNameAndProduktMakerAndProduktPriseAndVonDate(
            String produktName, String produktMaker, String produktPrise, LocalDate vonDate);

    @Modifying(clearAutomatically = true)
    @Transactional
    @Query("delete from Kaufland k where k.bisDate >= CURRENT_DATE")
    void deleteAllActuel();
}
