package com.example.produits;

import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@RestController
public class ProduitController {

    private static final String SUNSET = DateTimeFormatter.RFC_1123_DATE_TIME
            .format(ZonedDateTime.of(2027, 6, 30, 23, 59, 59, 0, ZoneOffset.UTC));

    private final Map<Long, ProduitV2> produits = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    @GetMapping(value = {"/api/produits", "/api/v1/produits"}, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<Produit>> listerV1() {
        return v1(HttpStatus.OK, produits.values().stream().map(ProduitV2::versV1).toList());
    }

    @GetMapping("/api/v2/produits")
    public List<ProduitV2> listerV2() {
        return List.copyOf(produits.values());
    }

    @GetMapping(value = "/api/produits", headers = "X-API-Version=2")
    public List<ProduitV2> listerV2ParEntete() {
        return listerV2();
    }

    @GetMapping(value = "/api/produits", produces = "application/vnd.soa.v2+json")
    public List<ProduitV2> listerV2ParMediaType() {
        return listerV2();
    }

    @GetMapping({"/api/produits/{id}", "/api/v1/produits/{id}"})
    public ResponseEntity<Produit> detail(@PathVariable Long id) {
        ProduitV2 produit = produits.get(id);
        return produit == null ? v1(HttpStatus.NOT_FOUND, null) : v1(HttpStatus.OK, produit.versV1());
    }

    @GetMapping("/api/v2/produits/{id}")
    public ResponseEntity<ProduitV2> detailV2(@PathVariable Long id) {
        ProduitV2 produit = produits.get(id);
        return produit == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(produit);
    }

    @PostMapping({"/api/produits", "/api/v1/produits"})
    public ResponseEntity<Produit> creer(@RequestBody Produit produit) {
        ProduitV2 cree = ajouter(new ProduitV2(null, produit.getNom(), produit.getPrix(), produit.getStock(), null));
        return v1(HttpStatus.CREATED, cree.versV1());
    }

    @DeleteMapping("/api/produits/{id}")
    @PreAuthorize("hasAuthority('SCOPE_produits.write')")
    public ResponseEntity<Void> supprimer(@PathVariable Long id) {
        return produits.remove(id) == null ? v1(HttpStatus.NOT_FOUND, null) : v1(HttpStatus.NO_CONTENT, null);
    }

    public ProduitV2 ajouter(ProduitV2 produit) {
        ProduitV2 cree = new ProduitV2(sequence.incrementAndGet(), produit.nom(), produit.prix(), produit.stock(),
                produit.categorie());
        produits.put(cree.id(), cree);
        return cree;
    }

    private static <T> ResponseEntity<T> v1(HttpStatus statut, T corps) {
        return ResponseEntity.status(statut)
                .header("Deprecation", "true")
                .header("Sunset", SUNSET)
                .body(corps);
    }
}
