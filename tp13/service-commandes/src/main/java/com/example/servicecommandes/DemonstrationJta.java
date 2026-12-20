package com.example.servicecommandes;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class DemonstrationJta implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemonstrationJta.class);

    private final CommandeService service;
    private final CommandeRepository commandeRepo;
    private final StockRepository stockRepo;

    public DemonstrationJta(CommandeService service, CommandeRepository commandeRepo, StockRepository stockRepo) {
        this.service = service;
        this.commandeRepo = commandeRepo;
        this.stockRepo = stockRepo;
    }

    @Override
    public void run(String... args) {
        Commande commande = new Commande(null, "Client 1", 1L, 2, null, null);
        afficher("Etat initial");
        try {
            service.passerCommande(commande, true);
        } catch (IllegalStateException e) {
            log.info("[JTA] transaction annulee : {}", e.getMessage());
        }
        afficher("Apres l'echec");
    }

    private void afficher(String etape) {
        log.info("[JTA] {} : SELECT COUNT(*) FROM commande = {}, stock du produit 1 = {}",
                etape, commandeRepo.compter(), stockRepo.quantite(1L));
    }
}
