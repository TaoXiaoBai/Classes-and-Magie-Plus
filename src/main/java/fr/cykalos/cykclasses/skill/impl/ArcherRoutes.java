package fr.cykalos.cykclasses.skill.impl;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.service.CombatService;
import fr.cykalos.cykclasses.service.CombatService.DamageKind;
import fr.cykalos.cykclasses.skill.SkillContext;
import fr.cykalos.cykclasses.skill.SkillService;
import fr.cykalos.cykclasses.skill.runtime.LineCrossing;
import fr.cykalos.cykclasses.skill.runtime.SkillRuntime;
import fr.cykalos.cykclasses.util.Fx;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static fr.cykalos.cykclasses.skill.impl.ArcherMath.ticks;

public final class ArcherRoutes implements Listener {
    private static final String TRAP = "piege_a_loup", MARK = "marque_du_chasseur", NET = "reel_net";
    private static final String TRAIL = "trail_snare", RAIN = "pluie_de_fleches", SHIFT = "wind_shift";
    private static final String HOLD = "hold_volley", PIN = "pinning_line";
    private final CykClasses plugin;
    private ArcherRoutes(CykClasses plugin) { this.plugin = plugin; }

    public static void register(SkillService s, CykClasses plugin) {
        s.register("MOVE_TRAP", ArcherRoutes::moveTrap);
        s.register("TRAIL_SNARE", ArcherRoutes::trail);
        s.register("REEL_NET", ArcherRoutes::net);
        s.register("WIND_SHIFT", ArcherRoutes::shift);
        s.register("HOLD_VOLLEY", ArcherRoutes::hold);
        s.register("PINNING_LINE", ArcherRoutes::pin);
        plugin.getServer().getScheduler().runTask(plugin, () ->
                plugin.getServer().getPluginManager().registerEvents(new ArcherRoutes(plugin), plugin));
    }

    private static final class Rain {
        final ArcherMath.Waves waves;
        final Set<UUID> stopped = new HashSet<>();
        Vector forward, right;
        LineCrossing line;
        int lineEnd;
        Location center, booked;
        boolean modified;
        Rain(Location center, boolean hold) {
            this.center = center;
            waves = new ArcherMath.Waves(hold);
        }
    }

    private static boolean clearColumn(SkillRuntime r, Player p, Location center) {
        return r.visible(p.getEyeLocation(), center, 30.1)
                && r.visible(center, center.clone().add(0, 12, 0), 12.001);
    }

    private static boolean shift(SkillContext c) {
        Player p = c.player();
        var r = c.plugin().runtime();
        Location dest = ground(c, 30);
        if (dest == null || !clearColumn(r, p, dest) || r.active(p, HOLD) || r.active(p, SHIFT)) return false;
        var current = r.mark(p, RAIN, Rain.class);
        if (current == null) r.put(p, SHIFT, dest, ticks(3), null);
        else {
            Rain rain = current.value;
            if (!canShift(r, rain.center, dest) || !rain.waves.shift()) return false;
            rain.center = dest;
            rain.modified = true;
            rain.line = null;
        }
        Fx.dustCircle(dest, .8, Color.AQUA, 12);
        return true;
    }

    private static boolean canShift(SkillRuntime r, Location start, Location dest) {
        return r.visible(start, dest, 6) && start.distanceSquared(dest) > .01;
    }

    private static boolean hold(SkillContext c) {
        var r = c.plugin().runtime();
        Player p = c.player();
        if (r.active(p, SHIFT) || r.active(p, HOLD) || r.active(p, RAIN)) return false;
        r.put(p, HOLD, p.getLocation(), ticks(10), null);
        return true;
    }

    private static boolean pin(SkillContext c) {
        var r = c.plugin().runtime();
        Player p = c.player();
        if (r.active(p, PIN) || r.active(p, RAIN)) return false;
        r.put(p, PIN, p.getLocation(), ticks(10), null);
        return true;
    }

