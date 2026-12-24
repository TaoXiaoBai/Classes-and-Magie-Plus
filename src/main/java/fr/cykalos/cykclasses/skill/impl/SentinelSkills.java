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
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.util.Vector;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Warrior and cleric rescue skills. Runtime leases own all temporary effects. */
public final class SentinelSkills implements Listener {
    private static final String FLAG = "plant_banner", LINE = "life_line";
    private static final Color GOLD = Color.fromRGB(255, 205, 82);
    private static final Color MINT = Color.fromRGB(96, 245, 188);
    private static final Color RED = Color.fromRGB(245, 96, 58);
    private final Map<UUID, SkillContext> banners = new LinkedHashMap<>();

    private SentinelSkills() {}

    public static void register(SkillService service, CykClasses plugin) {
        SentinelSkills skills = new SentinelSkills();
        service.register("TAUNT", SentinelSkills::taunt);
        service.register("PLANT_BANNER", skills::plantBanner);
        service.register("GUIDING_LIGHT", SentinelSkills::guidingLight);
        service.register("LIFE_LINE", SentinelSkills::lifeLine);
        // SkillService is created before the runtime and the parry listener. Let both cancel first.
        plugin.getServer().getScheduler().runTask(plugin, () ->
                plugin.getServer().getPluginManager().registerEvents(skills, plugin));
    }

    private static int ticks(double seconds) {
        return Math.max(1, (int) Math.round(seconds * 20));
    }

    private static boolean taunt(SkillContext c) {
        Player owner = c.player();
        SkillRuntime r = c.plugin().runtime();
        int limit = Math.clamp(c.i("targets", 2), 1, 2);
        int chase = ticks(c.d("duration", 3));
        int halt = ticks(c.d("stop-duration", 0.6));
        // Stable sort preserves nearest-first within each group.
        var candidates = r.nearby(owner, owner.getLocation(), c.d("radius", 6)).stream()
                .filter(m -> r.ordinary(owner, m))
                .sorted(Comparator.comparingInt(m -> rescuePriority(r, owner, m.getTarget())))
                .toList();
        int affected = 0;
        for (Mob mob : candidates) {
            boolean stopping = owner.equals(mob.getTarget());
            if (!(stopping ? r.stop(owner, mob, halt) : r.taunt(owner, mob, chase))) continue;
            Fx.dust(mob.getEyeLocation().add(0, 0.35, 0), stopping ? GOLD : RED, 1.3f, 6, 0.15);
            if (++affected == limit) break;
        }
        if (affected == 0) {
            c.noTarget();
            return false;
        }
        Fx.dustCircle(owner.getLocation().add(0, 0.8, 0), 0.85, RED, 14);
        c.sound("entity.ravager.roar", 0.45f, 1.6f);
        return true;
    }

    private static int rescuePriority(SkillRuntime r, Player owner, LivingEntity target) {
        if (owner.equals(target)) return 2;
        return r.ally(owner, target) ? 0 : 1;
    }

    private boolean plantBanner(SkillContext c) {
        Player owner = c.player();
        SkillRuntime r = c.plugin().runtime();
        Location center = owner.getLocation();
        int duration = ticks(c.d("duration", 5));
        double radius = c.d("radius", 3);
        UUID id = owner.getUniqueId();
        r.put(owner, FLAG, center, duration, () -> {
            banners.remove(id);
            r.remove(owner, FLAG + ":pulse");
        });
        banners.put(id, c);
        drawBanner(center, radius);
        r.window(owner, FLAG + ":pulse", duration, p -> {
            Location at = r.point(p, FLAG);
            if (at == null) return false;
            if (p.getTicksLived() % 10 == 0 && r.sameRoom(p.getLocation(), at) && at.isChunkLoaded()) {
                drawBanner(at, radius);
            }
            return true;
        }, null);
        c.sound("block.anvil.place", 0.45f, 1.45f);
        return true;
    }

