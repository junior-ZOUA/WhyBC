package com.example.wybc.reseau;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Codage/décodage JSON des messages de discussion (objets plats). */
class JsonChatTest {

    @Test
    void encodeEtDecodeUneEnveloppeComplete() {
        MessageReseau m = MessageReseau.message("La promo L2 Computer Science", "Nora Benali",
                "IIT-0454", "etudiant", "Quelqu'un a le sujet d'analyse ?", "10:31", "abc-123");
        String json = JsonChat.encoder(m);

        assertTrue(json.contains("\"conversation\":\"La promo L2 Computer Science\""));
        assertTrue(json.contains("\"matricule\":\"IIT-0454\""));

        Map<String, String> champs = JsonChat.decoder(json);
        assertNotNull(champs);
        MessageReseau lu = MessageReseau.depuis(champs);
        assertEquals(m, lu);
    }

    @Test
    void echappeLesCaracteresSpeciaux() {
        MessageReseau m = MessageReseau.message("Salon", "Auteur \"surnom\"", "",
                "", "Ligne 1\nSuite \"cité\" \\ fin\ttab", "", "");
        String json = JsonChat.encoder(m);
        assertTrue(json.contains("\\n"));
        assertTrue(json.contains("\\\""));

        MessageReseau lu = MessageReseau.depuis(JsonChat.decoder(json));
        assertEquals(m, lu);
    }

    @Test
    void conserveLesAccents() {
        String contenu = "Épreuve de Français — à ç ô î û ë ’ « guillemets »";
        MessageReseau m = MessageReseau.message("S", "A", "", "", contenu, "", "");
        MessageReseau lu = MessageReseau.depuis(JsonChat.decoder(JsonChat.encoder(m)));
        assertEquals(contenu, lu.contenu());
    }

    @Test
    void echappeTousLesCaracteresDeControleJson() {
        String contenu = "tab\tretour\rbackspace\bformfeed\f";
        MessageReseau original = MessageReseau.message("Salon", "Auteur", "", "", contenu, "", "id");
        MessageReseau decode = MessageReseau.depuis(JsonChat.decoder(JsonChat.encoder(original)));
        assertEquals(original, decode);
    }

    @Test
    void refuseLesSurrogatesUnicodeIsoleesALEncoder() {
        assertThrows(IllegalArgumentException.class,
                () -> JsonChat.encoder(Map.of("contenu", "texte\uD800")));
        assertThrows(IllegalArgumentException.class,
                () -> JsonChat.encoder(Map.of("contenu", "texte\uDC00")));
    }

    @Test
    void refusLesTextesMalFormes() {
        assertNull(JsonChat.decoder(null));
        assertNull(JsonChat.decoder(""));
        assertNull(JsonChat.decoder("pas un objet"));
        assertNull(JsonChat.decoder("{sans guillemets: 1}"));
        assertNull(JsonChat.decoder("{\"incomplete\": }"));
        assertNull(JsonChat.decoder("{"));
        assertNull(JsonChat.decoder("{\"cle\": \"chaine non fermee}"));
        assertNull(JsonChat.decoder("{\"cle\":\"ok\"}reste"));
        assertNull(JsonChat.decoder("{\"cle\":\"ok\",}"));
        assertNull(JsonChat.decoder("{\"cle\":\"a\",\"cle\":\"b\"}"));
    }


    @Test
    void nAccepteQueLesEspacesBlancsAutorisesParJson() {
        assertNotNull(JsonChat.decoder("{ \"a\" : \"b\"\t}\r\n"));
        assertNull(JsonChat.decoder("{" + (char) 0x0B + "\"a\":\"b\"}"));
        assertNull(JsonChat.decoder("{" + (char) 0x0C + "\"a\":\"b\"}"));
    }

    @Test
    void limiteLaTailleDesMessagesEtValideLeProtocole() {
        assertNull(JsonChat.decoder("x".repeat(JsonChat.TAILLE_MAX_JSON + 1)));
        MessageReseau valide = MessageReseau.message("Salon", "A", "IIT-0001", "etudiant", "Bonjour", "10:00", "client-1");
        assertTrue(valide.estValide());
        assertFalse(new MessageReseau("autre", "Salon", "A", "", "", "Bonjour", "", "client").estValide());
        assertFalse(new MessageReseau("message", "", "A", "", "", "Bonjour", "", "client").estValide());
        assertFalse(new MessageReseau("message", "Salon", "A", "", "", "x".repeat(4_001), "", "client").estValide());
    }

    @Test
    void champsManquantsVersValeursVides() {
        Map<String, String> champs = JsonChat.decoder("{\"type\":\"message\",\"contenu\":\"salut\"}");
        MessageReseau lu = MessageReseau.depuis(champs);
        assertEquals("message", lu.type());
        assertEquals("salut", lu.contenu());
        assertEquals("", lu.auteur());
        assertEquals("", lu.conversation());
    }
}
