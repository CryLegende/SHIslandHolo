package org.Cry_Legende.sHIslandHolo;

import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.List;

/**
 * Un conseil de tips.yml.
 *
 * @param done        comparaisons vraies quand le joueur a fait ce que demande le conseil ; vide si ça ne se mesure pas
 * @param doneOnClick vrai : le conseil est suivi dès que le joueur a lancé sa commande d'un clic droit
 * @param click       commande lancée par le joueur au clic droit (sans « / »), ou null
 * @param position    position par rapport au centre de l'île, ou null pour celle de config.yml
 */
record Tip(String id, Range levels, Range members, List<Condition> conditions, List<Condition> done,
           boolean doneOnClick, List<String> lines, String click, Vector position) {

    boolean matches(Player player, int islandLevel, int islandMembers, boolean placeholderApi) {
        if (!levels.contains(islandLevel) || !members.contains(islandMembers)) {
            return false;
        }
        return all(conditions, player, placeholderApi);
    }

    /** Le joueur a fait ce que demande le conseil (toutes les comparaisons de « done » sont vraies). */
    boolean isDone(Player player, boolean placeholderApi) {
        return !done.isEmpty() && all(done, player, placeholderApi);
    }

    private static boolean all(List<Condition> conditions, Player player, boolean placeholderApi) {
        for (Condition condition : conditions) {
            if (!condition.test(player, placeholderApi)) {
                return false;
            }
        }
        return true;
    }

    boolean hasPlaceholders() {
        return lines.stream().anyMatch(line -> line.indexOf('%') >= 0);
    }
}
