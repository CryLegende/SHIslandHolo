<div align="center">

<img src="assets/logo.png" alt="SkyHand" width="140">

# SHIslandHolo

*Conseils en hologramme sur l'île du joueur, choisis selon sa progression et cachés d'un clic.*

<img src="https://img.shields.io/badge/Paper-26.4-f2a900?style=for-the-badge" alt="Paper 26.4"> <img src="https://img.shields.io/badge/Java-25-e76f00?style=for-the-badge" alt="Java 25"> <img src="https://img.shields.io/badge/SkyHand-Opale-3aa655?style=for-the-badge" alt="SkyHand Opale">

</div>

---

## Présentation

Quand un joueur se trouve sur sa propre île, un hologramme FancyHolograms visible de lui seul y affiche le premier conseil de `tips.yml` qui lui correspond : niveau de l'île, nombre de membres, ou n'importe quelle comparaison de placeholders (quête en cours, votes...).

- **Clic gauche** : cache ce conseil, le suivant prend sa place.
- **Clic droit** : lance la commande du conseil (ouvrir les quêtes, les métiers, les améliorations...), ou le cache s'il n'en a pas.
- **Conseil suivi** : dès que le joueur a fait ce que le conseil demande, il disparaît tout seul et le suivant prend sa place. C'est une comparaison de placeholders par conseil (`done`), ou le clic droit lui-même quand le conseil demande seulement d'ouvrir quelque chose (`done-on-click`). Un conseil suivi ne revient pas, même si la comparaison redevient fausse ; un conseil sans l'une de ces clés reste jusqu'à ce qu'un autre passe devant lui.
- Chaque membre de l'île a ses propres conseils : un placeholder de l'île (banque, shops) vaut pour tous, un placeholder du joueur (votes, métiers) seulement pour lui.
- Les conseils cachés, suivis et déjà vus sont retenus par joueur (données du joueur, rien en base).
- Un conseil jamais vu est annoncé dans le chat, sauf le tout premier.
- Les hologrammes ne sont pas sauvegardés par FancyHolograms : ils sont recréés à chaque passage sur l'île et retirés quand le joueur la quitte.
- L'hologramme se place au centre de l'île, avec un décalage (`hologram.position`). `hologram.anchor: home` le place devant le point d'apparition de l'île (`/is sethome`), dans la direction de son regard, à 3,5 blocs : un joueur en survie qui arrive sur l'île le clique sans bouger. Un conseil peut garder sa propre position (`position` dans `tips.yml`).
- Hologramme enfoui (île construite à sa place) : à sa création, il prend la place libre la plus proche, d'abord celles encore à portée de clic, puis plus haut, puis autour du joueur. La recherche ne se fait qu'à la création, jamais en continu, et ne charge aucun chunk.

La zone cliquable est une entité « interaction » envoyée en paquets au seul joueur concerné : elle n'existe pas côté serveur.

Utilisé sur : **Opale**.

## Dépendances

- Obligatoires : `SuperiorSkyblock2`, `FancyHolograms`, `packetevents`
- Optionnelle : `PlaceholderAPI` (conditions et placeholders dans les lignes)

## Commandes

| Commande | Alias | Description | Permission |
|---|---|---|---|
| `/conseil` | `/conseils` | Réaffiche tous les conseils cachés, et ceux qui étaient suivis mais ne le sont plus. | `shislandholo.conseil` |
| `/conseil cacher` | `/conseils cacher` | Cache le conseil affiché (joueurs Bedrock, sans clic). | `shislandholo.conseil` |
| `/shislandholo reload` | — | Recharge les trois fichiers ; un fichier invalide annule le rechargement et garde la configuration en place. Une option inconnue ou mal écrite est dite en console. | `shislandholo.admin.reload` |

## Permissions

| Permission | Description | Par défaut |
|---|---|---|
| `shislandholo.conseil` | Utiliser `/conseil` | `true` |
| `shislandholo.admin` | Toutes les commandes d'administration (parent de la suivante) | `op` |
| `shislandholo.admin.reload` | Recharger la configuration, les conseils et les messages | `op` |

## Configuration

Fichiers par défaut, avec des valeurs d'exemple. Cliquez sur un fichier pour l'ouvrir :

<pre>
plugins/SHIslandHolo/
├── <a href="src/main/resources/config.yml">config.yml</a>     réglages : position, place libre, apparence, zone cliquable, annonce
├── <a href="src/main/resources/tips.yml">tips.yml</a>       les conseils, leurs conditions, ce qui les termine et leurs commandes
└── <a href="src/main/resources/messages.yml">messages.yml</a>   messages du chat
</pre>

## Compilation

Java 25 et Maven :

```bash
mvn clean package
```

Le pom parent et les classes communes viennent de [SHSocle](https://github.com/CryLegende/SHSocle) : `mvn install` dans son dossier avant la première compilation.

Le jar est généré dans `target/`.

---

<div align="center">

<sub>Développé par <b>Cry_Legende</b> pour le serveur <b>SkyHand</b> · Tous droits réservés</sub>

</div>
