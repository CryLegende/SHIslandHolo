package org.Cry_Legende.sHIslandHolo;

import com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import org.Cry_Legende.socle.FichierConfig;
import org.Cry_Legende.socle.FichierYaml;
import org.Cry_Legende.socle.NomsJeu;
import org.Cry_Legende.socle.Socle;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

public class SHIslandHolo extends JavaPlugin implements TabCompleter {

    private static final String RELOAD = "shislandholo.admin.reload";

    // Remplacés d'un coup par le rechargement, lus aussi depuis les threads des mondes
    private volatile Settings settings;
    private volatile Messages messages;
    private ClickBoxes boxes;
    private HoloService holos;
    private BukkitTask refreshTask;
    private boolean placeholderApi;

    @Override
    public void onEnable() {
        Socle.demarrer(this);
        placeholderApi = Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI");

        boxes = new ClickBoxes(getLogger());
        holos = new HoloService(this, boxes);
        settings = settings(startFile("config.yml"), startFile("tips.yml"));
        messages = new Messages(startFile("messages.yml"));
        boxes.listen((owner, left) -> Bukkit.getScheduler().runTask(this, () -> holos.click(owner, left)));
        getServer().getPluginManager().registerEvents(new IslandListener(this, holos), this);
        for (String name : List.of("conseil", "shislandholo")) {
            PluginCommand command = getCommand(name);
            if (command != null) {
                command.setExecutor(this);
                command.setTabCompleter(this);
            }
        }
        startRefreshTask();
        getLogger().info(settings.tips().size() + " conseil(s) chargé(s)"
                + (placeholderApi ? "." : ", PlaceholderAPI absent : les conditions à placeholders sont fausses."));
    }

    @Override
    public void onDisable() {
        if (refreshTask != null) {
            refreshTask.cancel();
        }
        if (holos != null) {
            holos.removeAll();
        }
        if (boxes != null) {
            boxes.close();
        }
    }

    Settings settings() {
        return settings;
    }

    Messages messages() {
        return messages;
    }

    boolean hasPlaceholderApi() {
        return placeholderApi;
    }

    /** Erreur de lecture d'un fichier de configuration : nom du fichier et cause. */
    private static final class ConfigException extends Exception {
        private final String file;

        ConfigException(String file, String message) {
            super(message);
            this.file = file;
        }

        String getFile() {
            return file;
        }
    }

    /** Réglages, conseils et messages lus ensemble : rien n'est appliqué si l'un des trois fichiers est invalide. */
    private record Loaded(Settings settings, Messages messages) {
    }

    private Loaded readFiles() throws ConfigException {
        YamlConfiguration config = readYaml("config.yml");
        YamlConfiguration tips = readYaml("tips.yml");
        YamlConfiguration loadedMessages = readYaml("messages.yml");
        return new Loaded(settings(config, tips), new Messages(loadedMessages));
    }

    private Settings settings(YamlConfiguration config, YamlConfiguration tips) {
        return Settings.load(config, tips.getConfigurationSection("tips"), getLogger(),
                name -> NomsJeu.son(name, getLogger(), "config.yml, new-tip.sound"));
    }

    /**
     * Fichier du dossier du plugin (créé depuis le jar s'il manque). config.yml et messages.yml reçoivent les options nouvelles
     * du jar et prennent ses valeurs par défaut ; tips.yml, lui, n'a que les conseils qu'on y a écrits.
     */
    private YamlConfiguration readYaml(String name) throws ConfigException {
        try {
            YamlConfiguration yaml = FichierConfig.charger(this, name, "tips");
            if (name.equals("tips.yml")) {
                yaml.setDefaults(new YamlConfiguration());
            }
            return yaml;
        } catch (InvalidConfigurationException e) {
            // La cause dit la même chose sans le nom du fichier, donné à part
            throw new ConfigException(name, (e.getCause() == null ? e : e.getCause()).getMessage());
        } catch (IOException e) {
            throw new ConfigException(name, e.toString());
        }
    }

    /** Au démarrage, un fichier illisible est remplacé seul par celui du jar ; les conseils d'exemple, eux, ne se montrent pas. */
    private YamlConfiguration startFile(String name) {
        try {
            return readYaml(name);
        } catch (ConfigException e) {
            boolean tips = name.equals("tips.yml");
            getLogger().severe(name + " illisible, " + (tips ? "aucun conseil affiché" : "celui du jar sert à sa place")
                    + " jusqu'à la correction (puis /shislandholo reload) : " + e.getMessage());
            return tips ? new YamlConfiguration() : bundled(name);
        }
    }

    private static YamlConfiguration bundled(String name) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(FichierYaml.duJar(name));
        } catch (IOException | InvalidConfigurationException ignored) {
            // fichier du jar toujours valide
        }
        return yaml;
    }

    private void startRefreshTask() {
        if (refreshTask != null) {
            refreshTask.cancel();
        }
        refreshTask = Bukkit.getScheduler().runTaskTimer(this, holos::refreshAll, 40L, settings.refreshTicks());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("shislandholo")) {
            return adminCommand(sender, args);
        }
        if (!(sender instanceof Player player)) {
            messages.send(sender, "players-only");
            return true;
        }
        if (!player.hasPermission("shislandholo.conseil")) {
            messages.send(player, "no-permission");
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("cacher")) {
            if (!holos.hide(player)) {
                messages.send(player, holos.onOwnIsland(player) ? "all-done" : "nothing-shown");
            }
            return true;
        }
        SuperiorPlayer superiorPlayer = SuperiorSkyblockAPI.getPlayer(player);
        if (superiorPlayer == null || superiorPlayer.getIsland() == null) {
            messages.send(player, "no-island");
            return true;
        }
        messages.send(player, holos.restore(player));
        return true;
    }

    private boolean adminCommand(CommandSender sender, String[] args) {
        if (!sender.hasPermission(RELOAD)) {
            messages.send(sender, "no-permission");
            return true;
        }
        if (args.length == 0 || !args[0].equalsIgnoreCase("reload")) {
            messages.send(sender, "admin-usage");
            return true;
        }
        Loaded loaded;
        try {
            loaded = readFiles();
        } catch (ConfigException e) {
            getLogger().severe("Rechargement annulé, " + e.getFile() + " illisible : " + e.getMessage());
            messages.send(sender, "reload-failed", "file", e.getFile(), "error", String.valueOf(e.getMessage()));
            return true;
        }
        holos.removeAll();
        settings = loaded.settings();
        messages = loaded.messages();
        startRefreshTask();
        holos.refreshAll();
        messages.send(sender, "reloaded", "tips", String.valueOf(settings.tips().size()));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String option;
        if (command.getName().equalsIgnoreCase("shislandholo")) {
            if (!sender.hasPermission(RELOAD)) {
                return List.of();
            }
            option = "reload";
        } else {
            option = "cacher";
        }
        return option.startsWith(args[0].toLowerCase(Locale.ROOT)) ? List.of(option) : List.of();
    }
}
