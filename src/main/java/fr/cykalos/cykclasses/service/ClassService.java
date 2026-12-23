package fr.cykalos.cykclasses.service;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.api.event.PlayerClassChangeEvent;
import fr.cykalos.cykclasses.data.PlayerProfile;
import fr.cykalos.cykclasses.model.RpgClass;
import fr.cykalos.cykclasses.util.Text;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.entity.Player;

/**
 * Class choice, evolution and reset.
 */
public final class ClassService {

    private final CykClasses plugin;

    public ClassService(CykClasses plugin) {
        this.plugin = plugin;
    }

    /** A player chooses a base class. */
    public boolean choose(Player player, RpgClass rc) {
        PlayerProfile profile = plugin.profiles().get(player);
        if (profile.hasClass()) {
            plugin.messages().send(player, "already-has-class");
            return false;
        }
        if (rc.isSubclass()) {
            return false;
        }
        return apply(player, profile, rc, false);
    }

    /** A stale or partial configuration must not turn an empty requirement list into a pass. */
    public boolean canAdvance(Player player, PlayerProfile profile, RpgClass sub) {
        if (sub.parent == null || !sub.parent.id.equals(profile.getClassId())
                || profile.getLevel() < 20 || !profile.trialPassed()) return false;
        var rules = sub.requirements();
        return rules.size() == 2
                && rules.stream().anyMatch(r -> r.type == fr.cykalos.cykclasses.model.Requirement.Type.LEVEL && r.amount == 20)
                && rules.stream().anyMatch(r -> r.type == fr.cykalos.cykclasses.model.Requirement.Type.COUNTER
                        && r.target.equals("town_trial_" + sub.parent.id) && r.amount == 1)
                && rules.stream().allMatch(r -> r.isMet(profile, player));
    }

    /** Evolution into a subclass if the conditions are met. */
    public boolean chooseSubclass(Player player, RpgClass sub) {
        PlayerProfile profile = plugin.profiles().get(player);
        if (!profile.hasClass()) {
            plugin.messages().send(player, "no-class");
            return false;
        }
        if (profile.getSubclassId() != null) {
            plugin.messages().send(player, "subclass-already");
            return false;
        }
        if (sub.parent == null || !sub.parent.id.equals(profile.getClassId())) {
            return false;
        }
        if (!canAdvance(player, profile, sub)) {
            plugin.messages().send(player, "subclass-locked", Text.ph("class", sub.name));
            return false;
        }
        return apply(player, profile, sub, false);
    }

    /**
     * Applies a class or subclass directly (without checking the conditions if {@code force}).
     */
    public boolean apply(Player player, PlayerProfile profile, RpgClass rc, boolean force) {
        RpgClass old = plugin.classes().effective(profile);
        PlayerClassChangeEvent event = new PlayerClassChangeEvent(player, old, rc);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled() && !force) {
            return false;
        }
        if (!force && rc.isSubclass() && !canAdvance(player, profile, rc)) return false;
        profile.setTrialPassed(false);
        if (!rc.isSubclass() || !rc.parent.id.equals(profile.getClassId())) {
            plugin.runtime().clear(player);
            profile.saveBar(java.util.Collections.nCopies(8, ""), java.util.List.of());
            profile.clearCooldowns();
        }
        if (rc.isSubclass()) {
            profile.setClassId(rc.parent.id);
            profile.setSubclassId(rc.id);
            plugin.messages().send(player, "subclass-chosen", Text.ph("class", rc.name));
            player.playSound(Sound.sound(Key.key("ui.toast.challenge_complete"), Sound.Source.PLAYER, 1f, 1f));
        } else {
            profile.setClassId(rc.id);
            profile.setSubclassId(null);
            plugin.messages().send(player, "class-chosen", Text.ph("class", rc.name));
            Bukkit.getServer().sendMessage(plugin.messages().get("class-chosen-broadcast",
                    Text.ph("player", player.getName()), Text.ph("class", rc.name)));
            player.playSound(Sound.sound(Key.key("block.enchantment_table.use"), Sound.Source.PLAYER, 1f, 1f));
        }
        plugin.profiles().saveAsync(profile);
        plugin.loadout().reconcile(player);
        plugin.stats().apply(player);
        profile.setMana(plugin.stats().maxMana(profile));
        plugin.character().giveKit(player, rc.id);
        if (!rc.isSubclass()) {
            plugin.character().continueCreation(player);
        }
        player.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, player.getLocation().add(0, 1, 0), 50, 0.5, 1, 0.5, 0.3);
        return true;
    }

    public long classResetLeft(PlayerProfile profile) {
        long cd = plugin.getConfig().getLong("reset.cooldown-minutes", 60) * 60_000L;
        return profile.getLastReset() + cd - System.currentTimeMillis();
    }

    /** Check both when opening the confirmation and when committing it. */
    public boolean canReset(Player player) {
        if (!player.hasPermission("cykclasses.reset")) {
            plugin.messages().send(player, "no-permission");
            return false;
        }
        if (!plugin.getConfig().getBoolean("reset.enabled", true)) {
            plugin.messages().send(player, "reset-disabled");
            return false;
        }
        PlayerProfile profile = plugin.profiles().get(player);
        if (!profile.hasClass()) {
            plugin.messages().send(player, "no-class");
            return false;
        }
        long left = classResetLeft(profile);
        if (left > 0) {
            long minutes = (left + 59_999) / 60_000;
            plugin.messages().send(player, "reset-cooldown", Text.ph("time", minutes + plugin.messages().raw("class-exit.minutes")));
            return false;
        }
        return true;
    }

    public boolean reset(Player player, boolean admin) {
        if (!admin && !canReset(player)) return false;
        PlayerProfile profile = plugin.profiles().get(player);
        RpgClass old = plugin.classes().effective(profile);
        PlayerClassChangeEvent event = new PlayerClassChangeEvent(player, old, null);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled() && !admin) {
            plugin.messages().send(player, "class-exit.blocked");
            return false;
        }
        plugin.runtime().clear(player);
        plugin.skillBar().exit(player, false);
        profile.resetClass(plugin.getConfig().getBoolean("reset.keep-level", false));
        if (!plugin.getConfig().getBoolean("reset.keep-race", true)) {
            profile.setRaceId(null);
        }
        profile.setLastReset(System.currentTimeMillis());
        plugin.profiles().saveAsync(profile);
        plugin.combat().clear(player.getUniqueId());
        plugin.stats().apply(player);
        plugin.messages().send(player, "reset-done");
        return true;
    }
}
