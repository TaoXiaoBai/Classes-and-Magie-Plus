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
        s.register("SNUFF_LIGHT", routes::snuff);
    }

    private static Vector forward(Location at) {
        Location level = at.clone();
        level.setPitch(0);
        return level.getDirection();
    }

    private boolean ordinary(Player p, LivingEntity e) {
        return plugin.runtime().ordinary(p, e) && (plugin.mythic() == null || plugin.mythic().info(e).isEmpty());
    }

    private static void face(Mob mob, Vector direction) {
        if (direction.lengthSquared() < 1e-6) return;
        Location facing = mob.getLocation().setDirection(direction);
        mob.setRotation(facing.getYaw(), facing.getPitch());
    }

    private static final String SNUFF = "snuff_light";
    private final Map<UUID, List<Player>> watched = new HashMap<>();

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void attacked(EntityDamageByEntityEvent event) {
        var owners = watched.get(event.getEntity().getUniqueId());
        if (owners != null && event.getFinalDamage() > 0) {
            for (Player p : List.copyOf(owners)) plugin.runtime().remove(p, SNUFF);
        }
    }

    private boolean snuff(SkillContext c) {
        var r = plugin.runtime();
        Player p = c.player();
        Location center = r.point(p, "assassin:veil");
        if (center == null || !r.sameRoom(center, p.getLocation()) || center.distanceSquared(p.getLocation()) > 36
                || !(r.aim(p, 6, e -> ordinary(p, e)) instanceof Mob mob)
                || !r.nearby(p, center, 6).contains(mob)) return false;
        UUID id = mob.getUniqueId();
        int ticks = AssassinMath.ticks(5);
        var mark = r.mark(p, SNUFF, mob, SNUFF, ticks, center, () -> {
            r.remove(p, "assassin:watch");
            var owners = watched.get(id);
            if (owners != null && owners.remove(p) && owners.isEmpty()) watched.remove(id);
        });
        watched.computeIfAbsent(id, ignored -> new ArrayList<>()).add(p);
        LivingEntity[] previous = {mob.getTarget()};
        r.window(p, "assassin:watch", ticks, owner -> {
            if (r.mark(owner, SNUFF, Location.class) != mark) return false;
            LivingEntity target = mob.getTarget();
            boolean locked = target != null && !target.equals(previous[0]) && r.ally(owner, target);
            previous[0] = target;
            if (!locked) return true;
            r.consume(owner, SNUFF, mark, () -> {
                if (ordinary(owner, mob) && r.nearby(owner, center, 6).contains(mob)
                        && r.forget(owner, mob, AssassinMath.ticks(1))) {
                    face(mob, center.toVector().subtract(mob.getLocation().toVector()));
                }
                return true; // first relock spends this seal even if another focus won
            });
            return false;
        }, null);
        return true;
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
