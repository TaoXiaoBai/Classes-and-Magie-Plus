package fr.cykalos.cykclasses.skill;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.api.event.SkillCastEvent;
import fr.cykalos.cykclasses.api.event.SkillCastSuccessEvent;
import fr.cykalos.cykclasses.data.PlayerProfile;
import fr.cykalos.cykclasses.content.SkillMod;
import fr.cykalos.cykclasses.model.RpgClass;
import fr.cykalos.cykclasses.model.SkillDefinition;
import fr.cykalos.cykclasses.skill.impl.ArcherSkills;
import fr.cykalos.cykclasses.skill.impl.AssassinSkills;
import fr.cykalos.cykclasses.skill.impl.ClericSkills;
import fr.cykalos.cykclasses.skill.impl.MageSkills;
import fr.cykalos.cykclasses.skill.impl.MidSkills;
import fr.cykalos.cykclasses.skill.impl.MythicSkills;
import fr.cykalos.cykclasses.skill.impl.SentinelSkills;
import fr.cykalos.cykclasses.skill.impl.WarriorSkills;
import fr.cykalos.cykclasses.util.Text;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;

/**
 * Skill type registry and casting logic (mana, cooldown, level).
 */
public final class SkillService {

    private final CykClasses plugin;
    private final Map<String, SkillExecutor> executors = new HashMap<>();

    public SkillService(CykClasses plugin) {
        this.plugin = plugin;
        WarriorSkills.register(this);
        MageSkills.register(this);
        ArcherSkills.register(this);
        AssassinSkills.register(this);
        ClericSkills.register(this);
        MythicSkills.register(this);
        SentinelSkills.register(this, plugin);
        MidSkills.register(this, plugin);
    }

    /** Lets other plugins add their own skill types. */
    public void register(String type, SkillExecutor executor) {
        executors.put(type.toUpperCase(Locale.ROOT), executor);
    }

    public boolean hasType(String type) {
        return executors.containsKey(type.toUpperCase(Locale.ROOT));
    }

    public Map<String, SkillExecutor> types() {
        return Collections.unmodifiableMap(executors);
    }

    public List<SkillDefinition> skillsOf(PlayerProfile profile) {
        RpgClass rc = plugin.classes().effective(profile);
        return rc == null ? List.of() : new ArrayList<>(rc.skills().values());
    }

    public SkillDefinition find(PlayerProfile profile, String id) {
        RpgClass rc = plugin.classes().effective(profile);
        if (rc == null || id == null) {
            return null;
        }
        return rc.skills().get(id.toLowerCase(Locale.ROOT));
    }

    /** Casts the equipped skill at zero-based slot {@code index}. */
    public boolean castSlot(Player player, int index) {
        PlayerProfile profile = plugin.profiles().get(player);
        String id = plugin.loadout().id(profile, index);
        return !id.isEmpty() && cast(player, id);
    }

    public boolean cast(Player player, String id) {
        PlayerProfile profile = plugin.profiles().get(player);
        if (!profile.hasClass()) {
            plugin.messages().send(player, "no-class");
            return false;
        }
        SkillDefinition def = find(profile, id);
        if (def == null) {
            plugin.messages().send(player, "skill-unknown", Text.ph("skill", id));
            return false;
        }
        return cast(player, def);
    }

    public static double manaCost(SkillDefinition def, SkillMod mod) {
        return def.manaCost * mod.manaMultiplier();
    }

    public static long cooldownMillis(SkillDefinition def, SkillMod mod) {
        return (long) (def.cooldown * mod.cooldownMultiplier() * 1000);
    }

    private static String groupKey(SkillDefinition def) { return "@group:" + def.cooldownGroup; }

    private boolean usesGroup(PlayerProfile p, SkillDefinition def) {
        if (def.cooldownGroup.isEmpty()) return false;
        // Tripwire casts along an active return path without moving the player.
        return !def.type.equals("TRIPWIRE") || !plugin.runtime().hasPhase(p.getUuid(), "afterimage");
    }

    public long groupEnd(PlayerProfile p, SkillDefinition def) {
        return usesGroup(p, def) ? p.getCooldownEnd(groupKey(def)) : 0L;
    }

    public long cooldownEnd(PlayerProfile p, SkillDefinition def) {
        return Math.max(p.getCooldownEnd(def.id), groupEnd(p, def));
    }

