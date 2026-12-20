package ma.ensakh.messagerie;

import javax.mail.Address;
import javax.mail.AuthenticationFailedException;
import javax.mail.Flags;
import javax.mail.Folder;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.Multipart;
import javax.mail.Part;
import javax.mail.Session;
import javax.mail.Store;
import javax.mail.search.FlagTerm;
import javax.mail.search.SubjectTerm;
import java.io.IOException;
import java.util.Properties;

public class EmailReaderIMAP {

    public static void main(String[] args) {
        Properties props = new Properties();
        props.put("mail.store.protocol", "imaps");
        props.put("mail.imaps.host", MailConfig.get("imap.host"));
        props.put("mail.imaps.port", MailConfig.get("imap.port"));
        props.put("mail.imaps.ssl.enable", "true");
        props.put("mail.imaps.peek", "true");

        Store store = null;
        Folder inbox = null;
        try {
            Session session = Session.getInstance(props);
            store = session.getStore("imaps");
            store.connect(MailConfig.get("imap.host"),
                    MailConfig.get("mail.username"), MailConfig.get("mail.password"));

            inbox = store.getFolder("INBOX");
            inbox.open(Folder.READ_ONLY);

            System.out.println("\n===== BOÎTE DE RÉCEPTION =====");
            listerMessages(inbox, 5);

            System.out.println("\n===== CONTENU DU DERNIER EMAIL =====");
            lireDernier(inbox);

            System.out.println("\n===== PIÈCES JOINTES =====");
            piecesDuMessage(inbox, "jointe");

            inbox.close(false);
            inbox.open(Folder.READ_WRITE);

            System.out.println("\n===== MODIFICATION DE L'ÉTAT =====");
            changerEtat(inbox);

            inbox.close(false);
            inbox.open(Folder.READ_ONLY);

            System.out.println("\n===== RECHERCHE PAR OBJET =====");
            rechercher(inbox, "Test");

            inbox.close(false);
            System.out.println("\n===== LISTE DES DOSSIERS IMAP =====");
            listerDossiers(store);
        } catch (AuthenticationFailedException e) {
            System.out.println("Erreur : connexion IMAP refusée (" + e.getMessage() + ")");
        } catch (MessagingException | IOException e) {
            System.out.println("Erreur IMAP : " + e.getMessage());
        } finally {
            fermerDossier(inbox);
            try {
                if (store != null && store.isConnected()) {
                    store.close();
                }
            } catch (MessagingException e) {
                System.out.println("Erreur à la fermeture : " + e.getMessage());
            }
        }
    }

    private static void fermerDossier(Folder dossier) {
        try {
            if (dossier != null && dossier.isOpen()) {
                dossier.close(false);
            }
        } catch (MessagingException e) {
            System.out.println("Erreur à la fermeture : " + e.getMessage());
        }
    }

    public static void listerMessages(Folder inbox, int nombre) throws MessagingException {
        int total = inbox.getMessageCount();
        System.out.println("Nombre de messages : " + total);
        System.out.println("Nombre de messages non lus : " + inbox.getUnreadMessageCount());
        if (total == 0 || nombre <= 0) {
            return;
        }
        Message[] messages = inbox.getMessages(Math.max(1, total - nombre + 1), total);
        for (int i = messages.length - 1; i >= 0; i--) {
            afficher(messages[i]);
        }
    }

    public static void lireDernier(Folder inbox) throws MessagingException, IOException {
        int total = inbox.getMessageCount();
        if (total == 0) {
            System.out.println("La boîte de réception est vide");
            return;
        }
        Message message = inbox.getMessage(total);
        afficher(message);
        System.out.println(getEmailContent(message));
    }

    public static void piecesDuMessage(Folder inbox, String objet) throws MessagingException, IOException {
        Message[] trouves = inbox.search(new SubjectTerm(objet));
        if (trouves.length == 0) {
            System.out.println("Aucun message avec l'objet : " + objet);
            return;
        }
        Message message = trouves[trouves.length - 1];
        afficher(message);
        listerPiecesJointes(message);
    }