    private static void drawBanner(Location center, double radius) {
        Location top = center.clone().add(0, 1.8, 0);
        Fx.dustCircle(center.clone().add(0, 0.12, 0), radius, GOLD, 24);
        Fx.dustLine(center, top, GOLD, 0.22);
        Location tip = top.clone().add(0.75, -0.25, 0);
        Fx.dustLine(top, tip, RED, 0.15);
        Fx.dustLine(tip, top.clone().subtract(0, 0.5, 0), RED, 0.15);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMelee(EntityDamageByEntityEvent event) {
        if (banners.isEmpty() || event.getCause() != DamageCause.ENTITY_ATTACK
                || !(event.getEntity() instanceof Player victim) || !(event.getDamager() instanceof Mob mob)
                || event.getFinalDamage() <= 0 || event.getDamage() <= 0) return;
        for (SkillContext c : banners.values()) {
            Player owner = c.player();
            SkillRuntime r = c.plugin().runtime();
            Location center = r.point(owner, FLAG);
            double radius = c.d("radius", 3);
            double reduction = c.d("reduction", 5);
            if (center == null || reduction <= 0 || !r.ally(owner, victim) || !r.basicAttack(owner, mob, event)
                    || !r.sameRoom(center, victim.getLocation()) || center.distanceSquared(victim.getLocation()) > radius * radius
                    || !r.visible(center.clone().add(0, 0.2, 0), victim.getEyeLocation(), radius + 3)
                    || !r.visible(victim.getEyeLocation(), mob.getEyeLocation(), 128)) continue;
            if (!r.claimProtection(victim)) return;
            r.remove(owner, FLAG);
            reduceHit(event, reduction);
            pushOut(r, mob, center, victim, c.d("push", 2));
            Fx.particle(victim.getLocation().add(0, 1, 0), Particle.END_ROD, 8, 0.4, 0.05);
            c.sound(center, "item.shield.block", 0.8f, 1.2f);
            return;
        }
    }

    // Bukkit recalculates armor and absorption when base damage changes. Match the final HP loss.
    private static void reduceHit(EntityDamageByEntityEvent event, double reduction) {
        double goal = Math.max(0, event.getFinalDamage() - reduction);
        double low = 0, high = event.getDamage();
        event.setDamage(Math.max(0, high - reduction));
        if (Math.abs(event.getFinalDamage() - goal) < 1e-6) return;
        for (int i = 0; i < 24; i++) {
            double mid = (low + high) / 2;
            event.setDamage(mid);
            if (event.getFinalDamage() <= goal) low = mid;
            else high = mid;
        }
        event.setDamage(low);
    }

    private static void pushOut(SkillRuntime r, Mob mob, Location center, Player victim, double distance) {
        Location from = mob.getLocation();
        Vector away = from.toVector().subtract(center.toVector()).setY(0);
        if (away.lengthSquared() < 1e-6) away = from.toVector().subtract(victim.getLocation().toVector()).setY(0);
        if (away.lengthSquared() < 1e-6) away = new Vector(1, 0, 0);
        away.normalize();
        for (double step = Math.min(distance, 2); step > 0; step -= 0.25) {
            Location to = from.clone().add(away.clone().multiply(step));
            if (!r.canMove(mob, to, 2.001)) continue;
            r.move(mob, to, 2.001);
            return;
        }
    }

    private static boolean guidingLight(SkillContext c) {
        Player owner = c.player();
        SkillRuntime r = c.plugin().runtime();
        LivingEntity target = r.aim(owner, c.d("range", 14), entity -> {
            if (!(entity instanceof Player ally)) return r.enemy(owner, entity);
            var max = ally.getAttribute(Attribute.MAX_HEALTH);
            return max != null && ClericMath.injured(ally.getHealth(), max.getValue());
        });
        if (target == null) {
            c.noTarget();
            return false;
        }
        Location end = target.getEyeLocation();
        Fx.dustLine(owner.getEyeLocation(), end, GOLD, 0.35);
        if (target instanceof Player ally) {
            c.combat().heal(owner, ally, c.d("amount", 3));
            Fx.particle(end, Particle.HEART, 3, 0.25, 0);
        } else {
            c.combat().hit(owner, target, c.d("damage", 5), DamageKind.MAGIC);
            Fx.particle(end, Particle.FLAME, 8, 0.2, 0.025);
        }
        c.sound(end, "block.amethyst_block.chime", 0.8f, 1.5f);
        return true;
    }

    private static boolean lifeLine(SkillContext c) {
        Player owner = c.player();
        SkillRuntime r = c.plugin().runtime();
        double range = c.d("range", 10);
        LivingEntity aimed = r.aim(owner, range, e -> r.ally(owner, e));
        Player target = aimed instanceof Player p ? p : owner;
        int duration = ticks(c.d("duration", 6));
        double fraction = Math.min(0.5, c.d("fraction", 0.5));
        double cap = Math.min(5, c.d("cap", 5));
        r.loss(owner, LINE, target, duration, hit -> {
            Player victim = hit.victim();
            if (!r.ally(owner, victim) || !r.ordinary(owner, hit.source())
                    || !r.visible(owner.getEyeLocation(), victim.getEyeLocation(), range)) return false;
            double refund = Math.min(cap, hit.amount() * fraction);
            if (!(refund > 0) || !r.claimProtection(victim)) return false;
            r.remove(owner, LINE + ":pulse");
            c.combat().healExact(owner, victim, refund);
            Fx.particle(victim.getEyeLocation(), Particle.HEART, 4, 0.3, 0);
            c.sound(victim.getLocation(), "block.amethyst_block.resonate", 0.7f, 1.6f);
            return true;
        });
        r.window(owner, LINE + ":pulse", duration, caster -> {
            if (!r.active(caster, LINE)) return false;
            if (caster.getTicksLived() % 10 == 0 && r.ally(caster, target)
                    && r.visible(caster.getEyeLocation(), target.getEyeLocation(), range)) drawLine(caster, target);
            return true;
        }, null);
        drawLine(owner, target);
        c.sound("block.beacon.power_select", 0.55f, 1.7f);
        return true;
    }

    private static void drawLine(Player owner, Player target) {
        Location end = target.getLocation().add(0, 1, 0);
        if (!owner.equals(target)) Fx.dustLine(owner.getLocation().add(0, 1, 0), end, MINT, 0.6);
        Fx.dustCircle(end, 0.45, MINT, 9);
    }
}