    static boolean rain(SkillContext c) {
        Player p = c.player();
        var r = c.plugin().runtime();
        boolean hold = r.active(p, HOLD);
        boolean modified = hold || r.active(p, PIN) || r.active(p, SHIFT);
        Location center = modified ? ground(c, c.d("range", 30)) : c.combat().targetLocation(p, c.d("range", 30));
        if (center == null || !clearColumn(r, p, center)) return false;
        Rain rain = new Rain(center, hold);
        rain.modified = modified;
        rain.booked = r.point(p, SHIFT);
        if (rain.booked != null) {
            if (!canShift(r, center, rain.booked) || !clearColumn(r, p, rain.booked) || !rain.waves.shift()) return false;
            r.remove(p, SHIFT);
        }
        r.remove(p, HOLD);
        if (r.active(p, PIN)) {
            r.remove(p, PIN);
            Location face = p.getLocation();
            face.setPitch(0);
            rain.forward = face.getDirection();
            rain.right = rain.forward.clone().rotateAroundY(-Math.PI / 2);
        }
        var lease = r.mark(p, RAIN, p, RAIN, 110, rain, () -> r.cancelPhase(p, HOLD));
        double area = c.d("area", 4), base = ArcherMath.arrowBase(c.d("damage", 3));
        if (rain.forward == null) Fx.dustCircle(center.clone().add(0, .2, 0), area, Color.fromRGB(200, 200, 200), 40);
        r.window(p, RAIN + ":waves", 110, owner -> {
            if (r.mark(p, RAIN, Rain.class) != lease) return false;
            int age = (int) (r.now() - lease.start);
            if (hold && age == ArcherMath.HOLD_AT) {
                c.sound("item.crossbow.loading_end", .8f, 1);
                r.phase(p, HOLD, ticks(3), user -> r.mark(user, RAIN, Rain.class) == lease
                        && clearColumn(r, user, rain.center) && rain.waves.release((int) (r.now() - lease.start)));
            }
            int wave = rain.waves.take(age);
            if (hold && age >= ArcherMath.HOLD_END && rain.waves.remaining() == 12) {
                r.remove(p, RAIN);
                return false;
            }
            if (wave == 2 && rain.booked != null) {
                if (!canShift(r, rain.center, rain.booked)) { r.remove(p, RAIN); return false; }
                rain.center = rain.booked;
            }
            if (rain.modified && !clearColumn(r, owner, rain.center)) { r.remove(p, RAIN); return false; }
            if (wave >= 0) {
                if (rain.forward != null) {
                    Location a = rowPoint(rain, wave, -3).add(0, .25, 0);
                    Location b = rowPoint(rain, wave, 3).add(0, .25, 0);
                    if (!r.visible(a, b, 6.001) || !r.visible(owner.getEyeLocation(), a, 35)
                            || !r.visible(owner.getEyeLocation(), b, 35)) { r.remove(p, RAIN); return false; }
                    rain.line = new LineCrossing(a, b);
                    rain.lineEnd = age + 8;
                    Fx.dustLine(a, b, Color.AQUA, .25);
                }
                for (int i = 0; i < 6 && r.mark(p, RAIN, Rain.class) == lease; i++) {
                    Location at = landing(rain, wave, i, area);
                    if (rain.modified ? r.visible(rain.center, at, 6) && clearColumn(r, owner, at)
                            : r.sameRoom(owner.getLocation(), at) && r.sameRoom(at, at.clone().add(0, 12, 0))) {
                        shoot(r, owner, at, base, rain.modified);
                    }
                }
                c.sound(rain.center, "entity.arrow.shoot", 1, .6f);
            }
            if (rain.line != null && age < rain.lineEnd && rain.stopped.size() < 3) {
                if (!rain.line.sample(r, p, mob -> {
                    if (rain.stopped.size() < 3 && controllable(c, mob) && rain.stopped.add(mob.getUniqueId())) {
                        r.stop(p, mob, ticks(.8));
                    }
                    return false;
                })) rain.line = null;
            }
            if (rain.waves.remaining() > 0 || age < rain.lineEnd) return true;
            r.remove(p, RAIN);
            return false;
        }, null);
        return true;
    }

    private static Location rowPoint(Rain rain, int wave, double offset) {
        return rain.center.clone().add(rain.forward.clone().multiply(ArcherMath.row(wave)))
                .add(rain.right.clone().multiply(offset));
    }

