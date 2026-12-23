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
import org.bukkit.event.entity.EntityPotionEffectEvent;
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
        s.register("REAR_GUARD", routes::rear);
        s.register("DISARM_TURN", routes::turn);
        s.register("SLIP_PAST", routes::slip);
        s.register("RIPOSTE_PATH", AssassinRoutes::riposte);
    }

    private static Vector forward(Location at) {
        Location level = at.clone();
        level.setPitch(0);
        return level.getDirection();
    }

    private boolean ordinary(Player p, LivingEntity e) {
        return plugin.runtime().ordinary(p, e) && (plugin.mythic() == null || plugin.mythic().info(e).isEmpty());
    }

    private static String entry(Mob m) { return "disarm_turn:" + m.getUniqueId(); }

    private static final String PARRY = "assassin:parry", RETURN = "riposte_path";

    private static final class Path {
        Location start;
        Location end;
        Vector axis;
        long launched;

        boolean sample(Location here, long tick) {
            if (start == null || here.getWorld() != start.getWorld()) return false;
            if (tick > launched + 8) return here.distanceSquared(end) <= .25;
            Vector delta = here.toVector().subtract(start.toVector());
            double along = delta.dot(axis);
            double lateral = delta.getX() * axis.getZ() - delta.getZ() * axis.getX();
            if (!AssassinMath.onPath(along, lateral, delta.getY()) || here.distanceSquared(end) > 4) return false;
            end = here;
            return true;
        }
    }

    /** Called only inside the old successful parry branch, before its counter can kill the attacker. */
    public static void parried(CykClasses plugin, Player p, LivingEntity foe, EntityDamageByEntityEvent hit) {
        var r = plugin.runtime();
        if (!r.active(p, PARRY)) return;
        r.remove(p, PARRY);
        if (!r.basicAttack(p, foe, hit)) return;
        int ticks = AssassinMath.ticks(3);
        var path = new Path();
        r.mark(p, RETURN, p, "parade", ticks, path, () -> r.remove(p, "assassin:trace"));
        r.window(p, "assassin:trace", ticks, owner -> {
            if (path.start != null && !path.sample(owner.getLocation(), r.now())) {
                r.remove(owner, RETURN);
                return false;
            }
            return true;
        }, null);
    }

    static void lunging(SkillContext c) {
        var r = c.plugin().runtime();
        Player p = c.player();
        var mark = r.mark(p, RETURN, Path.class);
        if (mark == null || mark.value.start != null || !r.canLand(p, p.getLocation(), 0)) return;
        Path path = mark.value;
        path.start = path.end = p.getLocation();
        path.axis = forward(path.start);
        path.launched = r.now();
        r.guardMovement(p, 8);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void moved(PlayerTeleportEvent event) {
        var r = plugin.runtime();
        Player p = event.getPlayer();
        var mark = r.mark(p, RETURN, Path.class);
        // consume() hides the reserved token during our own return teleport.
        if (mark != null && mark.value.start != null) r.remove(p, RETURN);
    }

    private static boolean riposte(SkillContext c) {
        Player p = c.player();
        var r = c.plugin().runtime();
        var mark = r.mark(p, RETURN, Path.class);
        if (mark == null) return false;
        Path path = mark.value;
        Location from = p.getLocation();
        if (path.start == null || r.now() <= path.launched + 8 || !path.sample(from, r.now())
                || from.distanceSquared(path.start) < .25 || !r.canLand(p, path.start, 8.5)) return false;
        return r.consume(p, RETURN, mark, () -> {
            if (!r.land(p, path.start, 8.5)) return false;
            if (!r.active(p, RETURN) || !r.sameRoom(p.getLocation(), path.start)
                    || p.getLocation().distanceSquared(path.start) > .01) return true;
            p.setVelocity(new Vector());
            p.setFallDistance(0);
            Vector line = from.toVector().subtract(path.start.toVector());
            int count = 0;
            for (Mob foe : r.nearby(p, path.start, 10)) {
                if (!r.active(p, RETURN)) break;
                if (!r.enemy(p, foe)) continue;
                Vector d = foe.getLocation().toVector().subtract(path.start.toVector());
                if (AssassinMath.distanceSquared(d.getX(), d.getY(), d.getZ(), line.getX(), line.getY(), line.getZ()) > 1.7 * 1.7
                        || !r.visible(p.getEyeLocation(), foe.getEyeLocation(), 12)) continue;
                c.combat().hit(p, foe, c.d("damage", 7), DamageKind.MELEE);
                if (++count == 3) break;
            }
            return true;
        });
    }

    private boolean slip(SkillContext c) {
        Player p = c.player();
        var r = plugin.runtime();
        var state = c.combat().status(p);
        if (!r.active(p, PARRY) || state.parryUntil <= System.currentTimeMillis()
                || !(r.aim(p, 3, e -> e instanceof Mob m && p.equals(m.getTarget()) && ordinary(p, m)) instanceof Mob foe))
            return false;
        Vector axis = foe.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
        if (axis.lengthSquared() < 1e-6) return false;
        Vector side = axis.normalize().rotateAroundY(-Math.PI / 2).multiply(2);
        for (int sign : new int[] {1, -1}) {
            Location to = foe.getLocation().add(side.clone().multiply(sign));
            to.setDirection(foe.getEyeLocation().toVector().subtract(to.toVector()).setY(0));
            if (!r.visible(foe.getEyeLocation(), to.clone().add(0, 1, 0), 4) || !r.canLand(p, to, 4)) continue;
            long deadline = state.parryUntil;
            state.parryUntil = 0; // even a nested damage event cannot grant riposte during teleport
            if (!r.land(p, to, 4)) {
                if (r.active(p, PARRY)) state.parryUntil = deadline;
                return false;
            }
            r.remove(p, PARRY);
            r.remove(p, RETURN);
            p.setFallDistance(0);
            return true;
        }
        return false;
    }

    // Register only actual chases, not a repeating world scan for every online player.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void chase(EntityTargetLivingEntityEvent e) {
        if (!(e.getTarget() instanceof Player p) || !(e.getEntity() instanceof Mob m)) return;
        var profile = plugin.profiles().getIfLoaded(p.getUniqueId());
        if (profile == null || plugin.loadout().slot(profile, "disarm_turn") < 0 || !melee(m) || !ordinary(p, m)) return;
        var r = plugin.runtime();
        String key = entry(m);
        if (r.active(p, key + ":chase")) return;
        double[] last = {m.getLocation().distanceSquared(p.getLocation())};
        r.window(p, key + ":chase", 72000, owner -> {
            if (!owner.equals(m.getTarget()) || !ordinary(owner, m) || !melee(m)) {
                r.remove(owner, key);
                return false;
            }
            Vector delta = owner.getLocation().toVector().subtract(m.getLocation().toVector());
            double current = delta.lengthSquared();
            delta.setY(0);
            double cosine = delta.lengthSquared() < 1e-6 ? -1 : forward(m.getLocation()).dot(delta.normalize());
            if (current > 9) r.remove(owner, key);
            if (AssassinMath.entered(last[0], current, cosine)
                    && r.visible(owner.getEyeLocation(), m.getEyeLocation(), 5)) {
                r.mark(owner, key, m, "disarm_turn", AssassinMath.ticks(.6), Boolean.TRUE, null);
                Fx.particle(m.getEyeLocation(), Particle.CRIT, 4, .15, .02);
            }
            last[0] = current;
            return true;
        }, null);
    }

    private boolean turn(SkillContext c) {
        Player p = c.player();
        var r = plugin.runtime();
        for (Mob m : r.nearby(p, p.getLocation(), 3)) {
            if (!p.equals(m.getTarget()) || !ordinary(p, m) || !melee(m)) continue;
            String key = entry(m);
            if (r.consume(p, key, r.mark(p, key, Boolean.class), () -> r.forget(p, m, AssassinMath.ticks(1)))) {
                face(m, m.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0));
                return true;
            }
        }
        return false;
    }

    private static void face(Mob mob, Vector direction) {
        if (direction.lengthSquared() < 1e-6) return;
        Location facing = mob.getLocation().setDirection(direction);
        mob.setRotation(facing.getYaw(), facing.getPitch());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void changed(EntityPotionEffectEvent e) {
        if (!(e.getEntity() instanceof Player p) || plugin.runtime() == null) return;
        if (PotionEffectType.INVISIBILITY.equals(e.getModifiedType())) plugin.runtime().remove(p, "assassin:hidden");
        if (PotionEffectType.SPEED.equals(e.getModifiedType())) plugin.runtime().remove(p, "assassin:quick");
    }

    private static boolean melee(Mob m) {
        if (m.getAttribute(org.bukkit.attribute.Attribute.ATTACK_DAMAGE) == null) return false;
        var gear = m.getEquipment();
        if (gear != null && switch (gear.getItemInMainHand().getType()) {
            case BOW, CROSSBOW, TRIDENT -> true;
            default -> false;
        }) return false;
        return switch (m.getType()) {
            case CREEPER, BLAZE, GHAST, WITCH, GUARDIAN, ELDER_GUARDIAN, SHULKER, BREEZE, EVOKER -> false;
            default -> true;
        };
    }

    private boolean rear(SkillContext c) {
        Player p = c.player();
        var r = plugin.runtime();
        if (!r.active(p, "assassin:hidden") || !p.hasPotionEffect(PotionEffectType.INVISIBILITY)) return false;
        Location at = p.getLocation();
        int ticks = AssassinMath.ticks(3);
        List<Mob> pack = new ArrayList<>();
        for (Mob mob : r.nearby(p, at, 5)) {
            if (ordinary(p, mob) && r.forget(p, mob, ticks)) pack.add(mob);
            if (pack.size() == 3) break;
        }
        if (pack.isEmpty()) return false;
        p.removePotionEffect(PotionEffectType.INVISIBILITY);
        if (p.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
            pack.forEach(m -> r.releaseForget(p, m));
            return false;
        }
        if (r.active(p, "assassin:quick")) p.removePotionEffect(PotionEffectType.SPEED);
        r.remove(p, "assassin:hidden");
        r.remove(p, "assassin:quick");
        r.put(p, "rear_guard", at, ticks, () -> {
            r.remove(p, "assassin:decoy");
            for (Mob m : pack) {
                if (m.isValid() && m.getTarget() == null) m.getPathfinder().stopPathfinding();
                r.releaseForget(p, m);
            }
        });
        r.window(p, "assassin:decoy", ticks, owner -> {
            if (!r.active(owner, "rear_guard")) return false;
            if (r.now() % 4 == 0) Fx.particle(at.clone().add(0, 1, 0), Particle.SMOKE, 10, .35, .02);
            for (var it = pack.iterator(); it.hasNext();) {
                Mob m = it.next();
                if (!ordinary(owner, m) || !r.visible(at.clone().add(0, 1, 0), m.getEyeLocation(), 7)) {
                    if (m.isValid()) m.getPathfinder().stopPathfinding();
                    r.releaseForget(owner, m);
                    it.remove();
                    continue;
                }
                // Contact with the logical decoy, not a synthetic Bukkit melee event.
                if (m.getLocation().distanceSquared(at) <= 2.25 && melee(m)) {
                    r.remove(owner, "rear_guard");
                    if (r.enemy(owner, m) && r.visible(owner.getEyeLocation(), m.getEyeLocation(), 16))
                        c.combat().hit(owner, m, c.d("damage", 6), DamageKind.MELEE);
                    return false;
                }
                if (r.now() % 4 == 0) m.getPathfinder().moveTo(at, 1.0);
            }
            if (pack.isEmpty()) r.remove(owner, "rear_guard");
            return !pack.isEmpty();
        }, null);
        return true;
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
                    face(mob, center.toVector().subtract(mob.getLocation().toVector()).setY(0));
                    r.window(owner, "assassin:face", AssassinMath.ticks(1) - 1, caster -> {
                        if (mob.getTarget() != null || !ordinary(caster, mob)
                                || !r.visible(center.clone().add(0, 1, 0), mob.getEyeLocation(), 8)) return false;
                        face(mob, center.toVector().subtract(mob.getLocation().toVector()).setY(0));
                        return true;
                    }, null);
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
