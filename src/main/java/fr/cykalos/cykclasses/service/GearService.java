package fr.cykalos.cykclasses.service;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.model.StatModifier;
import fr.cykalos.cykclasses.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import java.util.regex.Pattern;

/**
 * Forge (quality items with rarity and random stats, unique items) and gems (forge.yml, gems.yml).
 * Data is stored in the item (PersistentDataContainer) and the description is regenerated.
 */
public final class GearService {

    public enum Category { WEAPON, RANGED, ARMOR }

    public record Rarity(String id, String label, String color, double weight, double weightPerLevel, double minWeight,
                         int minJobLevel, int minStats, int maxStats, int sockets, double power, double negativeChance) {
    }

    public record UniqueTemplate(String id, String name, List<Pattern> materials, List<String> lore, int sockets,
                                 StatModifier stats, Map<String, Object> rawStats) {
    }

    public record Gem(String id, String name, Material material, String itemModel, List<String> description,
                      double weight, Set<Category> appliesTo, StatModifier stats, Map<String, Object> rawStats) {
    }

    private static final Set<String> MULTIPLICATIVE = Set.of("melee-damage", "ranged-damage", "magic-damage", "damage-taken");

    private final CykClasses plugin;
    private final NamespacedKey kRarity, kStats, kSockets, kGems, kUnique, kUid, kCrafter, kGem;
    private final NamespacedKey kGemRaw, kGemRarity, kGemPurity;
    // Classes and Magie+: items made by other plugins (MythicMobs…) keep their own name and lore when forged;
    // the town scripts add an upgrade level (+N) and a required rank tier (stats only count when the player has the permission).
    private final NamespacedKey kBaseName, kBaseLore, kPlus, kReq;
    private String reqPermission = "town.rank.tier.<n>";
    private String plusSuffix = " <gold>+<plus>";
    private final List<Rarity> gemRarities = new ArrayList<>();
    private YamlConfiguration forge;
    private YamlConfiguration gems;
    private final Map<String, List<Pattern>> crafters = new HashMap<>();
    private CrafterSource crafterSource = CrafterSource.CAM;
    private final Map<String, List<Pattern>> jobsCrafters = new LinkedHashMap<>();
    private double jobsLevelScale = 0.2;
    private int jobsMaxForgeLevel = 50;
    private List<Pattern> anyoneTargets = List.of();
    private int anyoneLevel = 0;
    private final List<Rarity> rarities = new ArrayList<>();
    private final Map<String, UniqueTemplate> uniques = new LinkedHashMap<>();
    private final Map<String, Gem> gemDefs = new LinkedHashMap<>();
    /** unique template -> uid of the created item */
    private final Map<String, String> uniqueTaken = new HashMap<>();
    /** uids of unique items released by an admin: these copies are no longer valid. */
    private final java.util.Set<String> releasedUids = new java.util.HashSet<>();
    private File uniquesFile;

    public GearService(CykClasses plugin) {
        this.plugin = plugin;
        kRarity = new NamespacedKey(plugin, "gear_rarity");
        kStats = new NamespacedKey(plugin, "gear_stats");
        kSockets = new NamespacedKey(plugin, "gear_sockets");
        kGems = new NamespacedKey(plugin, "gear_gems");
        kUnique = new NamespacedKey(plugin, "gear_unique");
        kUid = new NamespacedKey(plugin, "gear_uid");
        kCrafter = new NamespacedKey(plugin, "gear_crafter");
        kGem = new NamespacedKey(plugin, "gem_id");
        kGemRaw = new NamespacedKey(plugin, "gem_raw");
        kGemRarity = new NamespacedKey(plugin, "gem_rarity");
        kGemPurity = new NamespacedKey(plugin, "gem_purity");
        kBaseName = new NamespacedKey(plugin, "gear_base_name");
        kBaseLore = new NamespacedKey(plugin, "gear_base_lore");
        kPlus = new NamespacedKey(plugin, "gear_plus");
        kReq = new NamespacedKey(plugin, "gear_req");
    }

    // ------------------------------------------------------------ Chargement

    private YamlConfiguration yaml(String name) {
        YamlConfiguration y = fr.cykalos.cykclasses.config.ConfigFiles.load(plugin, name);
        // Keys added in a new version: the plugin's default values.
        // Lists (gems, rarities, unique items…) are only filled when they are missing.
        fr.cykalos.cykclasses.config.ConfigDefaults.fill(plugin, y, fr.cykalos.cykclasses.config.ConfigFiles.resource(name), java.util.Set.of(
                "gems", "uniques", "rarities", "refining.rarities", "crafters", "jobs-plugin.crafters", "anyone.targets", "stat-pool",
                "refining.always-pure", "drops.targets", "drops.jobs", "refining.jobs"));
        return y;
    }

    private static List<Pattern> patterns(List<String> raw) {
        List<Pattern> out = new ArrayList<>();
        for (String s : raw) {
            out.add(Pattern.compile(s.toUpperCase(Locale.ROOT).replace(".", "\\.").replace("*", ".*")));
        }
        return out;
    }

