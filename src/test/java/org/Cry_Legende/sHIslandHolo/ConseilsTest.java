package org.Cry_Legende.sHIslandHolo;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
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

    private final List<String> avis = new ArrayList<>();

    private List<Tip> lire(YamlConfiguration tips) {
        Logger log = Logger.getAnonymousLogger();
        log.setUseParentHandlers(false);
        log.addHandler(new Handler() {
            @Override
            public void publish(LogRecord ligne) {
                avis.add(ligne.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml"));
        return Settings.load(config, tips.getConfigurationSection("tips"), log, son -> null).tips();
    }

    private List<Tip> livres() {
        List<Tip> tips = lire(YamlConfiguration.loadConfiguration(new File("src/main/resources/tips.yml")));
        assertEquals(List.of(), avis, "les fichiers du jar se lisent sans un avertissement");
        return tips;
    }

    /** Fichier d'un vrai serveur, sur demande : -Dshislandholo.fichier=chemin/tips.yml */
    @Test
    @EnabledIfSystemProperty(named = "shislandholo.fichier", matches = ".+")
    void leFichierDuServeurNaPasDeFaute() {
        assertFalse(lire(YamlConfiguration.loadConfiguration(new File(System.getProperty("shislandholo.fichier")))).isEmpty());
        assertEquals("", String.join("\n", avis));
    }

    @Test
    void uneFauteEstDite() throws InvalidConfigurationException {
        YamlConfiguration tips = new YamlConfiguration();
        tips.loadFromString("""
                tips:
                  a:
                    level: 100+
                    lines:
                    - x
                  b:
                    levels: cent
                    lines:
                    - x
                  c: texte
                """);
        List<Tip> lus = lire(tips);
        assertEquals(1, lus.size());
        assertTrue(lus.getFirst().matches(null, 1, 1, false), "« level » n'est pas lu : le conseil se montre à tous");
        assertEquals(List.of(
                "tips.yml, conseil « a » : option « level » inconnue (levels, members, conditions, done, done-on-click, lines, click, position)",
                "tips.yml, conseil « b » ignoré : « cent » illisible, écrire « 0-71 », « 150+ » ou « 300 »",
                "tips.yml, conseil « c » ignoré : pas une section"), avis);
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
