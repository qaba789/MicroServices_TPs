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
import java.io.IOException;
import java.util.Properties;

public class EmailReaderPOP3 {

    public static void lirePOP3() {
        Properties props = new Properties();
        props.put("mail.store.protocol", "pop3s");
        props.put("mail.pop3s.host", MailConfig.get("pop.host"));
        props.put("mail.pop3s.port", MailConfig.get("pop.port"));
        props.put("mail.pop3s.ssl.enable", "true");

        Store store = null;
        Folder inbox = null;
        try {
            Session session = Session.getInstance(props);
            store = session.getStore("pop3s");
            store.connect(MailConfig.get("pop.host"),
                    MailConfig.get("mail.username"), MailConfig.get("mail.password"));
            inbox = store.getFolder("INBOX");
            inbox.open(Folder.READ_ONLY);

            int total = inbox.getMessageCount();
            System.out.println("Nombre total de messages : " + total);
            if (total == 0) {
                System.out.println("La boîte de réception est vide");
                return;
            }

            System.out.println("\n===== PREMIERS EMAILS POP3 =====");
            for (Message message : inbox.getMessages(1, Math.min(3, total))) {
                afficher(message);
            }
            System.out.println("\n===== DERNIERS EMAILS POP3 =====");
            for (Message message : inbox.getMessages(Math.max(1, total - 2), total)) {
                afficher(message);
            }

            Message dernier = inbox.getMessage(total);
            System.out.println("\n===== CONTENU DU DERNIER EMAIL =====");
            System.out.println(contenu(dernier));

            System.out.println("\n===== TEST DE MODIFICATION DE L'ÉTAT =====");
            Flags permanents = inbox.getPermanentFlags();
            System.out.println("L'indicateur SEEN est pris en charge : "
                    + (permanents.contains(Flags.Flag.SEEN) ? "oui" : "non"));
            dernier.setFlag(Flags.Flag.SEEN, true);
            System.out.println("État après modification : " + (dernier.isSet(Flags.Flag.SEEN) ? "Lu" : "Non lu"));
            System.out.println("Cette modification n'est pas persistante sur le serveur.");
        } catch (AuthenticationFailedException e) {
            System.out.println("Erreur : connexion POP3 refusée (" + e.getMessage()
                    + "). Vérifiez que l'accès POP est activé dans Gmail.");
        } catch (MessagingException | IOException e) {
            System.out.println("Erreur POP3 : " + e.getMessage());
        } finally {
            try {
                if (inbox != null && inbox.isOpen()) {
                    inbox.close(false);
                }
            } catch (MessagingException e) {
                System.out.println("Erreur à la fermeture : " + e.getMessage());
            }
            try {
                if (store != null && store.isConnected()) {
                    store.close();
                }
            } catch (MessagingException e) {
                System.out.println("Erreur à la fermeture : " + e.getMessage());
            }
        }
    }

    private static String contenu(Part part) throws MessagingException, IOException {
        String texte = chercher(part, "text/plain");
        if (texte.isEmpty()) {
            texte = chercher(part, "text/html");
        }
        return texte;
    }

    private static String chercher(Part part, String type) throws MessagingException, IOException {
        if (Part.ATTACHMENT.equalsIgnoreCase(part.getDisposition())) {
            return "";
        }
        if (part.isMimeType(type)) {
            Object contenu = part.getContent();
            return contenu instanceof String ? (String) contenu : "";
        }
        if (part.isMimeType("multipart/*")) {
            Multipart multipart = (Multipart) part.getContent();
            for (int i = 0; i < multipart.getCount(); i++) {
                String trouve = chercher(multipart.getBodyPart(i), type);
                if (!trouve.isEmpty()) {
                    return trouve;
                }
            }
        }
        return "";
    }

    private static void afficher(Message message) throws MessagingException {
        Address[] from = message.getFrom();
        System.out.println("------------------------------");
        System.out.println("De : " + (from != null && from.length > 0 ? from[0] : "Inconnu"));
        System.out.println("Objet : " + message.getSubject());
        System.out.println("Date : " + message.getSentDate());
    }

    public static void main(String[] args) {
        lirePOP3();
    }
}