    public void load() {
        forge = yaml("forge.yml");
        gems = yaml("gems.yml");
        crafters.clear();
        rarities.clear();
        uniques.clear();
        gemDefs.clear();
        ConfigurationSection cs = forge.getConfigurationSection("crafters");
        if (cs != null) {
            for (String job : cs.getKeys(false)) {
                crafters.put(job.toLowerCase(Locale.ROOT), patterns(cs.getStringList(job + ".targets")));
            }
        }
        String src = forge.getString("crafter-source", "cam").toLowerCase(Locale.ROOT).replace('_', '-');
        crafterSource = switch (src) {
            case "jobs-plugin", "jobs" -> CrafterSource.JOBS_PLUGIN;
            case "anyone", "all" -> CrafterSource.ANYONE;
            default -> CrafterSource.CAM;
        };
        jobsCrafters.clear();
        ConfigurationSection jc = forge.getConfigurationSection("jobs-plugin.crafters");
        if (jc != null) {
            for (String job : jc.getKeys(false)) {
                jobsCrafters.put(job.toLowerCase(Locale.ROOT), patterns(jc.getStringList(job + ".targets")));
            }
        }
        jobsLevelScale = forge.getDouble("jobs-plugin.level-scale", 0.2);
        jobsMaxForgeLevel = forge.getInt("jobs-plugin.max-forge-level", 50);
        anyoneTargets = patterns(forge.getStringList("anyone.targets"));
        anyoneLevel = forge.getInt("anyone.level", 0);
        reqPermission = forge.getString("requirement-permission", "town.rank.tier.<n>");
        plusSuffix = forge.getString("plus-suffix", " <gold>+<plus>");
        if (crafterSource == CrafterSource.JOBS_PLUGIN && plugin.jobsReborn() == null) {
            plugin.getLogger().warning("forge.yml: crafter-source is jobs-plugin but the Jobs plugin is not available: no quality items.");
        }
        ConfigurationSection rs = forge.getConfigurationSection("rarities");
        if (rs != null) {
            for (String id : rs.getKeys(false)) {
                ConfigurationSection r = rs.getConfigurationSection(id);
                if (r == null) {
                    continue;
                }
                List<Integer> range = r.getIntegerList("stats");
                rarities.add(new Rarity(id.toUpperCase(Locale.ROOT), r.getString("name", id), r.getString("color", "<white>"),
                        r.getDouble("weight", 1), r.getDouble("weight-per-level", 0), r.getDouble("min-weight", 0),
                        r.getInt("min-job-level", 0), range.isEmpty() ? 0 : range.get(0), range.size() < 2 ? (range.isEmpty() ? 0 : range.get(0)) : range.get(1),
                        r.getInt("sockets", 0), r.getDouble("power", 1), r.getDouble("negative-chance", 0.2)));
            }
        }
        ConfigurationSection us = forge.getConfigurationSection("uniques");
        if (us != null) {
            for (String id : us.getKeys(false)) {
                ConfigurationSection u = us.getConfigurationSection(id);
                if (u == null) {
                    continue;
                }
                ConfigurationSection st = u.getConfigurationSection("stats");
                uniques.put(id.toLowerCase(Locale.ROOT), new UniqueTemplate(id.toLowerCase(Locale.ROOT), u.getString("name", id),
                        patterns(u.getStringList("materials")), u.getStringList("lore"), u.getInt("sockets", 3),
                        StatModifier.load(st), st == null ? Map.of() : st.getValues(false)));
            }
        }
        ConfigurationSection gs = gems.getConfigurationSection("gems");
        if (gs != null) {
            for (String id : gs.getKeys(false)) {
                ConfigurationSection g = gs.getConfigurationSection(id);
                if (g == null) {
                    continue;
                }
                java.util.EnumSet<Category> applies = java.util.EnumSet.noneOf(Category.class);
                for (String a : g.getStringList("applies-to")) {
                    try {
                        applies.add(Category.valueOf(a.toUpperCase(Locale.ROOT)));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
                if (applies.isEmpty()) {
                    applies = java.util.EnumSet.allOf(Category.class);
                }
                ConfigurationSection st = g.getConfigurationSection("stats");
                Material m = Material.matchMaterial(g.getString("material", "AMETHYST_SHARD"));
                gemDefs.put(id.toLowerCase(Locale.ROOT), new Gem(id.toLowerCase(Locale.ROOT), g.getString("name", id),
                        m == null ? Material.AMETHYST_SHARD : m, g.getString("item-model"), g.getStringList("description"),
                        g.getDouble("weight", 10), applies, StatModifier.load(st), st == null ? Map.of() : st.getValues(false)));
            }
        }
        gemRarities.clear();
        ConfigurationSection gr = gems.getConfigurationSection("refining.rarities");
        if (gr != null) {
            for (String id : gr.getKeys(false)) {
                ConfigurationSection r = gr.getConfigurationSection(id);
                if (r != null) {
                    gemRarities.add(new Rarity(id.toUpperCase(Locale.ROOT), r.getString("name", id), r.getString("color", "<white>"),
                            r.getDouble("weight", 1), r.getDouble("weight-per-level", 0), r.getDouble("min-weight", 0),
                            r.getInt("min-job-level", 0), 0, 0, 0, r.getDouble("power", 1), 0));
                }
            }
        }
        loadUniques();
    }

    public List<Rarity> gemRarities() { return gemRarities; }

    /** Block used as the jeweler's workshop (stonecutter by default). */
    public boolean isStation(Material m) {
        Material station = Material.matchMaterial(gems.getString("refining.station", "STONECUTTER"));
        return station != null && station == m;
    }

    /** Jobs allowed to socket gems (gems.yml → socketing.jobs, empty = everyone). */
    public boolean canSocket(String jobId) {
        List<String> jobs = gems.getStringList("socketing.jobs");
        return jobs.isEmpty() || (jobId != null && jobs.contains(jobId));
    }

    public boolean canRefine(String jobId) {
        List<String> jobs = gems.getStringList("refining.jobs");
        return jobs.isEmpty() || (jobId != null && jobs.contains(jobId));
    }

    /** Chance (%) of each cutting rarity for a given level. */
    public Map<String, Double> gemRarityChances(int level) {
        Map<String, Double> out = new LinkedHashMap<>();
        double total = 0;
        double[] w = new double[gemRarities.size()];
        for (int i = 0; i < gemRarities.size(); i++) {
            Rarity r = gemRarities.get(i);
            w[i] = level < r.minJobLevel() ? 0 : Math.max(0, Math.max(r.minWeight(), r.weight() + r.weightPerLevel() * level));
            total += w[i];
        }
        for (int i = 0; i < gemRarities.size(); i++) {
            out.put(gemRarities.get(i).id(), total <= 0 ? 0 : w[i] / total * 100);
        }
        return out;
    }

    public double[] purityRange(int level, double bonus) {
        double perLevel = gems.getDouble("refining.purity.per-level", 0.8);
        double min = Math.min(100, gems.getDouble("refining.purity.min", 35) + perLevel * level + bonus);
        double max = Math.min(100, gems.getDouble("refining.purity.max", 80) + perLevel * level + bonus);
        return new double[]{min, max};
    }

    private void loadUniques() {
        uniquesFile = fr.cykalos.cykclasses.config.ConfigFiles.file(plugin, "forge-uniques.yml");
        uniqueTaken.clear();
        releasedUids.clear();
        YamlConfiguration y = YamlConfiguration.loadConfiguration(uniquesFile);
        for (String k : y.getKeys(false)) {
            if (k.equals(RELEASED_KEY)) {
                continue;
            }
            uniqueTaken.put(k.toLowerCase(Locale.ROOT), y.getString(k + ".uid", ""));
        }
        releasedUids.addAll(y.getStringList(RELEASED_KEY));
    }

    private void saveUnique(String templateId, String uid, Player crafter) {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(uniquesFile);
        y.set(templateId + ".uid", uid);
        y.set(templateId + ".crafter", crafter.getName());
        y.set(templateId + ".crafter-uuid", crafter.getUniqueId().toString());
        y.set(templateId + ".date", java.time.LocalDate.now().toString());
        try {
            y.save(uniquesFile);
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Could not save forge-uniques.yml", e);
        }
        uniqueTaken.put(templateId, uid);
    }

    private static final String RELEASED_KEY = "_liberes";

    /**
     * Admin: makes a unique item available at the forge again. The old copy becomes
     * invalid: it breaks as soon as it is in a player's inventory.
     */
    public boolean releaseUnique(String templateId) {
        String id = templateId.toLowerCase(Locale.ROOT);
        String oldUid = uniqueTaken.remove(id);
        if (oldUid == null) {
            return false;
        }
        YamlConfiguration y = YamlConfiguration.loadConfiguration(uniquesFile);
        y.set(id, null);
        if (!oldUid.isEmpty()) {
            releasedUids.add(oldUid);
            y.set(RELEASED_KEY, new ArrayList<>(releasedUids));
        }
        try {
            y.save(uniquesFile);
        } catch (IOException ignored) {
        }
        return true;
    }

    public Map<String, UniqueTemplate> uniques() { return uniques; }
    public Map<String, String> uniqueTaken() { return uniqueTaken; }
    public Map<String, Gem> gems() { return gemDefs; }
    public List<Rarity> rarities() { return rarities; }

    // ------------------------------------------------------------ Categories

    public static Category category(Material m) {
        String n = m.name();
        if (n.endsWith("_HELMET") || n.endsWith("_CHESTPLATE") || n.endsWith("_LEGGINGS") || n.endsWith("_BOOTS")
                || m == Material.SHIELD || m == Material.TURTLE_HELMET || m == Material.ELYTRA) {
            return Category.ARMOR;
        }
        if (m == Material.BOW || m == Material.CROSSBOW || m == Material.TRIDENT) {
            return Category.RANGED;
        }
        return Category.WEAPON;
    }

    /** Does the player's job craft this item with a quality? (this plugin's own jobs, crafters section) */
    public boolean isQualityCraft(String jobId, Material result) {
        if (jobId == null) {
            return false;
        }
        return matchesAny(crafters.get(jobId), result);
    }

    private static boolean matchesAny(List<Pattern> targets, Material result) {
        if (targets == null) {
            return false;
        }
        for (Pattern p : targets) {
            if (p.matcher(result.name()).matches()) {
                return true;
            }
        }
        return false;
    }

    /** Who crafts quality items (forge.yml → crafter-source). */
    public enum CrafterSource { CAM, JOBS_PLUGIN, ANYONE }

    public CrafterSource crafterSource() {
        return crafterSource;
    }

    /**
     * Forge level used to roll the rarity of this craft, or -1 when the craft gets no quality.
     * <ul>
     *   <li>{@code cam}: the player's job of this plugin must list the item in {@code crafters}; level = that job level.</li>
     *   <li>{@code jobs-plugin}: the player must have joined a Jobs Reborn job listed in {@code jobs-plugin.crafters}
     *       for this item; level = Jobs level × {@code jobs-plugin.level-scale} (rounded down, capped at
     *       {@code jobs-plugin.max-forge-level}).</li>
     *   <li>{@code anyone}: every player, items listed in {@code anyone.targets}; level = {@code anyone.level}.</li>
     * </ul>
     */
    public int forgeLevel(Player player, fr.cykalos.cykclasses.data.PlayerProfile profile, Material result) {
        switch (crafterSource) {
            case JOBS_PLUGIN -> {
                var hook = plugin.jobsReborn();
                if (hook == null) {
                    return -1;
                }
                List<String> jobs = new ArrayList<>();
                for (Map.Entry<String, List<Pattern>> e : jobsCrafters.entrySet()) {
                    if (matchesAny(e.getValue(), result)) {
                        jobs.add(e.getKey());
                    }
                }
                if (jobs.isEmpty()) {
                    return -1;
                }
                int lv = hook.bestLevel(player, jobs);
                if (lv < 0) {
                    return -1;
                }
                return Math.min(jobsMaxForgeLevel, (int) Math.floor(lv * jobsLevelScale));
            }
            case ANYONE -> {
                return matchesAny(anyoneTargets, result) ? anyoneLevel : -1;
            }
            default -> {
                return isQualityCraft(profile.getJobId(), result) ? plugin.jobs().level(profile) : -1;
            }
        }
    }

    // ------------------------------------------------------------ Forge

    /** Rolls the rarity according to the job level. */
    public Rarity rollRarity(int jobLevel) {
        return rollRarity(rarities, jobLevel);
    }

    private static Rarity rollRarity(List<Rarity> rarities, int jobLevel) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double total = 0;
        double[] weights = new double[rarities.size()];
        for (int i = 0; i < rarities.size(); i++) {
            Rarity ra = rarities.get(i);
            double w = jobLevel < ra.minJobLevel() ? 0 : Math.max(ra.minWeight(), ra.weight() + ra.weightPerLevel() * jobLevel);
            weights[i] = Math.max(0, w);
            total += weights[i];
        }
        if (total <= 0) {
            return rarities.isEmpty() ? null : rarities.getFirst();
        }
        double x = r.nextDouble(total);
        for (int i = 0; i < weights.length; i++) {
            x -= weights[i];
            if (x < 0) {
                return rarities.get(i);
            }
        }
        return rarities.getLast();
    }

    /**
     * Applies a quality to a crafted item. Returns the modified item.
     */
    public ItemStack forge(ItemStack item, Player crafter, int jobLevel, String forcedRarity) {
        return forge(item, crafter, jobLevel, forcedRarity, 0);
    }

    /** @param powerBonus specialization bonus (+0.15 = stats 15% stronger) */
    public ItemStack forge(ItemStack item, Player crafter, int jobLevel, String forcedRarity, double powerBonus) {
        Rarity rarity = forcedRarity == null ? rollRarity(jobLevel) : rarityById(forcedRarity);
        if (rarity == null) {
            return item;
        }
        Category cat = category(item.getType());
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        captureBase(meta, pdc);
        if (rarity.id().equals("UNIQUE")) {
            UniqueTemplate tpl = freeUnique(item.getType());
            if (tpl == null) {
                // No unique left for this item: the next best rarity.
                rarity = bestNonUnique();
                if (rarity == null) {
                    return item;
                }
            } else {
                String uid = UUID.randomUUID().toString();
                pdc.set(kRarity, PersistentDataType.STRING, "UNIQUE");
                pdc.set(kUnique, PersistentDataType.STRING, tpl.id());
                pdc.set(kUid, PersistentDataType.STRING, uid);
                pdc.set(kStats, PersistentDataType.STRING, encode(tpl.rawStats()));
                pdc.set(kSockets, PersistentDataType.INTEGER, tpl.sockets());
                pdc.set(kCrafter, PersistentDataType.STRING, crafter.getName());
                item.setItemMeta(meta);
                saveUnique(tpl.id(), uid, crafter);
                refreshLore(item);
                Bukkit.getServer().sendMessage(plugin.messages().get("forge.unique-broadcast",
                        Text.ph("player", crafter.getName()), Text.ph("item", tpl.name())));
                return item;
            }
        }
        Map<String, Object> stats = rollStats(cat, rarity, powerBonus);
        pdc.set(kRarity, PersistentDataType.STRING, rarity.id());
        pdc.set(kStats, PersistentDataType.STRING, encode(stats));
        pdc.set(kSockets, PersistentDataType.INTEGER, rarity.sockets());
        pdc.set(kCrafter, PersistentDataType.STRING, crafter.getName());
        item.setItemMeta(meta);
        refreshLore(item);
        return item;
    }

    /** Classes and Magie+: remembers the item's own name and lore the first time it is forged. */
    private void captureBase(ItemMeta meta, PersistentDataContainer pdc) {
        if (pdc.has(kRarity, PersistentDataType.STRING) || pdc.has(kBaseName, PersistentDataType.STRING) || !meta.hasDisplayName()) {
            return;
        }
        var gson = net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson();
        pdc.set(kBaseName, PersistentDataType.STRING, gson.serialize(meta.displayName()));
        List<Component> lore = meta.lore();
        if (lore != null && !lore.isEmpty()) {
            pdc.set(kBaseLore, PersistentDataType.LIST.strings(), lore.stream().map(gson::serialize).toList());
        }
    }

    /** Classes and Magie+: new stats for a forged item, same rarity, sockets and gems kept. False if it cannot be rerolled. */
    public boolean reroll(ItemStack item) {
        if (!isGear(item)) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        Rarity rarity = rarityById(pdc.get(kRarity, PersistentDataType.STRING));
        if (rarity == null || rarity.id().equals("UNIQUE") || pdc.has(kUnique, PersistentDataType.STRING)) {
            return false;
        }
        pdc.set(kStats, PersistentDataType.STRING, encode(rollStats(category(item.getType()), rarity, 0)));
        item.setItemMeta(meta);
        refreshLore(item);
        return true;
    }

    /** Classes and Magie+: upgrade level shown as a name suffix (+N). */
    public void setPlus(ItemStack item, int plus) { setInt(item, kPlus, plus); }

    /** Classes and Magie+: required rank tier; below it the item's stats and gems do not count. */
    public void setReq(ItemStack item, int req) { setInt(item, kReq, req); }

    private void setInt(ItemStack item, NamespacedKey key, int value) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }
        if (value <= 0) {
            meta.getPersistentDataContainer().remove(key);
        } else {
            meta.getPersistentDataContainer().set(key, PersistentDataType.INTEGER, value);
        }
        item.setItemMeta(meta);
        refreshLore(item);
    }

    /** Classes and Magie+: drops the "forged by" line (loot was not forged by the player). */
    public void clearCrafter(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }
        meta.getPersistentDataContainer().remove(kCrafter);
        item.setItemMeta(meta);
        refreshLore(item);
    }

    /** Classes and Magie+: does the player meet the item's required tier (forge.yml requirement-permission)? */
    public boolean meetsRequirement(Player player, ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return true;
        }
        int req = item.getItemMeta().getPersistentDataContainer().getOrDefault(kReq, PersistentDataType.INTEGER, 0);
        return req <= 0 || player.hasPermission(reqPermission.replace("<n>", String.valueOf(req)));
    }

    private Rarity rarityById(String id) {
        for (Rarity r : rarities) {
            if (r.id().equalsIgnoreCase(id)) {
                return r;
            }
        }
        return null;
    }

    private Rarity bestNonUnique() {
        Rarity best = null;
        for (Rarity r : rarities) {
            if (!r.id().equals("UNIQUE")) {
                best = r;
            }
        }
        return best;
    }

    private UniqueTemplate freeUnique(Material m) {
        List<UniqueTemplate> free = new ArrayList<>();
        for (UniqueTemplate t : uniques.values()) {
            if (uniqueTaken.containsKey(t.id())) {
                continue;
            }
            for (Pattern p : t.materials()) {
                if (p.matcher(m.name()).matches()) {
                    free.add(t);
                    break;
                }
            }
        }
        return free.isEmpty() ? null : free.get(ThreadLocalRandom.current().nextInt(free.size()));
    }

    private Map<String, Object> rollStats(Category cat, Rarity rarity, double powerBonus) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        ConfigurationSection pool = forge.getConfigurationSection("stat-pool." + cat.name().toLowerCase(Locale.ROOT));
        Map<String, Object> out = new LinkedHashMap<>();
        if (pool == null) {
            return out;
        }
        List<String> keys = new ArrayList<>(pool.getKeys(false));
        java.util.Collections.shuffle(keys);
        int count = rarity.maxStats() <= rarity.minStats() ? rarity.minStats() : r.nextInt(rarity.minStats(), rarity.maxStats() + 1);
        double negScale = forge.getDouble("negative-scale", 0.6);
        for (int i = 0; i < Math.min(count, keys.size()); i++) {
            String key = keys.get(i);
            List<Double> range = pool.getDoubleList(key);
            if (range.size() < 2) {
                continue;
            }
            double v = r.nextDouble(range.get(0), range.get(1) + 1e-9) * rarity.power() * (1 + powerBonus);
            if (r.nextDouble() < rarity.negativeChance()) {
                v = -v * negScale;
            }
            double stored;
            if (key.equals("damage-taken")) {
                stored = 1 - v;
            } else if (MULTIPLICATIVE.contains(key)) {
                stored = 1 + v;
            } else {
                stored = v;
            }
            out.put(key, Math.round(stored * 1000) / 1000.0);
        }
        return out;
    }

    // ------------------------------------------------------------ Lecture

    public boolean isGear(ItemStack item) {
        return item != null && item.hasItemMeta() && item.getItemMeta().getPersistentDataContainer().has(kRarity, PersistentDataType.STRING);
    }

    public String gemId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(kGem, PersistentDataType.STRING);
    }

    private static String encode(Map<String, Object> stats) {
        StringBuilder sb = new StringBuilder();
        stats.forEach((k, v) -> {
            if (v instanceof Number n) {
                if (!sb.isEmpty()) {
                    sb.append(';');
                }
                sb.append(k).append('=').append(n.doubleValue());
            }
        });
        return sb.toString();
    }

    private static Map<String, Object> decode(String s) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (s == null || s.isBlank()) {
            return out;
        }
        for (String part : s.split(";")) {
            String[] kv = part.split("=", 2);
            if (kv.length == 2) {
                try {
                    out.put(kv[0], Double.parseDouble(kv[1]));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return out;
    }

    private List<String> gemsOf(PersistentDataContainer pdc) {
        String raw = pdc.get(kGems, PersistentDataType.STRING);
        return raw == null || raw.isBlank() ? new ArrayList<>() : new ArrayList<>(Arrays.asList(raw.split(",")));
    }

    /** Total bonus of an item (stats + gems), or null if it is not a forged item. */
    public StatModifier modifiers(ItemStack item) {
        if (!isGear(item)) {
            return null;
        }
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        StatModifier m = StatModifier.load(decode(pdc.get(kStats, PersistentDataType.STRING)));
        for (String entry : gemsOf(pdc)) {
            Socketed sg = Socketed.parse(entry);
            Gem gem = gemDefs.get(sg.id());
            if (gem != null) {
                m.add(gem.stats().scaled(gemFactor(sg.rarity(), sg.purity())));
            }
        }
        return m;
    }

    /** Bonus of the worn equipment: weapon in hand (if it is a weapon), armour, off hand (shield). */
    /** Copy of a unique item released since then (/classe admin libererunique)? */
    public boolean isObsoleteUnique(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta() || releasedUids.isEmpty()) {
            return false;
        }
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        String uid = pdc.get(kUid, PersistentDataType.STRING);
        return uid != null && pdc.has(kUnique, PersistentDataType.STRING) && releasedUids.contains(uid);
    }

    /** Breaks invalid copies of unique items in the player's inventory. */
    public void breakObsoleteUniques(Player player) {
        if (releasedUids.isEmpty()) {
            return;
        }
        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack it = inv.getItem(i);
            if (!isObsoleteUnique(it)) {
                continue;
            }
            ItemMeta meta = it.getItemMeta();
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            UniqueTemplate tpl = uniques.get(pdc.get(kUnique, PersistentDataType.STRING));
            String name = tpl == null
                    ? net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(it.effectiveName())
                    : Text.plain(tpl.name());
            for (NamespacedKey k : new NamespacedKey[]{kRarity, kStats, kSockets, kGems, kUnique, kUid, kCrafter}) {
                pdc.remove(k);
            }
            meta.displayName(plugin.messages().item("forge.unique-broken-name", Text.ph("item", name)));
            meta.lore(List.of(plugin.messages().item("forge.unique-broken-lore")));
            it.setItemMeta(meta);
            inv.setItem(i, it);
            plugin.messages().send(player, "forge.unique-broken", Text.ph("item", name));
        }
    }

    public StatModifier equipped(Player player) {
        StatModifier total = new StatModifier();
        PlayerInventory inv = player.getInventory();
        ItemStack hand = inv.getItemInMainHand();
        if (isGear(hand) && category(hand.getType()) != Category.ARMOR && !isObsoleteUnique(hand) && meetsRequirement(player, hand)) {
            total.add(modifiers(hand));
        }
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack it = inv.getItem(slot);
            if (isGear(it) && !isObsoleteUnique(it) && meetsRequirement(player, it)) {
                total.add(modifiers(it));
            }
        }
        ItemStack off = inv.getItemInOffHand();
        if (isGear(off) && off.getType() == Material.SHIELD && !isObsoleteUnique(off) && meetsRequirement(player, off)) {
            total.add(modifiers(off));
        }
        return total;
    }

    /** Equipment fingerprint (to know when to recalculate stats). */
    public int signature(Player player) {
        PlayerInventory inv = player.getInventory();
        int h = 1;
        for (ItemStack it : new ItemStack[]{inv.getItemInMainHand(), inv.getItemInOffHand(), inv.getHelmet(),
                inv.getChestplate(), inv.getLeggings(), inv.getBoots()}) {
            h = 31 * h + (isGear(it) ? it.getItemMeta().getPersistentDataContainer().getOrDefault(kStats, PersistentDataType.STRING, "").hashCode()
                    + gemsOf(it.getItemMeta().getPersistentDataContainer()).hashCode() + it.getType().ordinal() : 0);
        }
        return h;
    }

    // ------------------------------------------------------------ Description

    public void refreshLore(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String rarityId = pdc.get(kRarity, PersistentDataType.STRING);
        if (rarityId == null) {
            return;
        }
        Rarity rarity = rarityById(rarityId);
        String uniqueId = pdc.get(kUnique, PersistentDataType.STRING);
        UniqueTemplate tpl = uniqueId == null ? null : uniques.get(uniqueId);
        String color = rarity == null ? "<white>" : rarity.color();
        var gson = net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson();
        String baseName = pdc.get(kBaseName, PersistentDataType.STRING);
        int plus = pdc.getOrDefault(kPlus, PersistentDataType.INTEGER, 0);
        if (tpl != null) {
            meta.displayName(Text.item(tpl.name()));
        } else if (baseName != null) {
            Component name = gson.deserialize(baseName);
            meta.displayName(plus > 0 ? name.append(Text.item(plusSuffix, Text.ph("plus", plus))) : name);
        } else {
            meta.displayName(Text.mm(color).append(Component.translatable(item.getType().translationKey()))
                    .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        }
        List<Component> lore = new ArrayList<>();
        lore.add(Text.item(rarity == null ? rarityId : rarity.label()));
        if (tpl != null) {
            lore.addAll(Text.itemLore(tpl.lore()));
        }
        List<String> baseLore = pdc.get(kBaseLore, PersistentDataType.LIST.strings());
        if (baseLore != null) {
            baseLore.forEach(s -> lore.add(gson.deserialize(s)));
        }
        String crafter = pdc.get(kCrafter, PersistentDataType.STRING);
        if (crafter != null) {
            lore.add(plugin.messages().item("forge.crafted-by", Text.ph("player", crafter)));
        }
        List<String> statLines = StatModifier.load(decode(pdc.get(kStats, PersistentDataType.STRING))).describe();
        if (!statLines.isEmpty()) {
            lore.add(Component.empty());
            statLines.forEach(l -> lore.add(Text.item("<gray>• " + l)));
        }
        int sockets = pdc.getOrDefault(kSockets, PersistentDataType.INTEGER, 0);
        List<String> gemList = gemsOf(pdc);
        if (sockets > 0) {
            lore.add(Component.empty());
            for (int i = 0; i < sockets; i++) {
                if (i < gemList.size()) {
                    Socketed sg = Socketed.parse(gemList.get(i));
                    Gem g = gemDefs.get(sg.id());
                    String desc;
                    if (g == null) {
                        desc = sg.id();
                    } else {
                        Rarity gr = gemRarityById(sg.rarity());
                        String quality = gr == null ? "" : " " + gr.color() + "[" + Text.plain(gr.label())
                                + (sg.purity() >= 0 ? " · " + Math.round(sg.purity()) + "%" : "") + "]";
                        desc = g.name() + quality + " <dark_gray>(" + String.join(", ",
                                stripColors(g.stats().scaled(gemFactor(sg.rarity(), sg.purity())).describe())) + ")";
                    }
                    lore.add(Text.item(gems.getString("socket-filled", "<white>◆ ") + desc));
                } else {
                    lore.add(Text.item(gems.getString("socket-empty", plugin.messages().raw("ui.socket"))));
                }
            }
        }
        meta.lore(lore);
        item.setItemMeta(meta);
    }

    private static List<String> stripColors(List<String> lines) {
        List<String> out = new ArrayList<>();
        for (String l : lines) {
            out.add(Text.plain(l));
        }
        return out;
    }

    // ------------------------------------------------------------ Gemmes

    /** Socketed gem: id, cutting rarity (null = old gem) and purity (-1 = unknown). */
    public record Socketed(String id, String rarity, double purity) {
        static Socketed parse(String entry) {
            String[] p = entry.split("\\|");
            String rarity = p.length > 1 && !p[1].isBlank() ? p[1] : null;
            double purity = -1;
            if (p.length > 2) {
                try {
                    purity = Double.parseDouble(p[2]);
                } catch (NumberFormatException ignored) {
                }
            }
            return new Socketed(p[0], rarity, purity);
        }

        String encode() {
            return id + "|" + (rarity == null ? "" : rarity) + "|" + Math.round(purity);
        }
    }

    public Rarity gemRarityById(String id) {
        if (id == null) {
            return null;
        }
        for (Rarity r : gemRarities) {
            if (r.id().equalsIgnoreCase(id)) {
                return r;
            }
        }
        return null;
    }

    /** Stat multiplier of a cut gem according to its rarity and purity (1 for old gems). */
    public double gemFactor(String rarityId, double purity) {
        Rarity r = gemRarityById(rarityId);
        if (r == null) {
            return 1;
        }
        double minF = gems.getDouble("refining.purity-min-factor", 0.5);
        double p = purity < 0 ? 100 : Math.max(0, Math.min(100, purity));
        return r.power() * (minF + (1 - minF) * p / 100.0);
    }

    public boolean isRawGem(ItemStack item) {
        return gemId(item) != null && item.getItemMeta().getPersistentDataContainer().has(kGemRaw, PersistentDataType.BYTE);
    }

    /** Raw gem (to be cut by a jeweler). */
    public ItemStack createRawGem(Gem gem, int amount) {
        ItemStack it = new ItemStack(gem.material(), Math.max(1, amount));
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Text.item(gems.getString("raw-name", plugin.messages().raw("ui.raw")).replace("<gem>", Text.plain(gem.name()))));
        List<Component> lore = new ArrayList<>(Text.itemLore(gem.description()));
        lore.add(Component.empty());
        lore.add(plugin.messages().item("gems.raw-line"));
        lore.add(plugin.messages().item("gems.raw-how"));
        meta.lore(lore);
        if (gem.itemModel() != null) {
            NamespacedKey model = NamespacedKey.fromString(gem.itemModel() + gems.getString("raw-model-suffix", ""));
            if (model != null) {
                meta.setItemModel(model);
            }
        }
        meta.getPersistentDataContainer().set(kGem, PersistentDataType.STRING, gem.id());
        meta.getPersistentDataContainer().set(kGemRaw, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(meta);
        return it;
    }

    /** Cut gem without rarity (compatibility / admin command without rarity). */
    public ItemStack createGem(Gem gem, int amount) {
        return createGem(gem, amount, null, -1);
    }

    /** Cut gem with rarity and purity. */
    public ItemStack createGem(Gem gem, int amount, String rarityId, double purity) {
        ItemStack it = new ItemStack(gem.material(), Math.max(1, amount));
        ItemMeta meta = it.getItemMeta();
        Rarity r = gemRarityById(rarityId);
        meta.displayName(Text.item((r == null ? "" : r.color()) + Text.plain(gem.name())));
        List<Component> lore = new ArrayList<>();
        if (r != null) {
            lore.add(Text.item(r.label()));
            lore.add(plugin.messages().item("gems.purity", Text.ph("purity", Math.round(purity))));
        }
        lore.addAll(Text.itemLore(gem.description()));
        lore.add(Component.empty());
        gem.stats().scaled(gemFactor(rarityId, purity)).describe().forEach(l -> lore.add(Text.item("<gray>• " + l)));
        lore.add(Component.empty());
        List<String> cats = new ArrayList<>();
        gem.appliesTo().forEach(c -> cats.add(plugin.messages().raw("gems.category-" + c.name().toLowerCase(Locale.ROOT))));
        lore.add(plugin.messages().item("gems.applies", Text.ph("types", String.join(", ", cats))));
        lore.add(plugin.messages().item("gems.how"));
        meta.lore(lore);
        if (gem.itemModel() != null) {
            NamespacedKey model = NamespacedKey.fromString(gem.itemModel());
            if (model != null) {
                meta.setItemModel(model);
            }
        }
        meta.setEnchantmentGlintOverride(true);
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(kGem, PersistentDataType.STRING, gem.id());
        if (r != null) {
            pdc.set(kGemRarity, PersistentDataType.STRING, r.id());
            pdc.set(kGemPurity, PersistentDataType.DOUBLE, purity);
        }
        it.setItemMeta(meta);
        return it;
    }

    /** Cuts a raw gem: rarity according to the level, random purity. */
    public ItemStack refine(Gem gem, int jobLevel, int bonusLevels, double bonusPurity) {
        Rarity r = rollRarity(gemRarities, jobLevel + bonusLevels);
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        double perLevel = gems.getDouble("refining.purity.per-level", 0.8);
        double min = gems.getDouble("refining.purity.min", 35) + perLevel * jobLevel;
        double max = gems.getDouble("refining.purity.max", 80) + perLevel * jobLevel;
        double purity = rnd.nextDouble(Math.min(min, max), Math.max(min, max) + 1e-9) + bonusPurity;
        purity = Math.max(1, Math.min(100, Math.round(purity)));
        if (r != null && gems.getStringList("refining.always-pure").contains(r.id())) {
            purity = 100;
        }
        return createGem(gem, 1, r == null ? null : r.id(), purity);
    }

    /** Result of a socketing attempt. */
    public enum SocketResult { OK, NOT_GEAR, NO_SOCKET, WRONG_TYPE, UNKNOWN_GEM, RAW }

    public SocketResult socket(ItemStack target, ItemStack gemItem) {
        String gemId = gemId(gemItem);
        Gem gem = gemId == null ? null : gemDefs.get(gemId);
        if (gem == null) {
            return SocketResult.UNKNOWN_GEM;
        }
        if (!isGear(target)) {
            return SocketResult.NOT_GEAR;
        }
        if (isRawGem(gemItem)) {
            return SocketResult.RAW;
        }
        if (!gem.appliesTo().contains(category(target.getType()))) {
            return SocketResult.WRONG_TYPE;
        }
        ItemMeta meta = target.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        int sockets = pdc.getOrDefault(kSockets, PersistentDataType.INTEGER, 0);
        List<String> list = gemsOf(pdc);
        if (list.size() >= sockets) {
            return SocketResult.NO_SOCKET;
        }
        PersistentDataContainer gp = gemItem.getItemMeta().getPersistentDataContainer();
        String rarity = gp.get(kGemRarity, PersistentDataType.STRING);
        double purity = gp.getOrDefault(kGemPurity, PersistentDataType.DOUBLE, -1.0);
        list.add(new Socketed(gem.id(), rarity, purity).encode());
        pdc.set(kGems, PersistentDataType.STRING, String.join(",", list));
        target.setItemMeta(meta);
        refreshLore(target);
        return SocketResult.OK;
    }

    /** Gem rolled while mining, or null. */
    public Gem rollGemDrop(String jobId, int jobLevel, Material block, double extraChance) {
        ConfigurationSection d = gems.getConfigurationSection("drops");
        if (d == null || gemDefs.isEmpty()) {
            return null;
        }
        List<String> jobs = d.getStringList("jobs");
        if (!jobs.isEmpty() && (jobId == null || !jobs.contains(jobId))) {
            return null;
        }
        boolean match = false;
        for (Pattern p : patterns(d.getStringList("targets"))) {
            if (p.matcher(block.name()).matches()) {
                match = true;
                break;
            }
        }
        if (!match) {
            return null;
        }
        double chance = d.getDouble("base-chance", 0.01) + d.getDouble("chance-per-job-level", 0.001) * jobLevel + extraChance;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        if (r.nextDouble() >= chance) {
            return null;
        }
        double total = gemDefs.values().stream().mapToDouble(g -> Math.max(0, g.weight())).sum();
        double x = r.nextDouble(Math.max(total, 1e-9));
        for (Gem g : gemDefs.values()) {
            x -= Math.max(0, g.weight());
            if (x < 0) {
                return g;
            }
        }
        return null;
    }
}
