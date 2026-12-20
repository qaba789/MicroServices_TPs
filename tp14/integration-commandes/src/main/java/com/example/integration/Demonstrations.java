package com.example.integration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.integration.channel.PublishSubscribeChannel;
import org.springframework.integration.channel.QueueChannel;
import org.springframework.integration.support.MessageBuilder;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;

@Component
public class Demonstrations implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(Demonstrations.class);

    private final PublishSubscribeChannel notifications;
    private final QueueChannel fileTraitement;

    public Demonstrations(PublishSubscribeChannel notifications, QueueChannel fileTraitement) {
        this.notifications = notifications;
        this.fileTraitement = fileTraitement;
    }

    @Override
    public void run(String... args) {
        Message<Commande> message = MessageBuilder
                .withPayload(new Commande("Client 1", 1L, 2))
                .setHeader("origine", "portail-web")
                .build();
        log.info("[C2] id = {}", message.getHeaders().getId());
        log.info("[C2] timestamp = {}", message.getHeaders().getTimestamp());
        log.info("[C2] origine = {}", message.getHeaders().get("origine"));

        notifications.send(message);

        for (int i = 1; i <= 5; i++) {
            fileTraitement.send(MessageBuilder.withPayload(new Commande("Client " + i, (long) i, i)).build());
            log.info("[fileTraitement] envoi du message {}", i);
        }
    }
}
