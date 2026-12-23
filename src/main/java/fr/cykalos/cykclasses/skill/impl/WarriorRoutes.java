package fr.cykalos.cykclasses.skill.impl;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.service.CombatService.DamageKind;
import fr.cykalos.cykclasses.skill.SkillContext;
import fr.cykalos.cykclasses.skill.SkillService;
import fr.cykalos.cykclasses.skill.runtime.SkillRuntime;
import fr.cykalos.cykclasses.util.Fx;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class WarriorRoutes implements Listener {
    private static final String CHASE = "vendetta", DRINK = "war_draught", RAGE = "rage_sanguinaire";
    private static final String ESCORT = "escort_link", OATH = "keep_oath", SHARE = "intercede";
    private final CykClasses plugin;
    private final Map<UUID, Double> paying = new HashMap<>();
    private WarriorRoutes(CykClasses plugin) { this.plugin = plugin; }

    public static void register(SkillService s, CykClasses plugin) {
        WarriorRoutes listener = new WarriorRoutes(plugin);
        plugin.getServer().getScheduler().runTask(plugin, () ->
                plugin.getServer().getPluginManager().registerEvents(listener, plugin));
        s.register("VENDETTA", WarriorRoutes::vendetta);
        s.register("WAR_DRAUGHT", WarriorRoutes::drink);
        s.register("BREAK_SIEGE", WarriorRoutes::siege);
        s.register("INTERCEDE", listener::intercede);
        s.register("ESCORT_LINK", WarriorRoutes::escort);
        s.register("KEEP_OATH", listener::oath);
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
        if (attacker instanceof Mob mob && r.nativeMob(mob) && r.basicAttack(p, mob, event)) {
            r.mark(p, CHASE, mob, CHASE, 60, mob, null);
        }
    }

    private static boolean vendetta(SkillContext c) {
        var r = c.plugin().runtime();
        Player p = c.player();
        var hit = r.mark(p, CHASE, Mob.class);
        boolean moved = r.consume(p, CHASE, hit, () -> {
            if (!r.ordinary(p, hit.value) || !r.nativeMob(hit.value)) return false;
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

    private static boolean linked(SkillRuntime r, Player p, Player other, double range) {
        return r.ally(p, other) && p.getLocation().distanceSquared(other.getLocation()) <= range * range
                && r.visible(p.getEyeLocation(), other.getEyeLocation(), range + 1);
    }

    private static Player friend(SkillRuntime r, Player p, double range) {
        return r.aim(p, range, e -> r.ally(p, e)) instanceof Player other && linked(r, p, other, range) ? other : null;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void capPayment(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player p) || event instanceof EntityDamageByEntityEvent) return;
        Double budget = paying.get(p.getUniqueId());
        if (budget == null) return;
        double limit = Math.min(budget, p.getHealth() - 1);
        if (event.getDamage() > limit && limit > 0) event.setDamage(limit);
        if (!(limit > 0) || event.getFinalDamage() > limit + 1e-6) event.setCancelled(true);
    }

    private boolean intercede(SkillContext c) {
        var r = plugin.runtime();
        Player p = c.player(), ally = friend(r, p, 6);
        if (ally == null || p.getHealth() <= 1 || p.isInvulnerable()) {
            c.noTarget();
            return false;
        }
        r.loss(p, SHARE, ally, 120, hit -> {
            if (!r.nativeMob(hit.source())) return false;
            if (!linked(r, p, ally, 6) || p.isInvulnerable()) return true;
            double before = p.getHealth();
            var max = ally.getAttribute(Attribute.MAX_HEALTH);
            if (max == null) return true;
            double share = WarriorMath.share(hit.amount(), before, max.getValue() - ally.getHealth());
            if (share <= 0 || paying.containsKey(p.getUniqueId())) return true;
            // Never use setHealth to injure a player. A protected paladin cannot pay on behalf of others.
            r.claimProtection(ally, () -> {
                double shield = p.getAbsorptionAmount();
                paying.put(p.getUniqueId(), share);
                try { p.damage(share); }
                finally { paying.remove(p.getUniqueId()); }
                double paid = Math.min(share, before - p.getHealth() + shield - p.getAbsorptionAmount());
                if (!(paid > 0) || !r.active(p, SHARE) || !linked(r, p, ally, 6)) return false;
                c.combat().healExact(p, ally, paid);
                return true;
            });
            return true;
        });
        r.window(p, SHARE + ":line", 120, owner -> {
            if (!r.active(owner, SHARE)) return false;
            if (linked(r, owner, ally, 6)) return true;
            r.remove(owner, SHARE);
            return false;
        }, null);
        Fx.dustLine(p.getEyeLocation(), ally.getEyeLocation(), Color.YELLOW, .25);
        return true;
    }

    private static boolean escort(SkillContext c) {
        Player p = c.player();
        var r = c.plugin().runtime();
        Player other = friend(r, p, 8);
        if (other == null || other.getLocation().distanceSquared(p.getLocation()) < .01) {
            c.noTarget();
            return false;
        }
        // Unlike a fixed tripwire, both ends move. Require the mob itself to cross the current line.
        var link = r.mark(p, ESCORT, other, ESCORT, 100, other, () -> r.remove(p, ESCORT + ":sample"));
        Map<UUID, Location> previous = new HashMap<>();
        for (Mob mob : r.nearby(p, p.getLocation().add(other.getLocation()).multiply(.5), 9)) {
            previous.put(mob.getUniqueId(), mob.getLocation());
        }
        r.window(p, ESCORT + ":sample", 100, owner -> {
            if (!linked(r, p, other, 10) || !r.active(p, ESCORT)) {
                r.remove(p, ESCORT);
                return false;
            }
            Location a = p.getLocation(), b = other.getLocation();
            Vector dir = b.toVector().subtract(a.toVector()).setY(0);
            double length = dir.length();
            if (length < .1) { previous.clear(); return true; }
            dir.normalize();
            Vector normal = new Vector(-dir.getZ(), 0, dir.getX());
            Map<UUID, Location> next = new HashMap<>();
            for (Mob mob : r.nearby(p, a.clone().add(b).multiply(.5), 9)) {
                if (!r.ordinary(p, mob) || !r.nativeMob(mob) || p.equals(mob.getTarget())) continue;
                Location now = mob.getLocation(), last = previous.get(mob.getUniqueId());
                next.put(mob.getUniqueId(), now);
                if (last == null || !r.visible(last.clone().add(0, .25, 0), now.clone().add(0, .25, 0), 4)) continue;
                Vector from = last.toVector().subtract(a.toVector()), to = now.toVector().subtract(a.toVector());
                if (WarriorMath.crosses(from.dot(normal), to.dot(normal), from.dot(dir), to.dot(dir),
                        from.getY(), to.getY(), length, b.getY() - a.getY())
                        && r.consume(p, ESCORT, link, () -> r.taunt(p, mob, 40))) return false;
            }
            previous.clear();
            previous.putAll(next);
            if (r.now() % 5 == 0) Fx.dustLine(a.add(0, .8, 0), b.add(0, .8, 0), Color.YELLOW, .4);
            return true;
        }, null);
        return true;
    }

    private record Pledge(Player partner, double bank) {}

    private boolean oath(SkillContext c) {
        Player p = c.player();
        var r = plugin.runtime();
        Player other = friend(r, p, 8);
        double bank = other == null ? Math.min(4, p.getAbsorptionAmount()) : 0;
        if (other == null && bank <= 0 || other != null && p.getAbsorptionAmount() <= 0 && other.getAbsorptionAmount() <= 0) {
            c.noTarget();
            return false;
        }
        if (bank > 0) p.setAbsorptionAmount(p.getAbsorptionAmount() - bank);
        var pledge = r.mark(p, OATH, other == null ? p : other, OATH, 120, new Pledge(other, bank), () -> {
            r.remove(p, OATH + ":self");
            r.remove(p, OATH + ":ally");
            r.remove(p, OATH + ":line");
            r.remove(p, OATH + ":pending");
        });
        if (other != null) {
            r.loss(p, OATH + ":self", p, 120, hit -> transfer(p, other, pledge, hit));
            r.loss(p, OATH + ":ally", other, 120, hit -> transfer(p, p, pledge, hit));
            r.window(p, OATH + ":line", 120, owner -> {
                if (linked(r, owner, other, 8)) return true;
                r.remove(owner, OATH);
                return false;
            }, null);
        }
        c.sound("block.beacon.power_select", 1, 1.3f);
        return true;
    }

    private boolean transfer(Player owner, Player donor, SkillRuntime.Mark<Pledge> mark, SkillRuntime.Loss hit) {
        Player target = hit.victim();
        var max = target.getAttribute(Attribute.MAX_HEALTH);
        if (max == null || !WarriorMath.crossed(target.getHealth(), hit.amount(), max.getValue())) return false;
        var r = plugin.runtime();
        if (!r.nativeMob(hit.source()) || !linked(r, owner, mark.value.partner, 8)) return false;
        return r.consume(owner, OATH, mark, () -> {
            double amount = Math.min(6, donor.getAbsorptionAmount());
            if (amount > 0) r.claimProtection(target, () -> credit(owner, target, donor, amount));
            return true; // first threshold crossing ends the pair, even if the donor is exhausted
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void solo(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player p) || !(event.getDamage() > 0)) return;
        var r = plugin.runtime();
        var mark = r.mark(p, OATH, Pledge.class);
        if (mark == null || mark.value.bank <= 0 || !r.nativeMob(source(event)) || !r.basicAttack(p, source(event), event)
                || r.active(p, OATH + ":pending") || event.getFinalDamage() >= p.getHealth()) return;
        double hp = p.getHealth(), yellow = p.getAbsorptionAmount();
        if (!(event.getFinalDamage() > 0 || yellow > 0)) return;
        r.window(p, OATH + ":pending", 1, owner -> {
            if (!event.isCancelled() && (owner.getAbsorptionAmount() < yellow || owner.getHealth() < hp)) {
                r.consume(owner, OATH, mark, () -> r.claimProtection(owner,
                        () -> credit(owner, owner, null, mark.value.bank)));
            }
            return false;
        }, null);
    }

    /** Debit before credit; add capacity, not free absorption. The temporary credit cannot survive either party. */
    private boolean credit(Player owner, Player target, Player donor, double amount) {
        var cap = target.getAttribute(Attribute.MAX_ABSORPTION);
        if (cap == null) return false;
        double floor = target.getAbsorptionAmount();
        NamespacedKey key = new NamespacedKey(plugin, "oath_credit");
        cap.addTransientModifier(new AttributeModifier(key, amount, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.ANY));
        double moved = WarriorMath.shield(amount, floor, cap.getValue(), donor == null);
        if (!(moved > 0)) { cap.removeModifier(key); return false; }
        if (donor != null) donor.setAbsorptionAmount(donor.getAbsorptionAmount() - moved);
        target.setAbsorptionAmount(floor + moved);
        plugin.runtime().mark(owner, OATH + ":credit", target, OATH, 120, moved, () -> {
            if (target.getAbsorptionAmount() > floor) target.setAbsorptionAmount(Math.max(floor, target.getAbsorptionAmount() - moved));
            cap.removeModifier(key);
        });
        return true;
    }

    private static boolean siege(SkillContext c) {
        var r = c.plugin().runtime();
        Player p = c.player();
        long left = c.combat().status(p).rageUntil - System.currentTimeMillis();
        var targets = r.nearby(p, p.getLocation(), 3).stream()
                .filter(m -> r.visible(p.getEyeLocation(), m.getEyeLocation(), 6)).limit(3).toList();
        if (left <= 0 || !r.active(p, RAGE) || targets.isEmpty()) {
            c.noTarget();
            return false;
        }
        r.remove(p, RAGE); // stops lifesteal and bonus BEFORE the first attack
        for (Mob target : targets) {
            if (r.enemy(p, target) && p.getLocation().distanceSquared(target.getLocation()) <= 9
                    && r.visible(p.getEyeLocation(), target.getEyeLocation(), 6)) {
                c.combat().hit(p, target, WarriorMath.siege(left), DamageKind.MELEE);
            }
        }
        Fx.circle(p.getLocation().add(0, .8, 0), 2.5, Particle.SWEEP_ATTACK, 10);
        c.sound("entity.player.attack.sweep", 1, .7f);
        return true;
    }

    private static boolean drink(SkillContext c) {
        var r = c.plugin().runtime();
        Player p = c.player();
        var status = c.combat().status(p);
        int ticks = WarriorMath.ticks(status.rageUntil - System.currentTimeMillis());
        if (ticks < 1 || status.rageLifesteal <= 0 || !r.active(p, RAGE) || r.active(p, DRINK)) {
            c.noTarget();
            return false;
        }
        r.mark(p, DRINK, p, DRINK, ticks, status.rageUntil, null);
        c.sound("entity.generic.drink", .6f, .9f);
        return true;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void loseSpeed(EntityPotionEffectEvent event) {
        if (event.getEntity() instanceof Player p && event.getModifiedType().equals(PotionEffectType.SPEED)) {
            if (event.getAction() == EntityPotionEffectEvent.Action.CHANGED && !event.isOverride()) return;
            var speed = plugin.runtime().mark(p, "rage:speed", boolean[].class);
            if (speed != null) speed.value[0] = false;
        }
    }

    private record Deferred(Player attacker, SkillRuntime.Mark<Long> charge, double original) {}
    private static final Map<EntityDamageByEntityEvent, Deferred> deferred = new java.util.WeakHashMap<>();

    /** At HIGH suppress just this hit's ordinary steal. MONITOR discards cancelled/zero hits. */
    public static boolean deferDraught(CykClasses plugin, Player attacker, EntityDamageByEntityEvent event, double heal) {
        var r = plugin.runtime();
        var charge = r.mark(attacker, DRINK, Long.class);
        if (charge == null || heal <= 0 || !r.enemy(attacker, event.getEntity())
                || plugin.combat().status(attacker).rageUntil != charge.value) return false;
        deferred.put(event, new Deferred(attacker, charge, heal));
        return true;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void settleDrink(EntityDamageByEntityEvent event) {
        Deferred pending = deferred.remove(event);
        if (pending == null || event.isCancelled() || !(event.getFinalDamage() > 0)) return;
        Player p = pending.attacker;
        var r = plugin.runtime();
        if (!r.enemy(p, event.getEntity()) || !r.active(p, RAGE)
                || plugin.combat().status(p).rageUntil != pending.charge.value) return;
        // In a nested attack the inner hit might already have spent this charge.
        double refund = r.consume(p, DRINK, pending.charge, () -> true) ? 3 : pending.original;
        var max = p.getAttribute(Attribute.MAX_HEALTH);
        if (max != null) p.setHealth(Math.min(max.getValue(), p.getHealth() + refund));
    }
}
