package ma.ensakh.messagerie;

import java.io.FileInputStream;
import java.io.IOException;
import java.util.Properties;

public class MailConfig {

    private static final Properties PROPS = new Properties();

    static {
        try (FileInputStream input = new FileInputStream("config.properties")) {
            PROPS.load(input);
        } catch (IOException e) {
            throw new IllegalStateException("Impossible de lire config.properties", e);
        }
    }

    public static String get(String cle) {
        String valeur = PROPS.getProperty(cle);
        if (valeur == null) {
            throw new IllegalStateException(cle + " est absente de config.properties");
        }
        if (valeur.isBlank()) {
            throw new IllegalStateException(cle + " est vide dans config.properties");
        }
        return valeur.trim();
    }

    public static void main(String[] args) {
        System.out.println("smtp.host = " + get("smtp.host"));
        System.out.println("imap.port = " + get("imap.port"));
    }
}
