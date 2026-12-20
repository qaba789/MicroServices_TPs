package com.example.integration;

import com.example.commandes.GetCommandeRequest;
import com.example.commandes.GetCommandeResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.integration.annotation.ServiceActivator;
import org.springframework.integration.channel.DirectChannel;
import org.springframework.integration.channel.PublishSubscribeChannel;
import org.springframework.integration.channel.QueueChannel;
import org.springframework.integration.config.EnableIntegration;
import org.springframework.integration.dsl.IntegrationFlow;
import org.springframework.integration.dsl.Pollers;
import org.springframework.integration.dsl.Transformers;
import org.springframework.integration.http.dsl.Http;
import org.springframework.integration.scheduling.PollerMetadata;
import org.springframework.integration.ws.dsl.Ws;
import org.springframework.messaging.Message;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.web.client.RestTemplate;
import org.springframework.ws.soap.security.wss4j2.Wss4jSecurityInterceptor;

import java.math.BigDecimal;
import java.util.List;

@Configuration
@EnableIntegration
public class IntegrationConfig {

    private static final Logger log = LoggerFactory.getLogger(IntegrationConfig.class);

    @Bean
    DirectChannel commandeInput() {
        return new DirectChannel();
    }

    @Bean
    PublishSubscribeChannel notifications() {
        return new PublishSubscribeChannel();
    }

    @Bean
    QueueChannel fileTraitement() {
        return new QueueChannel(10);
    }

    @Bean(name = PollerMetadata.DEFAULT_POLLER)
    PollerMetadata poller() {
        return Pollers.fixedDelay(500).maxMessagesPerPoll(1).getObject();
    }

    @ServiceActivator(inputChannel = "notifications")
    public void journaliser(Commande commande) {
        log.info("[notifications] journal : {}", commande);
    }

    @ServiceActivator(inputChannel = "notifications")
    public void envoyerEmail(Commande commande) {
        log.info("[notifications] e-mail simule envoye a {}", commande.getClient());
    }

    @ServiceActivator(inputChannel = "fileTraitement")
    public void traiterFile(Commande commande) {
        log.info("[fileTraitement] traitement de {}", commande);
    }

    @ServiceActivator(inputChannel = "commandesRejetees")
    public void rejeter(Commande commande) {
        log.info("[commandesRejetees] commande rejetee : {}", commande);
        throw new CommandeRejeteeException("Quantite invalide : " + commande.getQuantite());
    }

    @ServiceActivator(inputChannel = "commandesPrioritaires", outputChannel = "produitConfirmation")
    public Produit prioritaire(Message<Produit> message) {
        log.info("[commandesPrioritaires] {}", message.getHeaders().get("commande"));
        return message.getPayload();
    }

    @ServiceActivator(inputChannel = "commandesStandard", outputChannel = "produitConfirmation")
    public Produit standard(Message<Produit> message) {
        log.info("[commandesStandard] {}", message.getHeaders().get("commande"));
        return message.getPayload();
    }

    @Bean
    RestTemplate restTemplateProduits(JetonInterceptor jetonInterceptor) {
        RestTemplate restTemplate = new RestTemplate();
        restTemplate.setInterceptors(List.of(jetonInterceptor));
        return restTemplate;
    }

    @Bean
    IntegrationFlow fluxCommande(@Value("${produits.url}") String produitsUrl, RestTemplate restTemplateProduits) {
        return IntegrationFlow.from("commandeInput")
                .filter(Commande.class, c -> c.getQuantite() > 0, f -> f.discardChannel("commandesRejetees"))
                .enrichHeaders(h -> h.headerFunction("commande", Message::getPayload))
                .handle(Http.outboundGateway(produitsUrl + "/{id}", restTemplateProduits)
                        .uriVariable("id", "payload.produitId")
                        .httpMethod(HttpMethod.GET)
                        .expectedResponseType(Produit.class))
                .route(Message.class, IntegrationConfig::montantEleve,
                        r -> r.channelMapping(true, "commandesPrioritaires")
                                .channelMapping(false, "commandesStandard"))
                .get();
    }

    @Bean
    IntegrationFlow fluxConfirmation() {
        return IntegrationFlow.from("produitConfirmation")
                .transform(Produit.class, p -> new Confirmation(p.getNom()))
                .get();
    }

    @Bean
    Jaxb2Marshaller marshaller() {
        Jaxb2Marshaller marshaller = new Jaxb2Marshaller();
        marshaller.setContextPath("com.example.commandes");
        return marshaller;
    }

    @Bean
    Wss4jSecurityInterceptor securityInterceptor(@Value("${ws.security.client1.password}") String motDePasse) {
        Wss4jSecurityInterceptor interceptor = new Wss4jSecurityInterceptor();
        interceptor.setSecurementActions("Timestamp UsernameToken");
        interceptor.setSecurementUsername("client1");
        interceptor.setSecurementPassword(motDePasse);
        return interceptor;
    }

    @Bean
    IntegrationFlow fluxConsultation(@Value("${commandes.url}") String commandesUrl, Jaxb2Marshaller marshaller,
                                     Wss4jSecurityInterceptor securityInterceptor) {
        return IntegrationFlow.from(Http.inboundGateway("/api/commandes/{id}")
                        .requestMapping(m -> m.methods(HttpMethod.GET))
                        .payloadExpression("#pathVariables.id"))
                .transform(String.class, id -> {
                    GetCommandeRequest requete = new GetCommandeRequest();
                    requete.setId(Long.parseLong(id));
                    return requete;
                })
                .handle(Ws.marshallingOutboundGateway().uri(commandesUrl).marshaller(marshaller)
                        .interceptors(securityInterceptor))
                .transform(GetCommandeResponse.class, r -> new CommandeDto(r.getClient(), r.getMontant()))
                .transform(Transformers.toJson())
                .get();
    }

    private static boolean montantEleve(Message<?> message) {
        Commande commande = (Commande) message.getHeaders().get("commande");
        Produit produit = (Produit) message.getPayload();
        commande.setMontant(produit.getPrix().multiply(BigDecimal.valueOf(commande.getQuantite())));
        return commande.getMontant().compareTo(new BigDecimal("1000")) > 0;
    }
}
