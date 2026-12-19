package fr.cykalos.cykclasses;

import fr.cykalos.cykclasses.command.CharacterCommand;
import fr.cykalos.cykclasses.command.ClasseCommand;
import fr.cykalos.cykclasses.content.ContentRegistry;
import fr.cykalos.cykclasses.listener.ChatListener;
import fr.cykalos.cykclasses.listener.GearListener;
import fr.cykalos.cykclasses.service.GearService;
import fr.cykalos.cykclasses.service.JobDescriptions;
import fr.cykalos.cykclasses.service.JobService;
import fr.cykalos.cykclasses.listener.JobListener;
import fr.cykalos.cykclasses.service.CharacterService;
import fr.cykalos.cykclasses.service.ItemFactory;
import fr.cykalos.cykclasses.service.ItemRestrictionService;
import fr.cykalos.cykclasses.command.CompetenceCommand;
import fr.cykalos.cykclasses.command.GroupeCommand;
import fr.cykalos.cykclasses.config.ClassRegistry;
import fr.cykalos.cykclasses.config.Messages;
import fr.cykalos.cykclasses.data.PlayerProfile;
import fr.cykalos.cykclasses.data.ProfileManager;
import fr.cykalos.cykclasses.hook.MythicHook;
import fr.cykalos.cykclasses.hook.PlaceholderHook;
import fr.cykalos.cykclasses.listener.CastingListener;
import fr.cykalos.cykclasses.listener.CombatListener;
import fr.cykalos.cykclasses.listener.ConnectionListener;
import fr.cykalos.cykclasses.listener.CreationProtectionListener;
import fr.cykalos.cykclasses.listener.GuiListener;
import fr.cykalos.cykclasses.listener.HudListener;
import fr.cykalos.cykclasses.listener.ProgressListener;
import fr.cykalos.cykclasses.service.ClassService;
import fr.cykalos.cykclasses.service.CombatService;
import fr.cykalos.cykclasses.party.PartyManager;
import fr.cykalos.cykclasses.service.FlawService;
import fr.cykalos.cykclasses.service.HudService;
import fr.cykalos.cykclasses.service.LevelService;
import fr.cykalos.cykclasses.service.ManaService;
import fr.cykalos.cykclasses.service.StatsService;
import fr.cykalos.cykclasses.skill.SkillBar;
import fr.cykalos.cykclasses.skill.SkillService;
import fr.cykalos.cykclasses.skill.LoadoutService;
import fr.cykalos.cykclasses.skill.runtime.SkillRuntime;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.logging.Level;

/**
 * Classes and Magie — classes, subclasses, skills, stats, weaknesses and mana.
 */
public final class CykClasses extends JavaPlugin {

    private static CykClasses instance;

    private Messages messages;
    private SkillService skills;
    private LoadoutService loadout;
    private SkillRuntime runtime;
    private ClassRegistry classes;
    private ProfileManager profiles;
    private StatsService stats;
    private LevelService levels;
    private ManaService mana;
    private CombatService combat;
    private FlawService flaws;
    private final fr.cykalos.cykclasses.config.Modules modules = new fr.cykalos.cykclasses.config.Modules();
    private ClassService classService;
    private SkillBar skillBar;
    private PartyManager parties;
    private HudService hud;
    private fr.cykalos.cykclasses.quest.QuestService quests;
    private fr.cykalos.cykclasses.title.TitleService titles;
    private MythicHook mythic;
    private fr.cykalos.cykclasses.hook.JobsRebornHook jobsReborn;
    private ContentRegistry content;
    private CharacterService character;
    private ItemFactory itemFactory;
    private ItemRestrictionService items;
    private ChatListener chat;
    private GearService gear;
    private GearListener gearListener;
    private JobService jobs;
    private JobDescriptions jobDescriptions;

    public static CykClasses instance() {
        return instance;
    }

