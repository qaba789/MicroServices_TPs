package ma.ensakh.messagerie;

import javax.activation.DataHandler;
import javax.activation.FileDataSource;
import javax.mail.AuthenticationFailedException;
import javax.mail.Authenticator;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.AddressException;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeBodyPart;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.MimeMultipart;
import java.io.File;
import java.util.Properties;

public class EmailSender {

    private static Session creerSession() {
        Properties proprietes = new Properties();
        proprietes.put("mail.smtp.host", MailConfig.get("smtp.host"));
        proprietes.put("mail.smtp.port", MailConfig.get("smtp.port"));
        proprietes.put("mail.smtp.auth", "true");
        proprietes.put("mail.smtp.starttls.enable", "true");
        String utilisateur = MailConfig.get("mail.username");
        String motDePasse = MailConfig.get("mail.password");
        return Session.getInstance(proprietes, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(utilisateur, motDePasse);
            }
        });
    }

    public static boolean envoyerTexte(String destinataires, String objet, String contenu) {
        return envoyerTexte(destinataires, null, objet, contenu);
    }

    public static boolean envoyerTexte(String destinataires, String copie, String objet, String contenu) {
        try {
            MimeMessage message = creerMessage(destinataires, copie, objet);
            message.setText(contenu, "utf-8");
            return envoyer(message);
        } catch (MessagingException e) {
            return afficherErreur(e);
        }
    }

    public static boolean envoyerHtml(String destinataires, String objet, String html) {
        try {
            MimeMessage message = creerMessage(destinataires, null, objet);
            message.setContent(html, "text/html; charset=utf-8");
            return envoyer(message);
        } catch (MessagingException e) {
            return afficherErreur(e);
        }
    }

    public static boolean envoyerAvecPiece(String destinataires, String objet, String contenu, String cheminFichier) {
        File fichier = new File(cheminFichier);
        if (!fichier.isFile()) {
            System.out.println("Erreur : fichier introuvable (" + cheminFichier + "), aucun email envoyé");
            return false;
        }
        try {
            MimeMessage message = creerMessage(destinataires, null, objet);
            MimeBodyPart texte = new MimeBodyPart();
            texte.setText(contenu, "utf-8");
            MimeBodyPart piece = new MimeBodyPart();
            piece.setDataHandler(new DataHandler(new FileDataSource(fichier)));
            piece.setFileName(fichier.getName());
            MimeMultipart multipart = new MimeMultipart();
            multipart.addBodyPart(texte);
            multipart.addBodyPart(piece);
            message.setContent(multipart);
            return envoyer(message);
        } catch (MessagingException e) {
            return afficherErreur(e);
        }
    }

    private static MimeMessage creerMessage(String destinataires, String copie, String objet)
            throws MessagingException {
        MimeMessage message = new MimeMessage(creerSession());
        message.setFrom(new InternetAddress(MailConfig.get("mail.username")));
        message.setRecipients(Message.RecipientType.TO, adresses(destinataires));
        if (copie != null && !copie.isBlank()) {
            message.setRecipients(Message.RecipientType.CC, adresses(copie));
        }
        message.setSubject(objet, "utf-8");
        return message;
    }

    private static boolean envoyer(MimeMessage message) throws MessagingException {
        Transport.send(message);
        System.out.println("Email envoyé avec succès !");
        return true;
    }

    private static boolean afficherErreur(MessagingException e) {
        if (e instanceof AddressException adresse) {
            System.out.println("Erreur : adresse invalide (" + adresse.getRef() + ")");
        } else if (e instanceof AuthenticationFailedException) {
            System.out.println("Erreur : authentification refusée, vérifiez mail.username et mail.password");
        } else {
            System.out.println("Erreur d'envoi : " + e.getMessage());
        }
        return false;
    }

    private static InternetAddress[] adresses(String liste) throws AddressException {
        InternetAddress[] adresses = InternetAddress.parse(liste, true);
        for (InternetAddress adresse : adresses) {
            adresse.validate();
        }
        return adresses;
    }

    public static void main(String[] args) {
        String destinataire = MailConfig.get("mail.recipient");
        envoyerTexte(destinataire, "Test texte",
                "Bonjour, ceci est un email texte envoyé par le service de scolarité.");
        envoyerHtml(destinataire, "Test HTML",
                "<h1>Service de scolarité</h1>"
                        + "<p>Votre inscription est <b>validée</b>.</p>"
                        + "<ul><li>Filière : GI</li><li>Année : 2026-2027</li></ul>");
        envoyerAvecPiece(destinataire, "Test pièce jointe",
                "Veuillez trouver votre reçu en pièce jointe.", "recu.txt");
    }
}
