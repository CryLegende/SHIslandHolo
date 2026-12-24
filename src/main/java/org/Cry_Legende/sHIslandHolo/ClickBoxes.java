package org.Cry_Legende.sHIslandHolo;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientAttack;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import org.Cry_Legende.socle.Numeros;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.logging.Logger;

/**
 * Zones cliquables des hologrammes : une entité « interaction » qui n'existe que chez le joueur concerné,
 * envoyée quand FancyHolograms lui montre son hologramme et retirée quand il le cache.
 * Les clics arrivent sur le thread réseau : seules des maps concurrentes y sont lues.
 * <p>
 * Seule classe qui parle au protocole (PacketEvents). À la première erreur de notre côté (PacketEvents ou le jeu mis à jour
 * sans elle), les zones cliquables sont coupées avec un avertissement dans la console : les conseils restent
 * affichés et /conseil cacher marche toujours. Un paquet abîmé venu d'un client, lui, est seulement ignoré.
 */
final class ClickBoxes {

    // Métadonnées d'une entité interaction (depuis 1.19.4) : largeur, hauteur, réponse au clic
    private static final int WIDTH = Numeros.ZONE_LARGEUR;
    private static final int HEIGHT = Numeros.ZONE_HAUTEUR;
    private static final int RESPONSIVE = Numeros.ZONE_REPOND;

    /** Zone d'un hologramme, visible de son seul propriétaire. */
    record Box(int entityId, UUID entityUuid, UUID owner, Location location, float width, float height) {
    }

    private static volatile boolean broken;
    private static Logger logger;

    private final Map<String, Box> byHologram = new ConcurrentHashMap<>();
    private final Map<Integer, Box> byEntity = new ConcurrentHashMap<>();
    private PacketListenerCommon listener;

    ClickBoxes(Logger log) {
        logger = log;
    }

    /** Faux une fois les zones cliquables coupées par une erreur de PacketEvents. */
    static boolean available() {
        return !broken;
    }

    private static void fail(Throwable e) {
        if (broken) {
            return;
        }
        broken = true;
        if (logger != null) {
            logger.warning("Zones cliquables des hologrammes coupées, PacketEvents ne répond plus comme prévu ("
                    + e + ") : les conseils restent affichés, /conseil cacher marche toujours.");
        }
    }

    /** Identifiant d'entité libre, ou -1 si les zones cliquables sont coupées. */
    static int newEntityId() {
        if (broken) {
            return -1;
        }
        try {
            return SpigotReflectionUtil.generateEntityId();
        } catch (Throwable e) {
            fail(e);
            return -1;
        }
    }

    /** Écoute les clics sur les zones ; « onClick » reçoit le propriétaire et vrai pour un clic gauche. */
    void listen(BiConsumer<UUID, Boolean> onClick) {
        try {
            register(onClick);
        } catch (Throwable e) {
            fail(e);
        }
    }

    private void register(BiConsumer<UUID, Boolean> onClick) {
        listener = PacketEvents.getAPI().getEventManager().registerListener(new PacketListenerAbstract(PacketListenerPriority.NORMAL) {
            @Override
            public void onPacketReceive(PacketReceiveEvent event) {
                if (broken) {
                    return;
                }
                try {
                    receive(event, onClick);
                } catch (LinkageError e) {
                    fail(e);
                } catch (RuntimeException ignored) {
                    // Paquet tronqué ou faux d'un client modifié : un seul joueur ne coupe pas les zones de tous les autres
                }
            }
        });
    }

    private void receive(PacketReceiveEvent event, BiConsumer<UUID, Boolean> onClick) {
        int entityId;
        boolean left;
        if (event.getPacketType() == PacketType.Play.Client.ATTACK) {
            // Depuis 26.1, le clic gauche sur une entité a son propre paquet
            entityId = new WrapperPlayClientAttack(event).getEntityId();
            left = true;
        } else if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity packet = new WrapperPlayClientInteractEntity(event);
            entityId = packet.getEntityId();
            left = packet.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK;
            if (!left && packet.getHand() != InteractionHand.MAIN_HAND) {
                // Seule la main principale compte ; le paquet de l'autre main est tout de même bloqué
                if (byEntity.containsKey(entityId)) {
                    event.setCancelled(true);
                }
                return;
            }
        } else {
            return;
        }
        Box box = byEntity.get(entityId);
        if (box == null) {
            return;
        }
        // Entité inconnue du serveur : le paquet s'arrête ici
        event.setCancelled(true);
        if (box.owner().equals(event.getUser().getUUID())) {
            // Avant 26.1, un clic droit envoie INTERACT_AT puis INTERACT : le délai entre deux clics garde le premier
            onClick.accept(box.owner(), left);
        }
    }

    void close() {
        if (listener != null) {
            try {
                PacketEvents.getAPI().getEventManager().unregisterListener(listener);
            } catch (Throwable ignored) {
                // PacketEvents déjà arrêté ou incompatible : rien à retirer
            }
            listener = null;
        }
    }

    void register(String hologram, Box box) {
        Box previous = byHologram.put(hologram, box);
        if (previous != null) {
            byEntity.remove(previous.entityId());
        }
        byEntity.put(box.entityId(), box);
    }

    Box unregister(String hologram) {
        Box box = byHologram.remove(hologram);
        if (box != null) {
            byEntity.remove(box.entityId());
        }
        return box;
    }

    Box get(String hologram) {
        return byHologram.get(hologram);
    }

    static void spawn(Player viewer, Box box) {
        if (broken) {
            return;
        }
        try {
            Location at = box.location();
            send(viewer, new WrapperPlayServerSpawnEntity(box.entityId(), Optional.of(box.entityUuid()), EntityTypes.INTERACTION,
                    new Vector3d(at.getX(), at.getY(), at.getZ()), 0.0f, 0.0f, 0.0f, 0, Optional.empty()));
            send(viewer, new WrapperPlayServerEntityMetadata(box.entityId(), List.of(
                    new EntityData<>(WIDTH, EntityDataTypes.FLOAT, box.width()),
                    new EntityData<>(HEIGHT, EntityDataTypes.FLOAT, box.height()),
                    new EntityData<>(RESPONSIVE, EntityDataTypes.BOOLEAN, true))));
        } catch (Throwable e) {
            fail(e);
        }
    }

    static void destroy(Player viewer, Box box) {
        try {
            send(viewer, new WrapperPlayServerDestroyEntities(box.entityId()));
        } catch (Throwable e) {
            fail(e);
        }
    }

    private static void send(Player viewer, PacketWrapper<?> packet) {
        try {
            PacketEvents.getAPI().getPlayerManager().sendPacketSilently(viewer, packet);
        } catch (RuntimeException ignored) {
            // joueur en cours de déconnexion
        }
    }
}