    private static Location landing(Rain rain, int wave, int slot, double area) {
        if (rain.forward != null) return rowPoint(rain, wave, ArcherMath.offset(slot));
        var random = ThreadLocalRandom.current();
        return rain.center.clone().add(ArcherMath.spread(area, random.nextDouble()), 0, ArcherMath.spread(area, random.nextDouble()));
    }

    private static final String TAG = "cam_route_rain";
    private static void shoot(SkillRuntime r, Player p, Location at, double base, boolean modified) {
        Arrow arrow = at.getWorld().spawnArrow(at.clone().add(0, 12, 0), new Vector(0, -1, 0), 2.5f, 0f);
        arrow.setShooter(p);
        arrow.setDamage(base);
        arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        arrow.setPersistent(false);
        arrow.addScoreboardTag(TAG);
        if (modified) arrow.addScoreboardTag("cam_route_modified");
        r.put(p, TAG + arrow.getUniqueId(), at, 60, arrow::remove);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void rainHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Arrow arrow) || !arrow.getScoreboardTags().contains(TAG)) return;
        var r = plugin.runtime();
        if (!(arrow.getShooter() instanceof Player owner) || !r.active(owner, TAG + arrow.getUniqueId())
                || !r.sameRoom(owner.getLocation(), event.getEntity().getLocation())
                || !plugin.combat().sameTrial(owner, event.getEntity())
                || arrow.getScoreboardTags().contains("cam_route_modified") && (!r.enemy(owner, event.getEntity())
                || !r.visible(owner.getEyeLocation(), event.getEntity().getLocation().add(0, .25, 0), 35))) {
            event.setCancelled(true);
            arrow.remove();
        }
    }

    private static Location ground(SkillContext c, double range) {
        Player p = c.player();
        Location eye = p.getEyeLocation();
        var hit = p.getWorld().rayTraceBlocks(eye, eye.getDirection(), range, FluidCollisionMode.NEVER, false);
        if (hit == null || hit.getHitBlockFace() != BlockFace.UP || hit.getHitBlock() == null
                || !hit.getHitBlock().getType().isSolid()) return null;
        Location at = hit.getHitPosition().toLocation(p.getWorld()).add(0, .1, 0);
        return c.plugin().runtime().visible(eye, at, range + .1) ? at : null;
    }

    private static final class Trap {
        Location at;
        boolean moved;
        final double damage, radius;
        final int root;
        Trap(SkillContext c) {
            at = c.player().getLocation().getBlock().getLocation().add(.5, .1, .5);
            damage = c.d("damage", 6);
            radius = c.d("radius", 1.5);
            root = ticks(c.d("root-seconds", 3));
        }
    }

    static boolean trap(SkillContext c) {
        Player p = c.player();
        var r = c.plugin().runtime();
        // First legacy scan at 10, then every five ticks, 120 scans for 30s (last at 605).
        int duration = ArcherMath.trapEnd(c.d("lifetime", 30));
        Trap trap = new Trap(c);
        var lease = r.mark(p, TRAP, p, TRAP, duration, trap, () -> r.remove(p, TRAIL));
        r.window(p, TRAP + ":watch", duration, owner -> {
            if (r.mark(owner, TRAP, Trap.class) != lease) return false;
            long age = r.now() - lease.start;
            if (age < 10 || age % 5 != 0) return true;
            Fx.dustCircle(trap.at, trap.radius * .6, Color.fromRGB(90, 90, 90), 10);
            if (!trap.moved) {
                for (LivingEntity target : c.combat().enemiesAround(owner, trap.at, trap.radius)) {
                    if (!r.sameRoom(trap.at, target.getLocation())) continue;
                    if (legacyTrigger(c, lease, target)) return false;
                }
                return true;
            }
            for (Mob mob : r.nearby(owner, trap.at, trap.radius)) {
                if (trigger(c, lease, mob, false)) return false;
            }
            return true;
        }, null);
        c.sound("block.chain.place", 1, .8f);
        return true;
    }

    private static boolean legacyTrigger(SkillContext c, SkillRuntime.Mark<Trap> lease, LivingEntity target) {
        var r = c.plugin().runtime();
        Player p = c.player();
        Trap trap = lease.value;
        return r.consume(p, TRAP, lease, () -> {
            Hunt marked = hunt(c);
            double before = target.getHealth() + target.getAbsorptionAmount();
            c.combat().damage(p, target, trap.damage, DamageKind.RANGED);
            if (!r.active(p, TRAP)) return true;
            if (marked != null && marked.target.equals(target) && hunt(c) == marked
                    && target.getHealth() + target.getAbsorptionAmount() < before) {
                r.mark(p, NET, target, TRAP, ticks(4), new Catch(marked, trap.at.clone()), null);
            }
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, trap.root, 9, false, true, true));
            target.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, trap.root, 128, false, false, false));
            Fx.particle(target.getLocation(), Particle.CRIT, 20, .4, .1);
            c.sound(trap.at, "block.anvil.land", .8f, 1.6f);
            return true;
        });
    }

    private static boolean trigger(SkillContext c, SkillRuntime.Mark<Trap> lease, Mob mob, boolean remote) {
        var r = c.plugin().runtime();
        Player p = c.player();
        Trap trap = lease.value;
        if (!r.enemy(p, mob) || !r.visible(p.getEyeLocation(), mob.getEyeLocation(), 32)) return false;
        return r.consume(p, TRAP, lease, () -> {
            Hunt marked = remote ? null : hunt(c);
            double before = mob.getHealth() + mob.getAbsorptionAmount();
            c.combat().hit(p, mob, trap.damage, DamageKind.RANGED);
            if (!r.active(p, TRAP) || !r.enemy(p, mob) || mob.getHealth() + mob.getAbsorptionAmount() >= before) return true;
            if (marked != null && marked.target.equals(mob) && hunt(c) == marked) {
                r.mark(p, NET, mob, TRAP, ticks(4), new Catch(marked, trap.at.clone()), null);
            }
            if (r.ordinary(p, mob)) {
                if (remote) {
                    if (controllable(c, mob)) r.stop(p, mob, Math.min(40, trap.root));
                }
                else {
                    effect(c, mob, new PotionEffect(PotionEffectType.SLOWNESS, trap.root, 9, false, true, true));
                    effect(c, mob, new PotionEffect(PotionEffectType.JUMP_BOOST, trap.root, 128, false, false, false));
                }
            }
            c.sound(trap.at, "block.anvil.land", .8f, 1.6f);
            return true;
        });
    }

    private static boolean moveTrap(SkillContext c) {
        Player p = c.player();
        var r = c.plugin().runtime();
        var lease = r.mark(p, TRAP, Trap.class);
        Location dest = ground(c, 10);
        if (lease == null || dest == null || !r.visible(lease.value.at, dest, 40)
                || lease.value.at.distanceSquared(dest) < .01) return false;
        r.remove(p, TRAIL);
        lease.value.at = dest;
        lease.value.moved = true;
        Fx.dustCircle(dest, .9, Color.GRAY, 10);
        return true;
    }

    private record Catch(Hunt hunt, Location at) {}
    private static boolean net(SkillContext c) {
        Player p = c.player();
        var r = c.plugin().runtime();
        var lease = r.mark(p, NET, Catch.class);
        Hunt hunt = hunt(c);
        if (hunt == null || lease == null || hunt != lease.value.hunt
                || !r.visible(p.getEyeLocation(), hunt.target.getEyeLocation(), 30)
                || !r.visible(lease.value.at, hunt.target.getEyeLocation(), 8)) return false;
        return r.consume(p, NET, lease, () -> {
            if (!c.combat().unmark(hunt.target, hunt.mark)) return false;
            r.remove(p, MARK);
            Location center = hunt.target.getLocation();
            c.combat().hit(p, hunt.target, c.d("damage", 9), DamageKind.RANGED);
            int pulled = 0;
            for (Mob other : r.nearby(p, center, 3)) {
                if (!r.active(p, NET) || pulled == 2) break;
                if (other.equals(hunt.target) || !r.ordinary(p, other)
                        || !r.visible(p.getEyeLocation(), other.getEyeLocation(), 33)) continue;
                Location from = other.getLocation();
                Vector delta = lease.value.at.toVector().subtract(from.toVector()).setY(0);
                double distance = ArcherMath.pull(delta.length());
                if (distance > .01 && r.land(other, from.clone().add(delta.normalize().multiply(distance)), 2.001)) pulled++;
            }
            return true;
        });
    }

    private static boolean controllable(SkillContext c, Mob mob) {
        return c.plugin().runtime().ordinary(c.player(), mob)
                && c.plugin().runtime().nativeMob(mob);
    }

    private static String effectKey(Mob mob, PotionEffectType type) {
        return "archer:" + mob.getUniqueId() + ":" + type;
    }

    private static final class Ownership { boolean valid = true; }

    private static void effect(SkillContext c, Mob mob, PotionEffect effect) {
        var r = c.plugin().runtime();
        var type = effect.getType();
        if (mob.hasPotionEffect(type)) return; // Do not take ownership of another caster's potion.
        if (!mob.addPotionEffect(effect) || !effect.equals(mob.getPotionEffect(type))) return;
        Ownership own = new Ownership();
        r.mark(c.player(), effectKey(mob, type), mob, c.def().id, effect.getDuration() + 1, own, () -> {
            if (own.valid && mob.isValid() && mob.hasPotionEffect(type)) mob.removePotionEffect(type);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void replaced(EntityPotionEffectEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || event.getOldEffect() == null) return;
        if (event.getAction() == EntityPotionEffectEvent.Action.CHANGED && !event.isOverride()) return;
        var type = event.getModifiedType();
        if (type != PotionEffectType.GLOWING && type != PotionEffectType.SLOWNESS && type != PotionEffectType.JUMP_BOOST) return;
        String key = effectKey(mob, type);
        for (Player p : mob.getWorld().getPlayers()) {
            var lease = plugin.runtime().mark(p, key, Ownership.class);
            if (lease != null) lease.value.valid = false;
        }
    }

    private record Hunt(Mob target, CombatService.Mark mark) {}
    static void track(SkillContext c, LivingEntity target, double seconds) {
        Player p = c.player();
        var r = c.plugin().runtime();
        var glow = new PotionEffect(PotionEffectType.GLOWING, ticks(seconds), 0, false, false, false);
        if (!(target instanceof Mob mob) || !r.enemy(p, mob)) { target.addPotionEffect(glow); return; }
        var mark = c.combat().markOf(target);
        r.remove(p, MARK);
        if (mob.hasPotionEffect(PotionEffectType.GLOWING)) mob.addPotionEffect(glow);
        else effect(c, mob, glow);
        if (mark != null) r.mark(p, MARK, mob, MARK, ticks(seconds), new Hunt(mob, mark), () -> {
            c.combat().unmark(mob, mark);
            r.remove(p, effectKey(mob, PotionEffectType.GLOWING));
        });
    }

    private static Hunt hunt(SkillContext c) {
        var r = c.plugin().runtime();
        var lease = r.mark(c.player(), MARK, Hunt.class);
        if (lease == null || !r.enemy(c.player(), lease.value.target)
                || c.combat().markOf(lease.value.target) != lease.value.mark) return null;
        return lease.value;
    }

    private static boolean trail(SkillContext c) {
        Player p = c.player();
        var r = c.plugin().runtime();
        var lease = r.mark(p, TRAP, Trap.class);
        Hunt hunt = hunt(c);
        if (lease == null || hunt == null) return false;
        Location start = lease.value.at.clone().add(0, .25, 0);
        Location end = hunt.target.getLocation().add(0, .35, 0);
        if (!r.visible(start, end, 6) || start.distanceSquared(end) < 1e-6
                || !r.visible(p.getEyeLocation(), start, 32) || !r.visible(p.getEyeLocation(), end, 32)) return false;
        LineCrossing[] wire = {new LineCrossing(start, end)};
        r.window(p, TRAIL, ticks(4), owner -> {
            if (r.mark(owner, TRAP, Trap.class) != lease || hunt(c) != hunt) return false;
            Location next = hunt.target.getLocation().add(0, .35, 0);
            wire[0] = wire[0].follow(r, next);
            if (wire[0] == null || !r.visible(owner.getEyeLocation(), next, 32)
                    || !r.visible(owner.getEyeLocation(), start, 32)) return false;
            if (r.now() % 4 == 0) Fx.dustLine(start, next, Color.ORANGE, .3);
            return wire[0].sample(r, owner, mob -> !mob.equals(hunt.target) && r.ordinary(owner, mob)
                    && r.now() - lease.start >= 10 && trigger(c, lease, mob, true));
        }, null);
        return true;
    }
}
