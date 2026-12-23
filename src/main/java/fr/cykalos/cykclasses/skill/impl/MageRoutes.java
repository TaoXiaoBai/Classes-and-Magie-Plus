package fr.cykalos.cykclasses.skill.impl;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.service.CombatService.DamageKind;
import fr.cykalos.cykclasses.skill.SkillContext;
import fr.cykalos.cykclasses.skill.SkillService;
import fr.cykalos.cykclasses.skill.runtime.ArrowTracks;
import fr.cykalos.cykclasses.skill.runtime.LineCrossing;
import fr.cykalos.cykclasses.skill.runtime.SkillRuntime;
import fr.cykalos.cykclasses.util.Fx;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class MageRoutes implements Listener {
    private final CykClasses plugin;
    private final ArrowTracks arrows;
    private static final String ICE = "thin_ice", SEAL = "frost_seal";

    private MageRoutes(CykClasses plugin) {
        this.plugin = plugin;
        arrows = new ArrowTracks(plugin, this::intercept);
    }

    public static void register(SkillService s, CykClasses plugin) {
        plugin.getServer().getScheduler().runTask(plugin, () ->
                plugin.getServer().getPluginManager().registerEvents(new MageRoutes(plugin), plugin));
        s.register("THIN_ICE", MageRoutes::ice);
        s.register("FROST_SEAL", MageRoutes::seal);
    }

    private static boolean seal(SkillContext c) {
        var r = c.plugin().runtime();
        Player p = c.player();
        var mark = r.mark(p, ICE, Ice.class);
        if (mark == null || !mark.value.clear(r, p, true)) return false;
        Ice line = mark.value;
        int ticks = MageMath.sealTicks(mark.end - r.now());
        if (ticks == 0 || !r.consume(p, ICE, mark, () -> true)) return false;
        r.mark(p, SEAL, p, SEAL, ticks, line, () -> r.remove(p, SEAL + ":pulse"));
        r.window(p, SEAL + ":pulse", ticks, owner -> {
            if (!line.clear(r, owner, true)) { r.remove(owner, SEAL); return false; }
            if (r.now() % 5 == 0) {
                for (int i = 0; i <= 3; i++) Fx.line(line.edge(-2.5, i), line.edge(2.5, i), Particle.SNOWFLAKE, .4);
            }
            return true;
        }, null);
        return true;
    }

    private boolean intercept(Player p, Mob shooter, Location from, Location to) {
        var r = plugin.runtime();
        var mark = r.mark(p, SEAL, Ice.class);
        if (mark == null || !r.sameRoom(from, mark.value.center)) return false;
        Ice line = mark.value;
        Vector a = from.toVector().subtract(line.center.toVector());
        Vector b = to.toVector().subtract(line.center.toVector());
        if (!MageMath.crosses(a.dot(line.side), a.getY(), a.dot(line.forward),
                b.dot(line.side), b.getY(), b.dot(line.forward)) || !arrows.eligible(p, shooter)
                || !r.visible(from, to, 8) || !line.clear(r, p, true)) return false;
        return r.consume(p, SEAL, mark, () -> r.claimProtection(p));
    }

    private record Ice(Location center, Vector forward, Vector side) {
        Location edge(double x, double height) {
            return center.clone().add(side.clone().multiply(x)).add(0, height, 0);
        }

        boolean clear(SkillRuntime r, Player p, boolean curtain) {
            if (!r.visible(p.getEyeLocation(), center, 32)) return false;
            for (int i = 0; i <= (curtain ? 6 : 0); ++i) {
                if (!r.visible(edge(-2.5, i * .5), edge(2.5, i * .5), 5.001)) return false;
            }
            return true;
        }
    }

    private static boolean ice(SkillContext c) {
        Player p = c.player();
        var r = c.plugin().runtime();
        Location eye = p.getEyeLocation();
        var hit = p.getWorld().rayTraceBlocks(eye, eye.getDirection(), 12, FluidCollisionMode.NEVER, false);
        if (hit == null || hit.getHitBlockFace() != BlockFace.UP) { c.noTarget(); return false; }
        Location center = hit.getHitPosition().toLocation(p.getWorld()).add(0, .1, 0);
        eye.setPitch(0);
        Vector front = eye.getDirection();
        Ice line = new Ice(center, front, front.clone().rotateAroundY(Math.PI / 2));
        if (!line.clear(r, p, false)) return false;
        for (int i = -10; i <= 10; i++) {
            Location at = line.edge(i * .25, 0);
            if (p.getWorld().rayTraceBlocks(at, new Vector(0, -1, 0), .2, FluidCollisionMode.NEVER, false) == null) return false;
        }
        var crossing = new LineCrossing(line.edge(-2.5, 0), line.edge(2.5, 0));
        var moved = new HashSet<UUID>();
        r.mark(p, ICE, p, ICE, 100, line, () -> r.remove(p, ICE + ":pulse"));
        r.window(p, ICE + ":pulse", 100, owner -> {
            if (!line.clear(r, owner, false)) { r.remove(owner, ICE); return false; }
            if (r.now() % 5 == 0) Fx.line(line.edge(-2.5, 0), line.edge(2.5, 0), Particle.SNOWFLAKE, .25);
            if (moved.size() < 3) crossing.sample(r, owner, mob -> {
                if (!r.ordinary(owner, mob) || !moved.add(mob.getUniqueId())) return false;
                r.land(mob, mob.getLocation().add(front.clone().multiply(2)), 2.001);
                return moved.size() == 3;
            });
            return true;
        }, null);
        return true;
    }
}
