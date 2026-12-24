package fr.cykalos.cykclasses.skill.impl;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.service.CombatService.DamageKind;
import fr.cykalos.cykclasses.skill.SkillContext;
import fr.cykalos.cykclasses.skill.SkillService;
import fr.cykalos.cykclasses.skill.runtime.SkillRuntime;
import fr.cykalos.cykclasses.skill.runtime.LineCrossing;
import fr.cykalos.cykclasses.util.Fx;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Mob;
import org.bukkit.entity.LivingEntity;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Comparator;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.UUID;

/** Runtime leases own all state; holder index only routes a melee event to a single seal. */
public final class ClericRoutes implements Listener {
    private static final String SEAL = "prayer_seal";
    private final CykClasses plugin;
    private final Map<UUID, Player> holders = new HashMap<>();

    private ClericRoutes(CykClasses plugin) { this.plugin = plugin; }

    public static void register(SkillService s, CykClasses plugin) {
        ClericRoutes routes = new ClericRoutes(plugin);
        plugin.getServer().getScheduler().runTask(plugin, () ->
                plugin.getServer().getPluginManager().registerEvents(routes, plugin));
        s.register("PRAYER_SEAL", routes::seal);
        s.register("ABSOLUTION", ClericRoutes::absolve);
        s.register("DAWN_PRAYER", ClericRoutes::dawn);
        s.register("SEED_DROP", ClericRoutes::seed);
        s.register("SPROUT_STEP", ClericRoutes::sprout);
        s.register("BRANCH_WALL", ClericRoutes::wall);
    }

    private static boolean wall(SkillContext c) {
        var r = c.plugin().runtime();
        Player p = c.player();
        var roots = r.mark(p, ROOT, Roots.class);
        if (roots == null || !roots.value.routeEligible) return false;
        Location center = roots.value.origin.clone().add(0, .35, 0);
        Location facing = p.getLocation();
        facing.setPitch(0);
        var side = facing.getDirection().rotateAroundY(Math.PI / 2).multiply(2.5);
        Location a = center.clone().subtract(side), b = center.clone().add(side);
        if (!r.visible(p.getEyeLocation(), center, 10) || !r.visible(a, b, 5.00001)
                || !finish(c.plugin(), p, roots)) return false;
        LineCrossing line = new LineCrossing(a, b);
        Set<UUID> caught = new HashSet<>();
        r.window(p, "branch_wall", ClericMath.ticks(4), owner -> {
            if (r.now() % 5 == 0) Fx.dustLine(a, b, Color.GREEN, .25);
            return line.sample(r, owner, m -> {
                if (roots.value.original.contains(m.getUniqueId()) || caught.contains(m.getUniqueId())
                        || !r.ordinary(owner, m) || !r.nativeMob(m)
                        || !r.stop(owner, m, ClericMath.ticks(1.5))) return false;
                caught.add(m.getUniqueId());
                return caught.size() == 2;
            });
        }, null);
        return true;
    }

    private static boolean sprout(SkillContext c) {
        var r = c.plugin().runtime();
        Player p = c.player();
        var seed = r.mark(p, SEED, Location.class);
        if (seed == null || !r.visible(p.getEyeLocation(), seed.value.clone().add(0, .2, 0), 10)) return false;
        return r.consume(p, SEED, seed, () -> {
            int moved = 0;
            for (Mob m : r.nearby(p, seed.value, 3)) {
                if (!r.ordinary(p, m)) continue;
                Location from = m.getLocation();
                var delta = seed.value.toVector().subtract(from.toVector()).setY(0);
                double length = ClericMath.pull(delta.length());
                if (length < .01) continue;
                Location to = from.clone().add(delta.normalize().multiply(length));
                if (!r.land(m, to, 2.00001)) continue;
                Fx.dustLine(from, to, Color.GREEN, .2);
                if (++moved == 2 || !r.active(p, SEED)) break;
            }
            return moved > 0;
        });
    }

    private static final String ROOT = "racines", SEED = "seed_drop";
    private static final class Roots {
        final Location origin;
        final Set<UUID> original = new HashSet<>();
        final Map<LivingEntity, Set<PotionEffectType>> owned = new HashMap<>();
        boolean seeded, routeEligible;

        Roots(Location origin) { this.origin = origin; }

