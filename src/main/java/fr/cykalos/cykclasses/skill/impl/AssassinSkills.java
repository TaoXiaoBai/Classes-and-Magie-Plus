package fr.cykalos.cykclasses.skill.impl;

import fr.cykalos.cykclasses.service.CombatService.DamageKind;
import fr.cykalos.cykclasses.service.CombatService.Status;
import fr.cykalos.cykclasses.skill.SkillContext;
import fr.cykalos.cykclasses.skill.SkillService;
import fr.cykalos.cykclasses.util.Fx;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Assassin, Shadow, Duelist.
 */
public final class AssassinSkills {

    private static final String AFTERIMAGE = "afterimage";
    private static final Color SHADOW = Color.fromRGB(156, 108, 225);

    private AssassinSkills() {
    }

    public static void register(SkillService s) {
        s.register("SHADOW_STEP", AssassinSkills::shadowStep);
        s.register("AFTERIMAGE", AssassinSkills::afterimage);
        s.register("TRIPWIRE", AssassinSkills::tripwire);
        s.register("VANISH", AssassinSkills::vanish);
        s.register("POISON_BLADE", AssassinSkills::poisonBlade);
        s.register("SHADOW_VEIL", AssassinSkills::shadowVeil);
        s.register("EXECUTION", AssassinSkills::execution);
        s.register("PARRY", AssassinSkills::parry);
        s.register("LUNGE", AssassinSkills::lunge);
    }

    private static boolean afterimage(SkillContext c) {
        Player p = c.player();
        var runtime = c.plugin().runtime();
        int ticks = (int) (c.d("duration", 4) * 20);
        double range = c.d("range", 6);
        Location origin = p.getLocation();
        if (ticks <= 0 || !(range > 0) || !runtime.canLand(p, origin, 0)) return false;
        runtime.put(p, AFTERIMAGE, origin, ticks, null);
        runtime.phase(p, c.def().id, ticks, owner -> {
            Location mark = runtime.point(owner, AFTERIMAGE);
            Location from = owner.getLocation();
            if (mark == null || !runtime.land(owner, mark, range)) return false;
            runtime.remove(owner, AFTERIMAGE);
            runtime.remove(owner, "afterimage:glow");
            owner.setFallDistance(0);
            Fx.particle(from.add(0, 0.8, 0), Particle.SMOKE, 8, 0.2, 0.02);
            Fx.dustCircle(mark.add(0, 0.15, 0), 0.45, SHADOW, 10);
            c.sound("entity.enderman.teleport", 0.55f, 1.4f);
            return true;
        });
        runtime.window(p, "afterimage:glow", ticks, owner -> {
            Location mark = runtime.point(owner, AFTERIMAGE);
            if (mark == null) return false;
            if (owner.getTicksLived() % 8 == 0 && runtime.visible(owner.getEyeLocation(), mark.add(0, 0.15, 0), range + 2)) {
                Fx.dustCircle(mark, 0.35, SHADOW, 7);
            }
            return true;
        }, null);
        Fx.dustCircle(origin.add(0, 0.15, 0), 0.35, SHADOW, 10);
        c.sound("entity.illusioner.mirror_move", 0.55f, 1.45f);
        return true;
    }

