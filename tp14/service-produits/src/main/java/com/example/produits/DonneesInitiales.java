package com.example.produits;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;

@Configuration
public class DonneesInitiales {

    @Bean
    CommandLineRunner initialiserProduits(ProduitController controller) {
        return args -> {
            controller.ajouter(new ProduitV2(null, "Produit 1", new BigDecimal("29.90"), 50, "Categorie 1"));
            controller.ajouter(new ProduitV2(null, "Produit 2", new BigDecimal("15.50"), 80, "Categorie 1"));
            controller.ajouter(new ProduitV2(null, "Produit 3", new BigDecimal("1899.00"), 10, "Categorie 2"));
            controller.ajouter(new ProduitV2(null, "Produit 4", new BigDecimal("349.00"), 25, "Categorie 3"));
            controller.ajouter(new ProduitV2(null, "Produit 5", new BigDecimal("8999.00"), 5, "Categorie 4"));
        };
    }
}
