package org.Cry_Legende.sHIslandHolo;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lecture des conseils et comparaisons, sans serveur (aucun placeholder dans les textes comparés). */
class ConseilsTest {

    private static boolean vrai(String comparaison) {
        return Condition.parse(comparaison).test(null, false);
    }

    private static List<Tip> livres() {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml"));
        YamlConfiguration tips = YamlConfiguration.loadConfiguration(new File("src/main/resources/tips.yml"));
        return Settings.load(config, tips.getConfigurationSection("tips"), Logger.getLogger("test")).tips();
    }

    @Test
    void lesNombresEcritsAvecDesEspacesSeComparentCommeDesNombres() {
        assertTrue(vrai("1 250 > 0"));
        assertTrue(vrai("1 000 000 >= 999999"));
        assertTrue(vrai("975000.000 > 0"));
        assertFalse(vrai("0.000 > 0"));
        assertTrue(vrai("12,5 < 13"));
        assertTrue(vrai("Membre == membre"));
        assertFalse(vrai("Membre > 0"), "un texte n'est jamais plus grand qu'un nombre");
    }

    @Test
    void conseilsLivres() {
        List<Tip> tips = livres();
        assertEquals(5, tips.size());
        Tip banque = tips.stream().filter(t -> t.id().equals("banque")).findFirst().orElseThrow();
        assertEquals(1, banque.done().size());
        assertFalse(banque.doneOnClick());
        assertEquals("is bank", banque.click());
        assertTrue(tips.stream().filter(t -> t.id().equals("bienvenue")).findFirst().orElseThrow().doneOnClick());
        assertNull(tips.stream().filter(t -> t.id().equals("inviter")).findFirst().orElseThrow().click());
    }

    /** Sans « done », un conseil n'est jamais considéré comme suivi ; sans PlaceholderAPI non plus. */
    @Test
    void unConseilNEstSuiviQueSiCaSeMesure() {
        for (Tip tip : livres()) {
            assertFalse(tip.isDone(null, false), tip.id());
        }
        Tip fait = new Tip("x", Range.ANY, Range.ANY, List.of(), List.of(Condition.parse("3 >= 1")), false,
                List.of("ligne"), null, null);
        assertTrue(fait.isDone(null, false));
    }

    /** Du plus haut niveau au plus bas : le conseil qui se débloque passe devant les anciens. */
    @Test
    void unConseilPlusRecentPasseDevant() {
        List<Tip> tips = livres();
        Tip premier = tips.stream().filter(t -> t.matches(null, 500, 1, false)).findFirst().orElseThrow();
        assertEquals("classement", premier.id());
        assertEquals("banque", tips.stream().filter(t -> t.matches(null, 50, 1, false)).findFirst().orElseThrow().id());
        assertEquals("bienvenue", tips.stream().filter(t -> t.matches(null, 5, 1, false)).findFirst().orElseThrow().id());
    }
}
