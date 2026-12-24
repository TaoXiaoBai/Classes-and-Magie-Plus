package fr.cykalos.cykclasses.skill.impl;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.content.TreeUnlock;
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
        s.register("SHATTER_FROST", MageRoutes::shatter);
        s.register("DRAW_FLAME", MageRoutes::draw);
        s.register("EMBER_TRAIL", MageRoutes::trail);
    }

    private static final String AURA = "aura_ardente", TRAIL = "ember_trail";

    private static final class Path {
        final List<Location> points = new ArrayList<>(); // newest first

        void step(SkillRuntime r, Location feet) {
            Location point = feet.clone().add(0, .15, 0);
            if (!points.isEmpty() && !r.visible(point, points.getFirst(), 1.5)) points.clear();
            if (!points.isEmpty() && point.distanceSquared(points.getFirst()) < .0025) return;
            points.addFirst(point);
            double remaining = 6;
            for (int i = 1; i < points.size(); ++i) {
                Location a = points.get(i - 1), b = points.get(i);
                double length = a.distance(b);
                if (length >= remaining) {
                    points.set(i, a.clone().add(b.toVector().subtract(a.toVector()).multiply(MageMath.fraction(length, remaining))));
                    points.subList(i + 1, points.size()).clear();
                    break;
                }
                remaining -= length;
            }
        }

        boolean valid(SkillRuntime r, Player p) {
            if (points.size() < 2 || !r.visible(p.getEyeLocation(), points.getFirst(), 32)) return false;
            for (int i = 1; i < points.size(); i++) if (!r.visible(points.get(i - 1), points.get(i), 1.501)) return false;
            return true;
        }

        boolean contains(SkillRuntime r, Mob m) {
            Location at = m.getLocation().add(0, .15, 0);
            for (int i = 1; i < points.size(); ++i) {
                Location a = points.get(i - 1);
                Vector delta = points.get(i).toVector().subtract(a.toVector());
                if (delta.lengthSquared() < 1e-10) continue;
                double t = at.toVector().subtract(a.toVector()).dot(delta) / delta.lengthSquared();
                Location nearest = a.clone().add(delta.multiply(Math.clamp(t, 0, 1)));
                if (at.distanceSquared(nearest) <= .5625 && r.visible(nearest, m.getEyeLocation(), 4)) return true;
            }
            return false;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void teleport(PlayerTeleportEvent event) {
        var aura = plugin.runtime().mark(event.getPlayer(), AURA, Path.class);
        if (aura != null) aura.value.points.clear();
    }

    static void aura(SkillContext c, int ticks, java.util.function.IntConsumer pulse) {
        var r = c.plugin().runtime();
        Player p = c.player();
        Path path = new Path();
        path.step(r, p.getLocation());
        var mark = r.mark(p, AURA, p, AURA, ticks, path, () -> r.remove(p, AURA + ":pulse"));
        r.window(p, AURA + ":pulse", ticks, owner -> {
            if (r.mark(owner, AURA, Path.class) != mark) return false;
            path.step(r, owner.getLocation());
            int age = (int) (r.now() - mark.start - 1);
            if (age % 10 == 0) pulse.accept(age / 10);
            return true;
        }, null);
    }

    private static boolean trail(SkillContext c) {
        var r = c.plugin().runtime();
        Player p = c.player();
        var aura = r.mark(p, AURA, Path.class);
        if (aura == null) return false;
        Path path = aura.value;
        path.step(r, p.getLocation());
        if (!path.valid(r, p) || path.points.stream().noneMatch(point ->
                point.toVector().subtract(path.points.getFirst().toVector()).setY(0).lengthSquared() >= .0025)
                || !r.consume(p, AURA, aura, () -> true)) return false;
        Set<UUID> seen = new HashSet<>(), paid = new HashSet<>();
        Map<UUID, Long> entered = new HashMap<>();
        r.window(p, TRAIL, 100, owner -> {
            if (!path.valid(r, owner)) return false;
            if (r.now() % 5 == 0) {
                for (int i = 1; i < path.points.size(); ++i)
                    Fx.line(path.points.get(i - 1), path.points.get(i), Particle.FLAME, .3);
            }
            Set<UUID> inside = new HashSet<>();
            for (Mob m : r.nearby(owner, path.points.getFirst(), 7)) {
                UUID id = m.getUniqueId();
                if (!r.active(owner, TRAIL)) return false;
                if (seen.size() >= 3 && !seen.contains(id) || !path.contains(r, m)) continue;
                inside.add(id);
                long since = entered.computeIfAbsent(id, k -> r.now());
                boolean first = seen.add(id);
                double amount = MageMath.trailDamage(first, r.now() - since, paid.contains(id));
                if (amount <= 0) continue;
                if (!first) paid.add(id);
                c.combat().hit(owner, m, amount, DamageKind.MAGIC);
            }
            entered.keySet().retainAll(inside);
            return true;
        }, null);
        return true;
    }

    private static String fireKey(LivingEntity mob) { return "fireball:burn:" + mob.getUniqueId(); }

    private static void forgetFire(SkillRuntime r, LivingEntity mob) {
        for (Player player : mob.getWorld().getPlayers()) r.remove(player, fireKey(mob));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void burn(EntityCombustEvent e) {
        if (e.getEntity() instanceof Mob mob) forgetFire(plugin.runtime(), mob);
    }

    static void ignite(SkillContext c, LivingEntity mob, int ticks, boolean fromBall) {
        var r = c.plugin().runtime();
        Player owner = c.player();
        int old = mob.getFireTicks();
        if (old >= ticks) return;
        forgetFire(r, mob);
        mob.setFireTicks(ticks);
        if (!fromBall || old > 0 || ticks <= 0 || !r.enemy(owner, mob)) return;
        boolean talented = c.plugin().stats().unlocked(c.profile(), TreeUnlock.DRAW_FLAME_RAIN);
        if (mob.getFireTicks() != ticks && !(talented && rainOnly(mob))) return;
        String key = fireKey(mob);
        var mark = r.mark(owner, key, mob, "boule_de_feu", ticks, new Ember(talented), () -> r.remove(owner, key + ":watch"));
        r.window(owner, key + ":watch", ticks, p -> {
            if (available(c, mob, mark)) return true;
            r.remove(p, key);
            return false;
        }, null);
    }

    private static boolean burning(LivingEntity mob, long remaining) {
        return mob.getFireTicks() > 0 && Math.abs(mob.getFireTicks() - remaining) <= 1;
    }

    private static final class Ember {
        final boolean talented;
        boolean extinguished;
        Ember(boolean talented) { this.talented = talented; }
    }

    private static boolean rainOnly(LivingEntity mob) {
        return mob.getFireTicks() <= 0 && !mob.isInWater() && mob.isInRain();
    }

    private static boolean available(SkillContext c, LivingEntity mob, SkillRuntime.Mark<Ember> mark) {
        Ember ember = mark.value;
        if (!ember.extinguished && burning(mob, mark.end - c.plugin().runtime().now())) return true;
        if (!ember.talented || mob.isInWater() || mob.getFireTicks() > 0
                || (!ember.extinguished && !rainOnly(mob))
                || !c.plugin().stats().unlocked(c.profile(), TreeUnlock.DRAW_FLAME_RAIN)) return false;
        // Rain can put the fire out once. Going under cover does not restart or extend its timer.
        ember.extinguished = true;
        return true;
    }

    private static boolean draw(SkillContext c) {
        var r = c.plugin().runtime();
        Player p = c.player();
        var target = r.aim(p, 12, e -> r.enemy(p, e));
        if (target == null) { c.noTarget(); return false; }
        String key = fireKey(target);
        var mark = r.mark(p, key, Ember.class);
        if (mark == null || !available(c, target, mark)) {
            c.plugin().messages().actionBar(p, "skill-no-ember");
            return false;
        }
        return r.consume(p, key, mark, () -> {
            int moved = 0;
            for (Mob mob : r.nearby(p, target.getLocation(), 2)) {
                if (target.equals(mob) || !r.ordinary(p, mob)) continue;
                Vector delta = mob.getLocation().subtract(target.getLocation()).toVector().setY(0);
                if (delta.lengthSquared() < 1e-6) continue;
                Location to = mob.getLocation().add(delta.normalize().multiply(2));
                if (r.land(mob, to, 2.001) && ++moved == 2) break;
            }
            if (moved == 0) return false;
            if (!mark.value.extinguished && r.active(p, key) && burning(target, mark.end - r.now())) target.setFireTicks(0);
            return true;
        });
    }

    private static String slowKey(LivingEntity mob) { return "nova:slow:" + mob.getUniqueId(); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void changed(EntityPotionEffectEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || event.getModifiedType() != PotionEffectType.SLOWNESS
                || event.getAction() == EntityPotionEffectEvent.Action.CHANGED && !event.isOverride()) return;
        for (Player owner : mob.getWorld().getPlayers()) {
            var lease = plugin.runtime().mark(owner, slowKey(mob), Transfer.class);
            if (lease != null) lease.value.replaced = true;
            plugin.runtime().remove(owner, slowKey(mob));
        }
    }

    private static final class Transfer { boolean replaced; }

    static void nova(SkillContext c, LivingEntity mob, PotionEffect effect, int freeze, boolean landed) {
        Player owner = c.player();
        var r = c.plugin().runtime();
        boolean fresh = !mob.hasPotionEffect(PotionEffectType.SLOWNESS);
        boolean applied = mob.addPotionEffect(effect);
        mob.setFreezeTicks(Math.max(mob.getFreezeTicks(), mob.getMaxFreezeTicks() + freeze));
        if (landed && r.enemy(owner, mob) && fresh && applied && effect.getDuration() > 0
                && effect.equals(mob.getPotionEffect(PotionEffectType.SLOWNESS))) {
            r.mark(owner, slowKey(mob), mob, "nova_de_givre", effect.getDuration(), effect, null);
        }
    }

    private static boolean shatter(SkillContext c) {
        var r = c.plugin().runtime();
        Player p = c.player();
        var target = r.aim(p, 12, mob -> r.enemy(p, mob));
        if (target == null) { c.noTarget(); return false; }
        String id = slowKey(target);
        var mark = r.mark(p, id, PotionEffect.class);
        var current = target.getPotionEffect(PotionEffectType.SLOWNESS);
        if (mark == null || current == null || mark.value.getAmplifier() != current.getAmplifier()) return false;
        var others = r.nearby(p, target.getLocation(), 4).stream().filter(m -> !m.equals(target)
                && r.visible(target.getEyeLocation(), m.getEyeLocation(), 7)).limit(2).toList();
        if (others.isEmpty() || !r.consume(p, id, mark, () -> {
            target.removePotionEffect(PotionEffectType.SLOWNESS);
            return !target.hasPotionEffect(PotionEffectType.SLOWNESS);
        })) return false;
        // Do not remove freeze from other sources. Suppress the caster's freeze-only
        // bonus on this target until thaw; fresh real slowness always counts.
        r.window(p, "shattered:" + target.getUniqueId(), 400, owner ->
                r.enemy(owner, target) && target.getFreezeTicks() > 0, null);
        for (Mob mob : others) {
            if (!r.enemy(p, mob) || !r.enemy(p, target) || mob.getLocation().distanceSquared(target.getLocation()) > 16
                    || !r.visible(target.getEyeLocation(), mob.getEyeLocation(), 7)) continue;
            double before = mob.getHealth();
            c.combat().hit(p, mob, c.d("damage", 7), DamageKind.MAGIC);
            if (r.ordinary(p, mob) && mob.getHealth() < before) {
                var old = r.mark(p, slowKey(mob), PotionEffect.class);
                if (old != null) r.consume(p, slowKey(mob), old, () -> {
                    mob.removePotionEffect(PotionEffectType.SLOWNESS);
                    return !mob.hasPotionEffect(PotionEffectType.SLOWNESS);
                });
                if (mob.hasPotionEffect(PotionEffectType.SLOWNESS)) continue;
                var slow = new PotionEffect(PotionEffectType.SLOWNESS, 40, current.getAmplifier(), false, true, true);
                if (mob.addPotionEffect(slow) && slow.equals(mob.getPotionEffect(PotionEffectType.SLOWNESS))) {
                    String slot = slowKey(mob);
                    Transfer transfer = new Transfer();
                    long expiry = r.now() + 40;
                    r.mark(p, slot, mob, "shatter_frost", 40, transfer, () -> {
                        if (transfer.replaced || r.now() >= expiry) return;
                        var left = mob.getPotionEffect(PotionEffectType.SLOWNESS);
                        if (mob.isValid() && left != null && left.getAmplifier() == slow.getAmplifier()
                                && left.getDuration() <= 40 && !r.active(p, slot)) mob.removePotionEffect(PotionEffectType.SLOWNESS);
                    });
                }
            }
        }
        return true;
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
