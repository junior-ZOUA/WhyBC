package com.example.wybc.reseau;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Petit codec JSON pour les enveloppes de discussion (objets plats de chaînes).
 * Il est volontairement strict : aucune donnée après l'objet, aucune clé
 * dupliquée et aucune séquence d'échappement incorrecte ne sont acceptées.
 */
public final class JsonChat {

    public static final int TAILLE_MAX_JSON = 64 * 1024;

    private JsonChat() {}

    /** Sérialise une enveloppe réseau en objet JSON plat. */
    public static String encoder(MessageReseau message) {
        if (message == null) throw new IllegalArgumentException("Le message ne peut pas être null.");
        Map<String, String> champs = new LinkedHashMap<>();
        champs.put("type", message.type());
        champs.put("conversation", message.conversation());
        champs.put("auteur", message.auteur());
        champs.put("matricule", message.matricule());
        champs.put("role", message.role());
        champs.put("contenu", message.contenu());
        champs.put("heure", message.heure());
        champs.put("idClient", message.idClient());
        return encoder(champs);
    }

    /** Sérialise des champs plats en objet JSON. */
    public static String encoder(Map<String, String> champs) {
        if (champs == null) throw new IllegalArgumentException("Les champs ne peuvent pas être null.");
        StringBuilder resultat = new StringBuilder("{");
        boolean premier = true;
        for (Map.Entry<String, String> entree : champs.entrySet()) {
            if (!premier) resultat.append(',');
            premier = false;
            resultat.append(quotter(entree.getKey())).append(':').append(quotter(entree.getValue()));
            if (resultat.length() > TAILLE_MAX_JSON) {
                throw new IllegalArgumentException("Le message JSON dépasse la taille maximale autorisée.");
            }
        }
        resultat.append('}');
        if (resultat.length() > TAILLE_MAX_JSON) {
            throw new IllegalArgumentException("Le message JSON dépasse la taille maximale autorisée.");
        }
        return resultat.toString();
    }

    /**
     * Analyse un objet JSON dont les clés et les valeurs sont des chaînes.
     * @return les champs ou {@code null} lorsque le JSON est invalide.
     */
    public static Map<String, String> decoder(String json) {
        if (json == null || json.length() > TAILLE_MAX_JSON) return null;
        try {
            return new Analyseur(json).objet();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String quotter(String valeur) {
        String texte = valeur == null ? "" : valeur;
        StringBuilder resultat = new StringBuilder(texte.length() + 8).append('"');
        for (int i = 0; i < texte.length(); i++) {
            char c = texte.charAt(i);
            switch (c) {
                case '"' -> resultat.append("\\\"");
                case '\\' -> resultat.append("\\\\");
                case '\b' -> resultat.append("\\b");
                case '\f' -> resultat.append("\\f");
                case '\n' -> resultat.append("\\n");
                case '\r' -> resultat.append("\\r");
                case '\t' -> resultat.append("\\t");
                default -> {
                    if (c < 0x20) {
                        resultat.append("\\u");
                        String hex = Integer.toHexString(c);
                        resultat.append("0".repeat(4 - hex.length())).append(hex);
                    } else if (Character.isHighSurrogate(c)) {
                        if (i + 1 >= texte.length() || !Character.isLowSurrogate(texte.charAt(i + 1))) {
                            throw new IllegalArgumentException("Séquence Unicode invalide.");
                        }
                        resultat.append(c).append(texte.charAt(++i));
                    } else if (Character.isLowSurrogate(c)) {
                        throw new IllegalArgumentException("Séquence Unicode invalide.");
                    } else {
                        resultat.append(c);
                    }
                }
            }
        }
        return resultat.append('"').toString();
    }

    private static final class Analyseur {
        private final String source;
        private int position;

        private Analyseur(String source) {
            this.source = source;
        }

        private Map<String, String> objet() {
            espaces();
            exiger('{');
            espaces();
            Map<String, String> champs = new LinkedHashMap<>();
            if (consommer('}')) {
                espaces();
                fin();
                return champs;
            }
            while (true) {
                espaces();
                String cle = chaine();
                espaces();
                exiger(':');
                espaces();
                String valeur = chaine();
                if (champs.containsKey(cle)) throw invalide();
                champs.put(cle, valeur);
                espaces();
                if (consommer('}')) break;
                exiger(',');
            }
            espaces();
            fin();
            return champs;
        }

        private String chaine() {
            exiger('"');
            StringBuilder valeur = new StringBuilder();
            while (position < source.length()) {
                char c = source.charAt(position++);
                if (c == '"') {
                    verifierSurrogates(valeur);
                    return valeur.toString();
                }
                if (c < 0x20) throw invalide();
                if (c != '\\') {
                    valeur.append(c);
                    continue;
                }
                if (position >= source.length()) throw invalide();
                char echappement = source.charAt(position++);
                switch (echappement) {
                    case '"' -> valeur.append('"');
                    case '\\' -> valeur.append('\\');
                    case '/' -> valeur.append('/');
                    case 'b' -> valeur.append('\b');
                    case 'f' -> valeur.append('\f');
                    case 'n' -> valeur.append('\n');
                    case 'r' -> valeur.append('\r');
                    case 't' -> valeur.append('\t');
                    case 'u' -> valeur.append(unicode());
                    default -> throw invalide();
                }
            }
            throw invalide();
        }

        private char unicode() {
            if (position + 4 > source.length()) throw invalide();
            int valeur = 0;
            for (int i = 0; i < 4; i++) {
                int chiffre = Character.digit(source.charAt(position++), 16);
                if (chiffre < 0) throw invalide();
                valeur = (valeur << 4) | chiffre;
            }
            return (char) valeur;
        }

        private void verifierSurrogates(StringBuilder texte) {
            for (int i = 0; i < texte.length(); i++) {
                char c = texte.charAt(i);
                if (Character.isHighSurrogate(c)) {
                    if (i + 1 >= texte.length() || !Character.isLowSurrogate(texte.charAt(i + 1))) {
                        throw invalide();
                    }
                    i++;
                } else if (Character.isLowSurrogate(c)) {
                    throw invalide();
                }
            }
        }

        private void espaces() {
            while (position < source.length()) {
                char c = source.charAt(position);
                if (c != ' ' && c != '\t' && c != '\r' && c != '\n') break;
                position++;
            }
        }

        private boolean consommer(char attendu) {
            if (position < source.length() && source.charAt(position) == attendu) {
                position++;
                return true;
            }
            return false;
        }

        private void exiger(char attendu) {
            if (!consommer(attendu)) throw invalide();
        }

        private void fin() {
            if (position != source.length()) throw invalide();
        }

        private IllegalArgumentException invalide() {
            return new IllegalArgumentException("JSON invalide à la position " + position);
        }
    }
}