    private static boolean tripwire(SkillContext c) {
        Player p = c.player();
        var runtime = c.plugin().runtime();
        double length = c.d("length", 3), retreat = c.d("retreat", 2);
        int ticks = (int) (c.d("duration", 4) * 20), stop = (int) (c.d("stop-seconds", 1) * 20);
        if (!(length > 0 && length <= 128) || ticks <= 0 || stop <= 0) return false;
        Location origin = p.getLocation();
        Location mark = runtime.point(p, AFTERIMAGE);
        Location start = origin.clone().add(0, 0.25, 0);
        Location end;
        if (mark != null || runtime.hasPhase(p, AFTERIMAGE)) {
            // The shared movement cooldown waiver must never turn into a free retreat.
            var image = c.plugin().skills().find(c.profile(), AFTERIMAGE);
            if (mark == null || image == null || !runtime.canLand(p, mark, image.d("range", 6))) return false;
            Vector route = mark.toVector().subtract(origin.toVector());
            if (route.lengthSquared() < 1e-6) return false;
            if (route.lengthSquared() > length * length) route.normalize().multiply(length);
            end = start.clone().add(route);
            if (!runtime.visible(start, end, length + 1e-6)) return false;
        } else {
            if (!(retreat > 0)) return false;
            Vector forward = origin.getDirection().setY(0).normalize();
            Vector side = new Vector(-forward.getZ(), 0, forward.getX()).multiply(length / 2);
            end = start.clone().add(side);
            start.subtract(side);
            if (!runtime.visible(start, end, length + 1e-6)
                    || !runtime.land(p, origin.clone().subtract(forward.multiply(retreat)), retreat + 1e-6)) return false;
        }
        Vector line = end.toVector().subtract(start.toVector());
        var crossing = new fr.cykalos.cykclasses.skill.runtime.LineCrossing(start, end);
        Location center = start.clone().add(line.clone().multiply(0.5));
        Fx.dustLine(start, end, SHADOW, 0.2);
        c.sound(start, "block.tripwire.attach", 0.7f, 0.85f);
        runtime.window(p, "tripwire", ticks, owner -> {
            if (owner.getTicksLived() % 6 == 0) Fx.dustLine(start, end, SHADOW, 0.3);
            return crossing.sample(runtime, owner, mob -> {
                if (!runtime.stop(owner, mob, stop)) return false;
                Fx.particle(mob.getLocation().add(0, 0.25, 0), Particle.SMOKE, 10, 0.2, 0.025);
                c.sound(center, "block.tripwire.click_on", 0.8f, 0.7f);
                return true;
            });
        }, null);
        return true;
    }

    /** Teleports behind the target, strikes and stuns it (params: range, damage, stun in seconds). */
    private static boolean shadowStep(SkillContext c) {
        Player p = c.player();
        LivingEntity target = c.combat().targetInSight(p, c.d("range", 15));
        if (target == null) {
            c.noTarget();
            return false;
        }
        Vector facing = target.getLocation().getDirection().setY(0);
        if (facing.lengthSquared() == 0) {
            facing = new Vector(0, 0, 1);
        }
        Location behind = target.getLocation().subtract(facing.normalize().multiply(1.2));
        if (!behind.getBlock().isPassable() || !behind.clone().add(0, 1, 0).getBlock().isPassable()) {
            behind = target.getLocation();
        }
        Vector look = target.getLocation().toVector().subtract(behind.toVector());
        behind.setDirection(look.lengthSquared() == 0 ? facing : look);
        Fx.particle(p.getLocation().add(0, 1, 0), Particle.LARGE_SMOKE, 25, 0.3, 0.02);
        p.teleport(behind);
        Fx.particle(behind.clone().add(0, 1, 0), Particle.LARGE_SMOKE, 25, 0.3, 0.02);
        c.sound("entity.enderman.teleport", 0.8f, 0.6f);
        p.setFallDistance(0);
        // Damage first (the target turns around), then stun: the target does not strike back right away
        c.combat().damage(p, target, c.d("damage", 6), DamageKind.MELEE);
        c.combat().stun(target, c.d("stun", 1.0));
        return true;
    }