    public static void changerEtat(Folder inbox) throws MessagingException {
        Message[] nonLus = inbox.search(new FlagTerm(new Flags(Flags.Flag.SEEN), false));
        if (nonLus.length == 0) {
            System.out.println("Aucun message non lu");
            return;
        }
        Message message = nonLus[nonLus.length - 1];
        System.out.println("Objet : " + message.getSubject());
        System.out.println("État avant modification : " + etat(message));
        message.setFlag(Flags.Flag.SEEN, true);
        System.out.println("État après marquage comme lu : " + etat(message));
        message.setFlag(Flags.Flag.SEEN, false);
        System.out.println("État après marquage comme non lu : " + etat(message));
    }

    public static void rechercher(Folder inbox, String mot) throws MessagingException {
        Message[] trouves = inbox.search(new SubjectTerm(mot));
        System.out.println("Nombre de messages trouvés pour « " + mot + " » : " + trouves.length);
        for (Message message : trouves) {
            afficher(message);
        }

        Message[] nonLus = inbox.search(new FlagTerm(new Flags(Flags.Flag.SEEN), false));
        System.out.println("\n===== MESSAGES NON LUS =====");
        System.out.println("Nombre de messages non lus : " + nonLus.length);
        for (int i = nonLus.length - 1; i >= Math.max(0, nonLus.length - 5); i--) {
            afficher(nonLus[i]);
        }
    }

    public static void listerDossiers(Store store) throws MessagingException {
        for (Folder dossier : store.getDefaultFolder().list("*")) {
            System.out.println("- " + dossier.getFullName());
        }

        Folder envoyes = store.getFolder("[Gmail]/Sent Mail");
        try {
            if (!envoyes.exists()) {
                System.out.println("Dossier des messages envoyés introuvable");
                return;
            }
            envoyes.open(Folder.READ_ONLY);
            if (envoyes.getMessageCount() > 0) {
                Message dernier = envoyes.getMessage(envoyes.getMessageCount());
                System.out.println("Dernier message de " + envoyes.getFullName() + " : " + dernier.getSubject());
            }
        } finally {
            fermerDossier(envoyes);
        }
    }

    public static String getEmailContent(Part part) throws MessagingException, IOException {
        if (part.isMimeType("text/plain") || part.isMimeType("text/html")) {
            return (String) part.getContent();
        }
        if (part.isMimeType("multipart/*")) {
            Multipart multipart = (Multipart) part.getContent();
            StringBuilder contenu = new StringBuilder();
            for (int i = 0; i < multipart.getCount(); i++) {
                Part sousPartie = multipart.getBodyPart(i);
                if (Part.ATTACHMENT.equalsIgnoreCase(sousPartie.getDisposition())) {
                    continue;
                }
                contenu.append(getEmailContent(sousPartie));
            }
            return contenu.toString();
        }
        return "";
    }

    public static void listerPiecesJointes(Message message) throws MessagingException, IOException {
        if (!message.isMimeType("multipart/*")) {
            System.out.println("Aucune pièce jointe");
            return;
        }
        Multipart multipart = (Multipart) message.getContent();
        for (int i = 0; i < multipart.getCount(); i++) {
            Part partie = multipart.getBodyPart(i);
            if (Part.ATTACHMENT.equalsIgnoreCase(partie.getDisposition())) {
                System.out.println("Pièce jointe : " + partie.getFileName());
            }
        }
    }

    private static void afficher(Message message) throws MessagingException {
        Address[] from = message.getFrom();
        System.out.println("--------------------");
        System.out.println("De : " + (from != null && from.length > 0 ? from[0] : "Inconnu"));
        System.out.println("Objet : " + message.getSubject());
        System.out.println("Date : " + message.getSentDate());
        System.out.println("État : " + etat(message));
    }

    private static String etat(Message message) throws MessagingException {
        return message.isSet(Flags.Flag.SEEN) ? "Lu" : "Non lu";
    }

}
