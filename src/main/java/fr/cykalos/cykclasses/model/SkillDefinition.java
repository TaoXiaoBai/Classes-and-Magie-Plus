package fr.cykalos.cykclasses.model;

import fr.cykalos.cykclasses.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Skill as declared in classes.yml.
 * The {@code type} points to the Java implementation; the {@code params} tune its values.
 */
public final class SkillDefinition {

    public final String id;
    public final String type;
    public final String name;
    public final List<String> description;
    public final Material icon;
    public final double manaCost;
    public final double cooldown;
    public final String cooldownGroup;
    public final double groupCooldown;
    public final String role;
    public final List<String> requiresEquipped;
    public final boolean legacy;
    public final int unlockLevel;
    /** Health cost (in half-hearts) instead of, or on top of, mana. */
    public final double healthCost;
    /** Item model (item_model component, e.g. "mypack:skills/charge") for the icon, or null. */
    public final String iconModel;
    /** Custom model data (float) for the icon, or null. */
    public final Float customModelData;
    private final Map<String, Object> params;

    public SkillDefinition(String id, String type, String name, List<String> description, Material icon,
                           double manaCost, double cooldown, int unlockLevel, double healthCost,
                           String iconModel, Float customModelData, Map<String, Object> params) {
        this(id, type, name, description, icon, manaCost, cooldown, unlockLevel, healthCost, iconModel,
                customModelData, params, "", 3, "", List.of(), true);
    }

    private SkillDefinition(String id, String type, String name, List<String> description, Material icon,
                            double manaCost, double cooldown, int unlockLevel, double healthCost,
                            String iconModel, Float customModelData, Map<String, Object> params,
                            String cooldownGroup, double groupCooldown, String role, List<String> requiresEquipped,
                            boolean legacy) {
        this.cooldownGroup = cooldownGroup;
        this.groupCooldown = groupCooldown;
        this.role = role;
        this.requiresEquipped = List.copyOf(requiresEquipped);
        this.legacy = legacy;
        this.id = id;
        this.type = type;
        this.name = name;
        this.description = description;
        this.icon = icon;
        this.manaCost = manaCost;
        this.cooldown = cooldown;
        this.unlockLevel = unlockLevel;
        this.healthCost = healthCost;
        this.iconModel = iconModel;
        this.customModelData = customModelData;
        this.params = params;
    }

    public static SkillDefinition load(String id, ConfigurationSection s) {
        String type = s.getString("type", id).toUpperCase(Locale.ROOT);
        Map<String, Object> params = new HashMap<>();
        ConfigurationSection p = s.getConfigurationSection("params");
        if (p != null) {
            params.putAll(p.getValues(false));
        }
        return new SkillDefinition(
                id.toLowerCase(Locale.ROOT),
                type,
                s.getString("name", id),
                s.getStringList("description"),
                ItemBuilder.material(s.getString("icon"), Material.BLAZE_POWDER),
                s.getDouble("mana", 0),
                s.getDouble("cooldown", 5),
                s.getInt("unlock-level", 1),
                s.getDouble("health-cost", 0),
                s.getString("icon-model"),
                s.isSet("custom-model-data") ? (float) s.getDouble("custom-model-data") : null,
                params,
                s.getString("cooldown-group", "").trim().toLowerCase(Locale.ROOT),
                s.getDouble("group-cooldown", 3),
                s.getString("ui.role", s.getString("role", "")),
                s.getStringList("requires-equipped").stream().map(v -> v.toLowerCase(Locale.ROOT)).distinct().toList(),
                s.getBoolean("legacy", true)
        );
    }

    public double d(String key, double def) {
        Object o = params.get(key);
        return o instanceof Number n ? n.doubleValue() : def;
    }

    public int i(String key, int def) {
        Object o = params.get(key);
        return o instanceof Number n ? n.intValue() : def;
    }

    public String s(String key, String def) {
        Object o = params.get(key);
        return o == null ? def : String.valueOf(o);
    }

    public boolean b(String key, boolean def) {
        Object o = params.get(key);
        return o instanceof Boolean bool ? bool : def;
    }

    public Map<String, Object> params() {
        return Collections.unmodifiableMap(params);
    }
}