    /** Vanishes: invisibility, speed, and monsters lose their target. */
    private static boolean vanish(SkillContext c) {
        Player p = c.player();
        int duration = (int) (c.d("duration", 6) * 20);
        boolean hidden = p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, duration, 0, false, false, true));
        boolean quick = p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, duration, c.i("speed-level", 2) - 1, false, false, true));
        var r = c.plugin().runtime();
        if (hidden && duration > 0) r.put(p, "assassin:hidden", p.getLocation(), duration, null);
        if (quick && duration > 0) r.put(p, "assassin:quick", p.getLocation(), duration, null);
        for (LivingEntity e : p.getLocation().getNearbyLivingEntities(c.d("radius", 16))) {
            if (e instanceof Mob mob && p.equals(mob.getTarget())) {
                mob.setTarget(null);
            }
        }
        Fx.particle(p.getLocation().add(0, 1, 0), Particle.SQUID_INK, 30, 0.4, 0.05);
        c.sound("entity.illusioner.mirror_move", 1f, 1f);
        return true;
    }

    /** The next attacks poison the target. */
    private static boolean poisonBlade(SkillContext c) {
        Player p = c.player();
        Status st = c.combat().status(p);
        if (c.plugin().runtime().hasPhase(p, "sheath_blade")) return false;
        st.poisonCharges = c.i("hits", 3);
        st.poisonTicks = (int) (c.d("poison-seconds", 5) * 20);
        st.poisonAmplifier = c.i("poison-level", 2) - 1;
        Fx.dust(p.getLocation().add(0, 1, 0), Color.fromRGB(60, 160, 40), 1.2f, 20, 0.4);
        c.sound("entity.spider.ambient", 1f, 1.6f);
        return true;
    }

    /** Shadow veil: blinds and slows nearby enemies. */
    private static boolean shadowVeil(SkillContext c) {
        Player p = c.player();
        double radius = c.d("radius", 6);
        int duration = (int) (c.d("duration", 5) * 20);
        if (duration > 0) c.plugin().runtime().put(p, "assassin:veil", p.getLocation(), duration, null);
        for (LivingEntity e : c.combat().enemiesAround(p, p.getLocation(), radius)) {
            e.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, duration, 0, false, true, true));
            e.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, duration, 0, false, false, true));
            e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, duration, 1, false, true, true));
            if (e instanceof Mob mob && p.equals(mob.getTarget())) {
                mob.setTarget(null);
            }
        }
        for (double r = 1; r <= radius; r += 1.5) {
            Fx.circle(p.getLocation().add(0, 0.5, 0), r, Particle.LARGE_SMOKE, (int) (r * 8));
        }
        c.sound("entity.warden.sonic_charge", 0.6f, 1.6f);
        return true;
    }

    /** Execution: damage increasing with the target's missing health. */
    private static boolean execution(SkillContext c) {
        Player p = c.player();
        LivingEntity target = c.combat().targetInSight(p, c.d("range", 4));
        if (target == null) {
            c.noTarget();
            return false;
        }
        var maxAttr = target.getAttribute(Attribute.MAX_HEALTH);
        double max = maxAttr == null ? 20 : maxAttr.getValue();
        double missing = 1 - (target.getHealth() / max);
        double damage = c.d("damage", 5) * (1 + missing * c.d("missing-health-multiplier", 3));
        Fx.dust(target.getLocation().add(0, 1, 0), Color.fromRGB(80, 0, 0), 1.6f, 30, 0.4);
        Fx.particle(target.getLocation().add(0, 1, 0), Particle.SWEEP_ATTACK, 3, 0.3, 0);
        c.sound(target.getLocation(), "entity.player.attack.crit", 1f, 0.6f);
        c.combat().damage(p, target, damage, DamageKind.MELEE);
        return true;
    }

    /** Parry: cancels the next hit taken and strikes back. */
    private static boolean parry(SkillContext c) {
        Player p = c.player();
        Status st = c.combat().status(p);
        st.parryUntil = System.currentTimeMillis() + (long) (c.d("window", 1.5) * 1000);
        st.parryCounter = c.d("counter-damage", 8);
        long deadline = st.parryUntil;
        int ticks = AssassinMath.ticks(c.d("window", 1.5));
        if (ticks > 0) c.plugin().runtime().put(p, "assassin:parry", p.getLocation(), ticks, () -> {
            if (st.parryUntil == deadline) st.parryUntil = 0;
        });
        Fx.particle(p.getLocation().add(0, 1, 0), Particle.ENCHANTED_HIT, 15, 0.4, 0.1);
        c.sound("item.shield.block", 1f, 1.4f);
        return true;
    }

    /** Lunge: leaps forward, piercing through enemies. */
    private static boolean lunge(SkillContext c) {
        Player p = c.player();
        Vector dir = p.getLocation().getDirection().normalize().multiply(c.d("power", 1.3));
        dir.setY(Math.max(0.1, Math.min(0.4, dir.getY())));
        AssassinRoutes.lunging(c);
        p.setVelocity(dir);
        double damage = c.d("damage", 6);
        Set<UUID> hit = new HashSet<>();
        c.sound("entity.player.attack.sweep", 1f, 1.6f);
        c.repeat(1, 1, 8, t -> {
            Fx.particle(p.getLocation().add(0, 1, 0), Particle.CRIT, 3, 0.2, 0);
            for (LivingEntity e : c.combat().enemiesAround(p, p.getLocation().add(0, 1, 0), 1.7)) {
                if (hit.add(e.getUniqueId())) {
                    c.combat().damage(p, e, damage, DamageKind.MELEE);
                    c.sound(e.getLocation(), "entity.player.attack.strong", 1f, 1.2f);
                }
            }
        });
        return true;
    }
}
