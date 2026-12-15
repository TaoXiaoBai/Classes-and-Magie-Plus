package fr.cykalos.cykclasses.skill.impl;

import fr.cykalos.cykclasses.CykClasses;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;

/** Interrupt on a hit (including absorbed damage), not only on actual health loss. */
public final class RefluxListener implements Listener {
    private final CykClasses plugin;

    public RefluxListener(CykClasses plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player p) interrupt(p);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.hasChangedPosition()) interrupt(event.getPlayer());
    }

    private void interrupt(Player p) {
        var runtime = plugin.runtime();
        if (!runtime.active(p, MageSkills.REFLUX)) return;
        runtime.remove(p, MageSkills.REFLUX);
        p.playSound(p.getLocation(), Sound.BLOCK_FIRE_EXTINGUISH, 0.25f, 1.7f);
    }
}