    @Override
    public void onLoad() {
        migrateDataFolder();
        fr.cykalos.cykclasses.config.ConfigFiles.init(this);
        fr.cykalos.cykclasses.config.ConfigFiles.migrate(this);
    }

    /**
     * config.yml of the current language: created if missing, and used as the default value
     * of every key the server's file does not contain.
     */
    private void loadMainConfig() {
        fr.cykalos.cykclasses.config.ConfigFiles.init(this);
        fr.cykalos.cykclasses.config.ConfigFiles.saveDefault(this,
                fr.cykalos.cykclasses.config.ConfigFiles.resource("config.yml"), new java.io.File(getDataFolder(), "config.yml"));
        reloadConfig();
        try (java.io.InputStream in = getResource(fr.cykalos.cykclasses.config.ConfigFiles.resource("config.yml"))) {
            if (in != null) {
                var defaults = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                        new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
                // Optional rule: seed new files, but never recreate a deliberately deleted multiplier.
                defaults.set("mob-xp-tag-multipliers", null);
                getConfig().setDefaults(defaults);
            }
        } catch (java.io.IOException ignored) {
            // no defaults: the values written in the file are used as they are
        }
    }

    /**
     * The plugin used to be called "CykClasses": its plugins/CykClasses folder is renamed
     * to plugins/Classes_and_Magie on first start (configuration and data are kept).
     */
    private void migrateDataFolder() {
        java.io.File target = getDataFolder();
        java.io.File old = new java.io.File(target.getParentFile(), "CykClasses");
        if (!old.isDirectory()) {
            return;
        }
        String[] existing = target.list();
        if (target.exists() && existing != null && existing.length > 0) {
            getLogger().warning("Both plugins/CykClasses and plugins/" + target.getName()
                    + " exist: " + target.getName() + " is used. "
                    + "The old CykClasses folder can be merged or deleted.");
            return;
        }
        if (target.exists() && !target.delete()) {
            return;
        }
        if (old.renameTo(target)) {
            getLogger().info("Old plugins/CykClasses folder renamed to plugins/" + target.getName() + ".");
        } else {
            getLogger().warning("Could not rename plugins/CykClasses: rename it by hand to plugins/" + target.getName() + ".");
        }
    }

