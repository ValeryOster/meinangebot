package de.angebot.main.services;


import de.angebot.main.enities.AbstactEneties;
import de.angebot.main.enities.discounters.*;
import de.angebot.main.repositories.discounters.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class DiscounterService {
    private final PennyRepo pennyRepo;
    private final AldiRepo aldiRepo;
    private final NettoRepo nettoRepo;
    private final EdekaRepo edekaRepo;
    private final KauflandRepo kauflandRepo;

    public DiscounterService(PennyRepo pennyRepo, AldiRepo aldiRepo, NettoRepo nettoRepo, EdekaRepo edekaRepo,
                             KauflandRepo kauflandRepo) {
        this.pennyRepo = pennyRepo;
        this.aldiRepo = aldiRepo;
        this.nettoRepo = nettoRepo;
        this.edekaRepo = edekaRepo;
        this.kauflandRepo = kauflandRepo;
    }

    public List<Penny> pennyCurrentOffers() {
        return pennyRepo.findCurrentOffers();
    }

    public List<Aldi> aldiCurrentOffers() {
        return aldiRepo.findCurrentOffers();
    }

    public List<Netto> nettoCurrentOffers() {
        return nettoRepo.findCurrentOffers();
    }

    public List<Kaufland> kauflandCurrentOffers() {
        return kauflandRepo.findCurrentOffers();
    }

    public List<Edeka> edekaCurrentOffers() {
        return edekaRepo.findCurrentOffers();
    }

    public Map<String, List<? extends AbstactEneties>> getSelectedDiscounters(List<String> discounters) {
        return  getOffersFromList(discounters);
    }


    public Map<String, List<? extends AbstactEneties>>  getOffersFromList(List<String> discounters) {
        Map<String, List<? extends AbstactEneties>> discountersMap = new HashMap<>();
        for (String discounter : discounters) {
            if (discounter.equalsIgnoreCase("penny")) {
                List<Penny> pennies = pennyCurrentOffers();
                if (!pennies.isEmpty()) {
                    discountersMap.put("Penny", pennies);
                }
            }
            else if (discounter.equalsIgnoreCase("aldi")) {
                List<Aldi> aldiList = aldiCurrentOffers();
                if (!aldiList.isEmpty()) {
                    discountersMap.put("Aldi", aldiList);
                }
            }
            else if (discounter.equalsIgnoreCase("netto")) {
                List<Netto> nettoList = nettoCurrentOffers();
                if (!nettoList.isEmpty()) {
                    discountersMap.put("Netto", nettoList);
                }
            } else if (discounter.equalsIgnoreCase("kaufland")) {
                List<Kaufland> kauflandList = kauflandCurrentOffers();
                if (!kauflandList.isEmpty()) {
                    discountersMap.put("Kaufland", kauflandList);
                }
            } else if (discounter.equalsIgnoreCase("edeka")) {
                List<Edeka> edekaList = edekaCurrentOffers();
                if (!edekaList.isEmpty()) {
                    discountersMap.put("Edeka", edekaList);
                }
            }
        }
        return discountersMap;
    }
}
