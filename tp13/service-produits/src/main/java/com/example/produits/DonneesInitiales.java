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
            controller.creer(new Produit(null, "Produit 1", new BigDecimal("29.90"), 50));
            controller.creer(new Produit(null, "Produit 2", new BigDecimal("15.50"), 80));
            controller.creer(new Produit(null, "Produit 3", new BigDecimal("1899.00"), 10));
            controller.creer(new Produit(null, "Produit 4", new BigDecimal("349.00"), 25));
            controller.creer(new Produit(null, "Produit 5", new BigDecimal("8999.00"), 5));
        };
    }
}
