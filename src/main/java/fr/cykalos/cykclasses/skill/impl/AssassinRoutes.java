package fr.cykalos.cykclasses.skill.impl;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.service.CombatService.DamageKind;
import fr.cykalos.cykclasses.skill.SkillContext;
import fr.cykalos.cykclasses.skill.SkillService;
import fr.cykalos.cykclasses.util.Fx;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Route effects run on SkillRuntime's single pulse. */
public final class AssassinRoutes implements Listener {
    private final CykClasses plugin;

    private AssassinRoutes(CykClasses plugin) { this.plugin = plugin; }

    public static void register(SkillService s, CykClasses plugin) {
        var routes = new AssassinRoutes(plugin);
        plugin.getServer().getScheduler().runTask(plugin, () ->
                plugin.getServer().getPluginManager().registerEvents(routes, plugin));
        s.register("BORROW_SHADOW", AssassinRoutes::borrow);
    }

    private static Vector forward(Location at) {
        Location level = at.clone();
        level.setPitch(0);
        return level.getDirection();
    }

    private static boolean borrow(SkillContext c) {
        Player p = c.player();
        var r = c.plugin().runtime();
        Location image = r.point(p, "afterimage"), from = p.getLocation();
        if (image == null || !r.hasPhase(p, "afterimage") || !r.sameRoom(from, image)
                || from.distanceSquared(image) > 36) return false;
        Location to = image.clone().add(forward(from).multiply(3));
        to.setDirection(from.getDirection());
        if (!r.canLand(p, to, 9.00001) || from.distanceSquared(to) < .01
                || !r.visible(image.clone().add(0, .2, 0), to.clone().add(0, .2, 0), 3.00001)
                || !r.visible(p.getEyeLocation(), to.clone().add(0, .2, 0), 11)
                || !AssassinMath.shade(to.getBlock().getLightLevel()) || !r.land(p, to, 9.00001)) return false;
        r.cancelPhase(p, "afterimage");
        r.remove(p, "afterimage");
        r.remove(p, "afterimage:glow");
        p.setFallDistance(0);
        Fx.particle(to, Particle.SMOKE, 10, .25, .03);
        return true;
    }
}
