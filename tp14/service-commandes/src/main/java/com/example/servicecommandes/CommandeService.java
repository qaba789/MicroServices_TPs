package com.example.servicecommandes;

import com.example.commandes.CreerCommandeRequest;
import com.example.commandes.CreerCommandeResponse;
import com.example.commandes.GetCommandeResponse;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class CommandeService {

    private final List<Commande> commandes = new CopyOnWriteArrayList<>();
    private final AtomicLong sequence = new AtomicLong(100);
    private final CommandeGateway gateway;
    private final CommandeRepository commandeRepo;
    private final StockRepository stockRepo;
    private final JmsTemplate jms;

    public CommandeService(CommandeGateway gateway, CommandeRepository commandeRepo,
                           StockRepository stockRepo, JmsTemplate jms) {
        this.gateway = gateway;
        this.commandeRepo = commandeRepo;
        this.stockRepo = stockRepo;
        this.jms = jms;
        commandes.add(new Commande(42L, "Client 1", 3L, 1, new BigDecimal("1899.00"), "VALIDEE"));
        commandes.add(new Commande(7L, "Client 2", 2L, 4, new BigDecimal("62.00"), "VALIDEE"));
    }

    public Commande trouver(Long id) {
        return commandes.stream()
                .filter(c -> c.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new CommandeIntrouvableException(id));
    }

    public GetCommandeResponse chercher(Long id) {
        Commande commande = trouver(id);
        GetCommandeResponse reponse = new GetCommandeResponse();
        reponse.setClient(commande.getClient());
        reponse.setMontant(commande.getMontant());
        return reponse;
    }

    public CreerCommandeResponse creer(CreerCommandeRequest requete) {
        Commande commande = new Commande(null, requete.getClient(), requete.getProduitId(),
                requete.getQuantite(), null, null);
        CreerCommandeResponse reponse = new CreerCommandeResponse();
        try {
            Confirmation confirmation = gateway.traiter(commande);
            commande.setStatut("VALIDEE");
            reponse.setMessage("Commande validee pour le produit " + confirmation.getMessage());
        } catch (HttpStatusCodeException e) {
            commande.setStatut("REJETEE");
            reponse.setMessage(e.getResponseBodyAs(Confirmation.class).getMessage());
        } catch (ResourceAccessException e) {
            commande.setStatut("REJETEE");
            reponse.setMessage("Service d'integration indisponible");
        }
        enregistrer(commande);
        reponse.setId(commande.getId());
        reponse.setStatut(commande.getStatut());
        return reponse;
    }

    public void enregistrer(Commande commande) {
        commande.setId(sequence.incrementAndGet());
        commandes.add(commande);
    }

    @Transactional
    public void passerCommande(Commande c, boolean simulerEchec) {
        commandeRepo.save(c);
        stockRepo.decrementer(c);
        if (simulerEchec) {
            throw new IllegalStateException("Echec simule apres la mise a jour du stock");
        }
        jms.convertAndSend("stock", c);
    }
}