    @Override
    public void onEnable() {
        instance = this;
        loadMainConfig();
        migrateConfig();
        modules.load(getConfig());
        getConfig().options().copyDefaults(true);
        saveConfig();

        messages = new Messages(this);
        messages.load();
        skills = new SkillService(this);
        content = new ContentRegistry(this);
        content.load();
        classes = new ClassRegistry(this);
        classes.load();
        profiles = new ProfileManager(this);
        try {
            profiles.init();
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Could not initialise the storage, disabling the plugin.", e);
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        stats = new StatsService(this);
        levels = new LevelService(this);
        mana = new ManaService(this);
        combat = new CombatService(this);
        flaws = new FlawService(this);
        classService = new ClassService(this);
        skillBar = new SkillBar(this);
        loadout = new LoadoutService(this);
        runtime = new SkillRuntime(this);
        parties = new PartyManager(this);
        hud = new HudService(this);
        hud.load();
        character = new CharacterService(this);
        character.loadUniques();
        itemFactory = new ItemFactory(this);
        items = new ItemRestrictionService(this);
        chat = new ChatListener(this);
        // Classes and Magie+: hook Jobs Reborn before the forge loads (forge.yml crafter-source: jobs-plugin checks it)
        if (getServer().getPluginManager().isPluginEnabled("Jobs")) {
            try {
                jobsReborn = new fr.cykalos.cykclasses.hook.JobsRebornHook();
                getLogger().info("Jobs Reborn detected: the forge can use its jobs (forge.yml: crafter-source).");
            } catch (Throwable t) {
                jobsReborn = null;
                getLogger().log(Level.WARNING, "Jobs Reborn integration failed (incompatible version?)", t);
            }
        }
        gear = new GearService(this);
        gear.load();
        gearListener = new GearListener(this);
        jobs = new JobService(this);
        jobDescriptions = new JobDescriptions(this);
        quests = new fr.cykalos.cykclasses.quest.QuestService(this);
        quests.load();
        titles = new fr.cykalos.cykclasses.title.TitleService(this);
        titles.load();

        var pm = Bukkit.getPluginManager();
        pm.registerEvents(new ConnectionListener(this), this);
        pm.registerEvents(new CombatListener(this), this);
        pm.registerEvents(new fr.cykalos.cykclasses.skill.impl.RefluxListener(this), this);
        pm.registerEvents(new ProgressListener(this), this);
        pm.registerEvents(new CastingListener(this), this);
        pm.registerEvents(new GuiListener(this), this);
        pm.registerEvents(new CreationProtectionListener(this), this);
        pm.registerEvents(new fr.cykalos.cykclasses.listener.QuestListener(this), this);
        pm.registerEvents(titles, this);
        pm.registerEvents(new HudListener(this), this);
        pm.registerEvents(new JobListener(this), this);
        pm.registerEvents(items, this);
        pm.registerEvents(chat, this);
        pm.registerEvents(gearListener, this);

        registerCommand("classe", new ClasseCommand(this));
        registerCommand("competence", new CompetenceCommand(this));
        GroupeCommand groupe = new GroupeCommand(this);
        registerCommand("groupe", groupe);
        registerCommand("gc", groupe);
        registerCommand("global", groupe);
        CharacterCommand charCmd = new CharacterCommand(this);
        for (String c : new String[]{"race", "traits", "faiblesses", "metier", "arbre", "attributs"}) {
            registerCommand(c, charCmd);
        }
        registerCommand("quetes", new fr.cykalos.cykclasses.command.QuetesCommand(this));
        registerCommand("titres", new fr.cykalos.cykclasses.command.TitresCommand(this));

        mana.start();
        quests.start();
        titles.start();
        flaws.start();
        hud.start();

        if (pm.isPluginEnabled("MythicMobs")) {
            try {
                mythic = new MythicHook();
                getLogger().info("MythicMobs detected: custom mobs, XP per mob and MYTHIC skills enabled.");
            } catch (Throwable t) {
                mythic = null;
                getLogger().log(Level.WARNING, "MythicMobs integration failed (incompatible version?)", t);
            }
        }


        // Item plugins (CraftEngine, ExecutableItems...) may load after us.
        Bukkit.getScheduler().runTask(this, () -> itemFactory.init());

        if (pm.isPluginEnabled("PlaceholderAPI")) {
            new PlaceholderHook(this).register();
            getLogger().info("PlaceholderAPI detected: %cykclasses_*% placeholders enabled.");
        }

        // Hot reload: load the players who are already online.
        for (Player player : Bukkit.getOnlinePlayers()) {
            PlayerProfile p = profiles.loadBlocking(player.getUniqueId());
            if (p != null) {
                p.setName(player.getName());
                profiles.put(p);
                skillBar.recover(player);
                loadout.reconcile(player);
                stats.apply(player);
            }
        }

        getLogger().info(classes.baseClasses().size() + " classes, " + (classes.all().size() - classes.baseClasses().size())
                + " subclasses and " + classes.skillCount() + " skills loaded (language: "
                + fr.cykalos.cykclasses.config.ConfigFiles.language() + ").");
    }

    private void registerCommand(String name, TabExecutor executor) {
        PluginCommand cmd = getCommand(name);
        if (cmd == null) {
            return;
        }
        cmd.setDescription(messages.raw("commands." + name));
        // Command of a module disabled in config.yml → modules: message instead of running it.
        cmd.setExecutor((sender, command, label, args) -> {
            if (!modules.commandEnabled(name)) {
                messages.send(sender, "module-disabled");
                return true;
            }
            return executor.onCommand(sender, command, label, args);
        });
        cmd.setTabCompleter((sender, command, alias, args) ->
                modules.commandEnabled(name) ? executor.onTabComplete(sender, command, alias, args) : java.util.List.of());
    }

    @Override
    public void onDisable() {
        if (runtime != null) runtime.close();
        if (skillBar != null) {
            skillBar.exitAll();
        }
        if (hud != null) {
            hud.shutdown();
        }
        if (parties != null) {
            parties.disbandAll();
        }
        if (mana != null) {
            mana.stop();
        }
        if (flaws != null) {
            flaws.stop();
        }
        if (quests != null) {
            quests.stop();
        }
        if (titles != null) {
            titles.stop();
        }
        if (stats != null) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                stats.clear(player);
            }
        }
        if (profiles != null) {
            profiles.shutdown();
        }
        instance = null;
    }

    public void reload() {
        loadMainConfig();
        migrateConfig();
        runtime.clearAll();
        modules.load(getConfig());
        skillBar.exitAll();
        messages.load();
        for (String name : getDescription().getCommands().keySet()) {
            PluginCommand command = getCommand(name);
            if (command != null) command.setDescription(messages.raw("commands." + name));
        }
        hud.load();
        content.load();
        gear.load();
        classes.load();
        quests.load();
        titles.load();
        stats.invalidateAll();
        hud.start();
        mana.start();
        quests.start();
        titles.start();
        flaws.start();
        for (Player player : Bukkit.getOnlinePlayers()) {
            loadout.reconcile(player);
            stats.apply(player);
        }
    }

    public LoadoutService loadout() { return loadout; }
    public SkillRuntime runtime() { return runtime; }
    public Messages messages() { return messages; }
    public SkillService skills() { return skills; }
    public ClassRegistry classes() { return classes; }
    public ProfileManager profiles() { return profiles; }
    public StatsService stats() { return stats; }
    public LevelService levels() { return levels; }
    public ManaService mana() { return mana; }
    public CombatService combat() { return combat; }
    public FlawService flaws() { return flaws; }
    public fr.cykalos.cykclasses.config.Modules modules() { return modules; }
    public ClassService classService() { return classService; }
    public SkillBar skillBar() { return skillBar; }
    public PartyManager parties() { return parties; }
    public HudService hud() { return hud; }
    public fr.cykalos.cykclasses.quest.QuestService quests() { return quests; }
    public fr.cykalos.cykclasses.title.TitleService titles() { return titles; }
    /** @return the MythicMobs bridge, or null if MythicMobs is not installed. */
    public MythicHook mythic() { return mythic; }
    /** Jobs Reborn bridge, null when the Jobs plugin is absent. */
    public fr.cykalos.cykclasses.hook.JobsRebornHook jobsReborn() { return jobsReborn; }
    public ContentRegistry content() { return content; }
    public CharacterService character() { return character; }
    public ItemFactory itemFactory() { return itemFactory; }
    public ItemRestrictionService items() { return items; }
    public ChatListener chat() { return chat; }
    public GearService gear() { return gear; }
    public GearListener gearListener() { return gearListener; }
    public JobService jobs() { return jobs; }
    public JobDescriptions jobDescriptions() { return jobDescriptions; }

    /** Updates the old default values copied into config.yml by previous versions. */
    private void migrateConfig() {
        var c = getConfig();
        String oldTag = "<dark_gray>[</dark_gray><class> <gray><level></gray><dark_gray>]</dark_gray>";
        if (oldTag.equals(c.getString("chat.class-tag")) && fr.cykalos.cykclasses.config.ConfigFiles.french()) {
            c.set("chat.class-tag", "<dark_gray>[</dark_gray><class> <gray>Niv. <level></gray><dark_gray>]</dark_gray>");
            saveConfig();
        }
        // Options added in a new version: default value in memory
        if (c.getDefaults() != null) {
            fr.cykalos.cykclasses.config.ConfigDefaults.fill(c, c.getDefaults(),
                    java.util.Set.of("leveling.mob-xp", "mythicmobs.mob-xp"));
        }
    }
}
