package fr.cykalos.cykclasses.skill.impl;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.service.CombatService.DamageKind;
import fr.cykalos.cykclasses.skill.SkillContext;
import fr.cykalos.cykclasses.skill.SkillService;
import fr.cykalos.cykclasses.skill.runtime.SkillRuntime;
import fr.cykalos.cykclasses.util.Fx;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class WarriorRoutes implements Listener {
    private static final String CHASE = "vendetta", DRINK = "war_draught", RAGE = "rage_sanguinaire";
    private static final String ESCORT = "escort_link", OATH = "keep_oath", SHARE = "intercede";
    private final CykClasses plugin;
    private WarriorRoutes(CykClasses plugin) { this.plugin = plugin; }

    public static void register(SkillService s, CykClasses plugin) {
        plugin.getServer().getScheduler().runTask(plugin, () ->
                plugin.getServer().getPluginManager().registerEvents(new WarriorRoutes(plugin), plugin));
        s.register("VENDETTA", WarriorRoutes::vendetta);
    }

    private static LivingEntity source(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof LivingEntity who) return who;
        return event.getDamager() instanceof Projectile arrow && arrow.getShooter() instanceof LivingEntity who ? who : null;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void remember(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player p) || !(event.getFinalDamage() > 0)) return;
        var r = plugin.runtime();
        var attacker = source(event);
        if (attacker instanceof Mob mob && r.basicAttack(p, mob, event)) {
            r.mark(p, CHASE, mob, CHASE, 60, mob, null);
        }
    }

    private static boolean vendetta(SkillContext c) {
        var r = c.plugin().runtime();
        Player p = c.player();
        var hit = r.mark(p, CHASE, Mob.class);
        boolean moved = r.consume(p, CHASE, hit, () -> {
            if (!r.ordinary(p, hit.value)) return false;
            Location start = p.getLocation();
            Vector direction = hit.value.getLocation().subtract(start).toVector().setY(0);
            double length = WarriorMath.chase(direction.length());
            if (length < .125) return false;
            direction.normalize();
            for (double step = length; step >= .125; step -= .125) {
                Location end = start.clone().add(direction.clone().multiply(step));
                if (!r.canLand(p, end, 5.00001)) continue;
                if (!r.land(p, end, 5.00001)) return false;
                Fx.dustLine(start, end, Color.RED, .25);
                return true;
            }
            return false;
        });
        if (!moved) c.noTarget();
        return moved;
    }
}