        void bind(LivingEntity mob, PotionEffectType type, int duration, int strength, boolean particles) {
            // Let vanilla merge/replace existing effects, but never purge a pre-existing stack on early release.
            boolean fresh = !mob.hasPotionEffect(type);
            if (mob.addPotionEffect(new PotionEffect(type, duration, strength, false, particles, particles)) && fresh) {
                owned.computeIfAbsent(mob, ignored -> new HashSet<>()).add(type);
            }
        }

        void release(LivingEntity mob) {
            var effects = owned.remove(mob);
            if (effects != null && mob.isValid()) effects.forEach(mob::removePotionEffect);
        }
    }

    // Never dispel another caster's replacement on an early break, even at the same amplifier.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void replaced(EntityPotionEffectEvent e) {
        LivingEntity mob = e.getEntity();
        if (e.getOldEffect() == null
                || e.getModifiedType() != PotionEffectType.SLOWNESS && e.getModifiedType() != PotionEffectType.JUMP_BOOST
                || e.getAction() == EntityPotionEffectEvent.Action.CHANGED && !e.isOverride()) return;
        for (Player p : mob.getWorld().getPlayers()) {
            var mark = plugin.runtime().mark(p, ROOT, Roots.class);
            if (mark == null) continue;
            var effects = mark.value.owned.get(mob);
            if (effects != null) effects.remove(e.getModifiedType());
        }
    }

    static void roots(SkillContext c, List<LivingEntity> targets, int duration, double dps) {
        var r = c.plugin().runtime();
        Player p = c.player();
        Roots roots = new Roots(p.getLocation());
        var mark = r.mark(p, ROOT, p, ROOT, duration + 1, roots, () -> {
            r.remove(p, ROOT + ":ticks");
            List.copyOf(roots.owned.keySet()).forEach(roots::release);
        });
        for (LivingEntity m : targets) {
            roots.original.add(m.getUniqueId());
            if (r.ordinary(p, m) && r.visible(p.getEyeLocation(), m.getEyeLocation(), 12)) roots.routeEligible = true;
            roots.bind(m, PotionEffectType.SLOWNESS, duration, 9, true);
            roots.bind(m, PotionEffectType.JUMP_BOOST, duration, 128, false);
        }
        r.window(p, ROOT + ":ticks", duration, owner -> {
            long elapsed = r.now() - mark.start;
            if (elapsed % 10 != 1) return true;
            for (LivingEntity m : targets) {
                if (r.mark(owner, ROOT, Roots.class) != mark) return false;
                if (!m.isValid() || !r.sameRoom(roots.origin, m.getLocation()) || !c.combat().sameTrial(owner, m)) {
                    roots.release(m);
                    continue;
                }
                Fx.dust(m.getLocation().add(0, .4, 0), Color.fromRGB(70, 120, 30), 1.4f, 10, .4);
                if (ClericMath.damageTick(elapsed, duration)) c.combat().damage(owner, m, dps, DamageKind.MAGIC);
            }
            return true;
        }, () -> finish(c.plugin(), p, mark));
    }

    private static boolean seed(SkillContext c) {
        var roots = c.plugin().runtime().mark(c.player(), ROOT, Roots.class);
        if (roots == null || !roots.value.routeEligible || roots.value.seeded) return false;
        roots.value.seeded = true;
        c.sound("block.grass.place", 1, 1.3f);
        return true;
    }

    private static boolean finish(CykClasses plugin, Player p, SkillRuntime.Mark<Roots> mark) {
        var r = plugin.runtime();
        if (!r.consume(p, ROOT, mark, () -> true)) return false;
        if (mark.value.seeded && r.sameRoom(p.getLocation(), mark.value.origin)) {
            Location at = mark.value.origin;
            int life = ClericMath.ticks(6);
            var seed = r.mark(p, SEED, p, SEED, life, at, () -> r.remove(p, SEED + ":ticks"));
            r.window(p, SEED + ":ticks", life, owner -> {
                if (r.mark(owner, SEED, Location.class) != seed) return false;
                if (!r.sameRoom(owner.getLocation(), at) || !at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
                    r.remove(owner, SEED);
                    return false;
                }
                if (r.now() % 5 == 0) Fx.dustCircle(at.clone().add(0, .15, 0), .8, Color.GREEN, 10);
                var ally = at.getNearbyLivingEntities(1).stream().filter(Player.class::isInstance).map(Player.class::cast)
                        .filter(q -> r.ally(owner, q) && injured(q) && q.getLocation().distanceSquared(at) <= 1
                                && r.visible(at.clone().add(0, .2, 0), q.getEyeLocation(), 3))
                        .min(Comparator.comparingDouble(q -> q.getLocation().distanceSquared(at)));
                if (ally.isEmpty()) return true;
                return !r.consume(owner, SEED, seed, () -> {
                    plugin.combat().heal(owner, ally.get(), 5);
                    return true;
                });
            }, null);
        }
        return true;
    }

    private static boolean dawn(SkillContext c) {
        var r = c.plugin().runtime();
        if (r.active(c.player(), "overflow")) return false;
        r.window(c.player(), "dawn_prayer", ClericMath.ticks(5), null, null);
        c.sound("block.beacon.power_select", 1, 1.6f);
        return true;
    }

    private static double deficit(Player q) {
        var max = q.getAttribute(Attribute.MAX_HEALTH);
        return max == null ? 0 : ClericMath.deficit(q.getHealth(), max.getValue());
    }

    private static boolean injured(Player q) {
        var max = q.getAttribute(Attribute.MAX_HEALTH);
        return max != null && ClericMath.injured(q.getHealth(), max.getValue());
    }

    static void relay(SkillContext c, Player first, double left) {
        Player p = c.player();
        var r = c.plugin().runtime();
        var recipients = first.getLocation().getNearbyLivingEntities(6).stream()
                .filter(Player.class::isInstance).map(Player.class::cast)
                .filter(q -> !q.equals(first) && r.ally(p, q) && injured(q)
                        && q.getLocation().distanceSquared(first.getLocation()) <= 36
                        && r.visible(first.getEyeLocation(), q.getEyeLocation(), 7))
                .sorted(Comparator.comparingDouble(ClericRoutes::deficit).reversed().thenComparing(Player::getUniqueId))
                .limit(2).toList();
        for (Player q : recipients) {
            if (left <= 0) break;
            double before = q.getHealth();
            c.combat().healExact(p, q, left);
            left = ClericMath.remaining(left, before, q.getHealth());
            Fx.dustLine(first.getEyeLocation(), q.getEyeLocation(), Color.YELLOW, .3);
        }
    }

    private static boolean absolve(SkillContext c) {
        Player p = c.player();
        var r = c.plugin().runtime();
        var mark = r.mark(p, SEAL, Player.class);
        if (mark == null || !linked(r, p, mark.value)) return false;
        return r.consume(p, SEAL, mark, () -> {
            Player q = mark.value;
            if (q.getFireTicks() > 0) {
                q.setFireTicks(0);
                return q.getFireTicks() <= 0;
            }
            if (!q.hasPotionEffect(PotionEffectType.POISON)) return false;
            q.removePotionEffect(PotionEffectType.POISON);
            return !q.hasPotionEffect(PotionEffectType.POISON);
        });
    }

    private static boolean linked(SkillRuntime r, Player p, Player q) {
        return r.ally(p, q) && p.getLocation().distanceSquared(q.getLocation()) <= 100
                && r.visible(p.getEyeLocation(), q.getEyeLocation(), 11);
    }

    private boolean seal(SkillContext c) {
        Player p = c.player();
        var r = plugin.runtime();
        var aimed = r.aim(p, 10, e -> r.ally(p, e));
        Player q = aimed instanceof Player ally ? ally : p;
        UUID id = q.getUniqueId();
        if (!linked(r, p, q) || holders.containsKey(id) || r.active(p, SEAL)) return false;
        r.mark(p, SEAL, q, SEAL, ClericMath.ticks(8), q, () -> holders.remove(id, p));
        holders.put(id, p);
        Fx.dust(q.getEyeLocation(), Color.YELLOW, 1, 10, .35);
        return true;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void melee(EntityDamageByEntityEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK || event.getFinalDamage() <= 0
                || !(event.getDamager() instanceof Player q)) return;
        Player p = holders.get(q.getUniqueId());
        if (p == null || plugin.combat().isDealingSkillDamage(q.getUniqueId())) return;
        var r = plugin.runtime();
        var mark = r.mark(p, SEAL, Player.class);
        if (mark == null || !mark.value.equals(q) || !linked(r, p, q) || !r.enemy(q, event.getEntity())
                || !r.enemy(p, event.getEntity()) || !q.hasLineOfSight(event.getEntity())) return;
        r.consume(p, SEAL, mark, () -> {
            plugin.combat().heal(p, q, 4);
            return true;
        });
    }
}