    public boolean cast(Player player, SkillDefinition def) {
        PlayerProfile profile = plugin.profiles().get(player);
        if (def == null || find(profile, def.id) != def || plugin.loadout().slot(profile, def.id) < 0) {
            plugin.messages().send(player, "loadout.equip");
            return false;
        }
        if (player.isDead()) {
            return false;
        }
        if (profile.getLevel() < def.unlockLevel) {
            plugin.messages().actionBar(player, "skill-locked", Text.ph("skill", def.name), Text.ph("level", def.unlockLevel));
            return false;
        }
        if (plugin.runtime().hasPhase(player, def.id)) {
            var origin = player.getLocation();
            boolean used = plugin.runtime().usePhase(player, def.id);
            if (used) {
                Bukkit.getPluginManager().callEvent(new SkillCastSuccessEvent(player, def.id, origin));
                profile.touchCastActivity();
                plugin.skillBar().refresh(player);
                plugin.skillBar().showCooldown(player, def);
            }
            return used;
        }
        long now = System.currentTimeMillis();
        long cdEnd = cooldownEnd(profile, def);
        if (cdEnd > now) {
            plugin.messages().actionBar(player, "skill-cooldown", Text.ph("skill", def.name),
                    Text.ph("time", Text.format(Math.ceil((cdEnd - now) / 100.0) / 10.0)));
            fail(player);
            return false;
        }
        var skillMod = plugin.stats().skillMod(profile, def.id);
        SkillCastEvent event = new SkillCastEvent(player, def, manaCost(def, skillMod));
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return false;
        }
        double cost = event.getManaCost();
        if (profile.getMana() < cost) {
            plugin.messages().actionBar(player, "skill-no-mana", Text.ph("skill", def.name), Text.ph("cost", Text.format(cost)));
            fail(player);
            return false;
        }
        if (def.healthCost > 0 && player.getHealth() <= def.healthCost) {
            plugin.messages().actionBar(player, "skill-no-health", Text.ph("skill", def.name));
            fail(player);
            return false;
        }
        SkillExecutor executor = executors.get(def.type);
        if (executor == null) {
            plugin.messages().send(player, "skill-unknown", Text.ph("skill", def.type));
            return false;
        }
        var origin = player.getLocation();
        boolean ok;
        try {
            ok = executor.cast(new SkillContext(plugin, player, profile, def));
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Error while casting skill " + def.id, e);
            return false;
        }
        if (!ok) {
            return false;
        }
        profile.setMana(profile.getMana() - cost);
        if (cost > 0) {
            profile.addCounter("mana_spent", cost);
        }
        if (def.healthCost > 0) {
            player.setHealth(Math.max(1, player.getHealth() - def.healthCost));
        }
        plugin.runtime().touchCombat(player);
        profile.setCooldownEnd(def.id, now + cooldownMillis(def, skillMod));
        if (usesGroup(profile, def)) {
            profile.setCooldownEnd(groupKey(def), now + (long) (def.groupCooldown * 1000));
        }
        Bukkit.getPluginManager().callEvent(new SkillCastSuccessEvent(player, def.id, origin));
        var before = plugin.levels().availableSubclasses(player, profile);
        profile.addSkillUse(def.id);
        plugin.levels().checkNewSubclasses(player, profile, before);
        if (plugin.quests() != null && !player.getScoreboardTags().contains("town_trial_active")) {
            // Only counted when the skill was actually cast (mana spent, target found)
            plugin.quests().progress(player, fr.cykalos.cykclasses.quest.Objective.Type.SKILL, def.id, 1);
        }
        profile.touchCastActivity();
        plugin.skillBar().showCooldown(player, def);
        plugin.skillBar().refresh(player);
        return true;
    }

    private void fail(Player player) {
        player.playSound(Sound.sound(Key.key("block.note_block.bass"), Sound.Source.PLAYER, 0.6f, 0.6f));
    }

    // --- Skill mode (F then 1-8): delegated to SkillBar ---

    public void toggleCastMode(Player player) {
        plugin.skillBar().toggle(player);
    }

    public void setCastMode(Player player, boolean on) {
        if (on) {
            plugin.skillBar().enter(player);
        } else {
            plugin.skillBar().exit(player, true);
        }
    }
}
