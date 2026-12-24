package fr.cykalos.cykclasses.skill.impl;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.service.CombatService.DamageKind;
import fr.cykalos.cykclasses.skill.SkillContext;
import fr.cykalos.cykclasses.skill.SkillService;
import fr.cykalos.cykclasses.util.Fx;
import io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.*;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.Comparator;
import java.util.List;

/** Mid-level skills. Runtime owns every timed effect, including poison attribution. */
public final class MidSkills implements Listener {
    private final CykClasses plugin;
    private static final String STANCE = "hold_ground", SHOT = "cut_string", LIGHT = "overflow";
    private static final String SHEATH = "sheath_blade";

    private MidSkills(CykClasses plugin) { this.plugin = plugin; }

    public static void register(SkillService s, CykClasses plugin) {
        plugin.getServer().getScheduler().runTask(plugin, () ->
                plugin.getServer().getPluginManager().registerEvents(new MidSkills(plugin), plugin));
        s.register("SPLIT_RANKS", MidSkills::split);
        s.register("HOLD_GROUND", MidSkills::hold);
        s.register("DISPEL_SHELL", MidSkills::dispel);
        s.register("REFRACTION", MidSkills::beam);
        s.register("WOODLAND_STEP", MidSkills::step);
        s.register("CUT_STRING", MidSkills::cut);
        s.register("SHEATH_BLADE", MidSkills::sheath);
        s.register("SEVER_VEIN", MidSkills::sever);
        s.register("SHARE_BURDEN", MidSkills::share);
        s.register("OVERFLOW", MidSkills::overflow);
        WarriorRoutes.register(s, plugin);
        MageRoutes.register(s, plugin);
        ArcherRoutes.register(s, plugin);
        AssassinRoutes.register(s, plugin);
        ClericRoutes.register(s, plugin);
    }

    private static Vector forward(Player p) {
        Location at = p.getLocation();
        at.setPitch(0);
        return at.getDirection();
    }

    private static boolean split(SkillContext c) {
        var r = c.plugin().runtime();
        Player p = c.player();
        Location at = p.getLocation();
        Vector front = forward(p), right = front.clone().rotateAroundY(-Math.PI / 2);
        var targets = r.nearby(p, at, c.d("range", 3)).stream()
                .filter(m -> r.ordinary(p, m) && m.getLocation().subtract(at).toVector().dot(front) > 0)
                .limit(2).sorted(Comparator.comparingDouble(m -> m.getLocation().subtract(at).toVector().dot(right))).toList();
        boolean moved = false;
        double push = c.d("push", 2);
        for (int i = 0; i < targets.size(); i++) {
            Mob mob = targets.get(i);
            Location start = mob.getLocation();
            boolean left = targets.size() == 2 ? i == 0 : start.clone().subtract(at).toVector().dot(right) < 0;
            Location end = start.clone().add(right.clone().multiply(left ? -push : push));
            if (r.land(mob, end, push + 1e-5)) {
                moved = true;
                Fx.dustLine(start, end, Color.ORANGE, 0.2);
            }
        }
        if (!moved) c.noTarget();
        return moved;
    }

    private static boolean hold(SkillContext c) {
        Player p = c.player();
        Location start = p.getLocation();
        c.plugin().runtime().window(p, STANCE, 20 * c.i("duration", 3), owner -> {
            if (owner.getWorld() != start.getWorld() || owner.getLocation().distanceSquared(start) > 1e-6) return false;
            if (owner.getTicksLived() % 5 == 0) Fx.circle(start, 0.65, Particle.CRIT, 10);
            return true;
        }, null);
        c.sound("item.armor.equip_iron", 1, 0.8f);
        return true;
    }

    // Damage is never modified. Only the impulse of this particular melee hit is eligible.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void melee(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player p) || !(e.getDamager() instanceof Mob m)) return;
        var r = plugin.runtime();
        String key = STANCE + m.getUniqueId();
        if (r.active(p, key)) r.remove(p, key); // another attack in the same tick
        if (!r.active(p, STANCE) || !r.basicAttack(p, m, e)) return;
        r.remove(p, STANCE);
        r.window(p, key, 1, null, null);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void brace(EntityPushedByEntityAttackEvent e) {
        if (!(e.getEntity() instanceof Player p)
                || e.getCause() != io.papermc.paper.event.entity.EntityKnockbackEvent.Cause.ENTITY_ATTACK) return;
        var r = plugin.runtime();
        String key = STANCE + e.getPushedBy().getUniqueId();
        if (!r.active(p, key)) return;
        if (!r.active(p, STANCE + ":paid")) {
            if (!r.claimProtection(p)) return;
            r.window(p, STANCE + ":paid", 1, null, null);
        }
        e.setCancelled(true);
    }

    private static boolean dispel(SkillContext c) {
        Player p = c.player();
        var r = c.plugin().runtime();
        var st = c.combat().status(p);
        long remaining = st.manaShieldUntil - System.currentTimeMillis();
        if (remaining <= 0 || r.active(p, MageSkills.REFLUX) || r.active(p, "reflux:paid")) return false;
        st.manaShieldUntil = 0;
        long refund = shieldRefund(remaining, c.i("cap", 6));
        c.profile().setMana(Math.min(c.plugin().stats().maxMana(c.profile()), c.profile().getMana() + refund));
        c.sound("block.glass.break", 0.5f, 1.4f);
        return true;
    }

    private static boolean beam(SkillContext c) {
        Player p = c.player();
        var r = c.plugin().runtime();
        Location start = p.getEyeLocation();
        Vector dir = start.getDirection();
        double range = c.d("range", 16);
        if (!(range > 0 && range <= 128)) return false;
        for (int i = 0; i < 2 && range > 0; i++) {
            var hit = start.getWorld().rayTrace(start, dir, range, FluidCollisionMode.NEVER, false, 0,
                    e -> r.enemy(p, e));
            Location end = hit == null ? start.clone().add(dir.clone().multiply(range))
                    : hit.getHitPosition().toLocation(start.getWorld());
            if (!r.visible(start, end, range + 1e-6)) break;
            Fx.dustLine(start, end, Color.AQUA, 0.2);
            if (hit == null) break;
            if (hit.getHitEntity() instanceof LivingEntity target) {
                c.combat().hit(p, target, c.d("damage", 8), DamageKind.MAGIC);
                break;
            }
            if (hit.getHitBlockFace() == null) break;
            Vector n = hit.getHitBlockFace().getDirection();
            dir = reflect(dir, n);
            range -= start.distance(end) + 0.001;
            start = end.add(dir.clone().multiply(0.001));
        }
        c.sound("block.amethyst_block.chime", 1, 2);
        return true;
    }

    static Vector reflect(Vector dir, Vector normal) {
        return dir.clone().subtract(normal.clone().multiply(2 * dir.dot(normal)));
    }

    static long shieldRefund(long remainingMs, int cap) {
        return Math.max(0, Math.min(cap, remainingMs / 1000));
    }

    static double venomDamage(int ticks, double rate, double cap) {
        return Math.max(0, Math.min(cap, ticks / 20 * rate));
    }

    private static boolean step(SkillContext c) {
        Player p = c.player();
        var input = p.getCurrentInput();
        if (input.isLeft() == input.isRight()) return false;
        Vector side = forward(p).rotateAroundY(input.isLeft() ? Math.PI / 2 : -Math.PI / 2);
        var r = c.plugin().runtime();
        Location start = p.getLocation();
        int distance = c.i("distance", 3);
        if (distance < 1 || distance > 16) return false;
        for (int i = 1; i < distance * 4; i++) {
            if (!r.canLand(p, start.clone().add(side.clone().multiply(i / 4.0)), distance)) return false;
        }
        if (!r.land(p, start.clone().add(side.multiply(distance)), distance + 1e-5)) return false;
        c.sound("entity.player.attack.sweep", 1, 1.4f);
        return true;
    }

    private static boolean cut(SkillContext c) {
        var r = c.plugin().runtime();
        Player p = c.player();
        double range = c.d("range", 18);
        var target = r.aim(p, range, e -> r.ordinary(p, e) && e.getEquipment() != null
                && (e.getEquipment().getItemInMainHand().getType() == Material.BOW
                || e.getEquipment().getItemInMainHand().getType() == Material.CROSSBOW));
        if (target == null) { c.noTarget(); return false; }
        if (!r.visible(p.getEyeLocation(), target.getEyeLocation(), range)) { c.noTarget(); return false; }
        r.window(p, SHOT + target.getUniqueId(), 20 * c.i("duration", 3), owner -> target.isValid()
                && r.ordinary(owner, target) && r.visible(owner.getEyeLocation(), target.getEyeLocation(), range), null);
        Fx.dustLine(p.getEyeLocation(), target.getEyeLocation(), Color.LIME, 0.4);
        return true;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void bow(EntityShootBowEvent e) {
        if (!(e.getProjectile() instanceof Arrow || e.getProjectile() instanceof SpectralArrow)
                || !(e.getEntity() instanceof Mob mob)) return;
        var r = plugin.runtime();
        String key = SHOT + mob.getUniqueId();
        for (Player owner : mob.getWorld().getPlayers()) {
            if (!r.active(owner, key) || !r.ordinary(owner, mob)) continue;
            var def = plugin.skills().find(plugin.profiles().get(owner), SHOT);
            if (def == null || !r.visible(owner.getEyeLocation(), mob.getEyeLocation(), def.d("range", 18))) continue;
            r.remove(owner, key);
            e.setCancelled(true);
            Fx.particle(mob.getEyeLocation(), Particle.CRIT, 8, 0.25, 0.1);
            return;
        }
    }

    private static boolean sheath(SkillContext c) {
        var r = c.plugin().runtime();
        Player p = c.player();
        var st = c.combat().status(p);
        int charges = st.poisonCharges;
        if (charges <= 0) return false;
        st.poisonCharges = 0;
        int ticks = 20 * c.i("duration", 4);
        Runnable restore = () -> {
            st.poisonCharges = charges;
            c.sound("item.armor.equip_chain", 1, 1.5f);
        };
        r.window(p, SHEATH, ticks, null, restore);
        r.phase(p, SHEATH, ticks, owner -> {
            r.remove(owner, SHEATH);
            restore.run();
            return true;
        });
        c.sound("item.armor.equip_chain", 1, 0.7f);
        return true;
    }

    private static String venom(LivingEntity target) { return "venom:" + target.getUniqueId(); }

    public static void poison(CykClasses plugin, Player p, LivingEntity target, PotionEffect poison) {
        if (!target.addPotionEffect(poison) || !poison.equals(target.getPotionEffect(PotionEffectType.POISON))
                || !plugin.runtime().enemy(p, target)) return;
        plugin.runtime().window(p, venom(target), poison.getDuration(), owner -> target.isValid()
                && target.hasPotionEffect(PotionEffectType.POISON) && plugin.runtime().sameRoom(owner.getLocation(), target.getLocation()), null);
    }

    // Any replacement, including another player's poison or a cleanse, invalidates ownership.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void changed(EntityPotionEffectEvent e) {
        if (e.getModifiedType() != PotionEffectType.POISON || !(e.getEntity() instanceof Mob mob)) return;
        if (e.getAction() == EntityPotionEffectEvent.Action.CHANGED && !e.isOverride()) return;
        String key = venom(mob);
        for (Player owner : mob.getWorld().getPlayers()) plugin.runtime().remove(owner, key);
    }

    private static boolean sever(SkillContext c) {
        Player p = c.player();
        var r = c.plugin().runtime();
        var mob = r.aim(p, c.d("range", 3), e -> r.enemy(p, e));
        if (mob == null || !r.active(p, venom(mob))) { c.noTarget(); return false; }
        var poison = mob.getPotionEffect(PotionEffectType.POISON);
        if (poison == null || poison.getDuration() < 20) return false;
        mob.removePotionEffect(PotionEffectType.POISON);
        if (mob.hasPotionEffect(PotionEffectType.POISON)) return false;
        r.remove(p, venom(mob));
        double base = venomDamage(poison.getDuration(), c.d("damage-per-second", 2), c.d("cap", 8));
        c.combat().hit(p, mob, base, DamageKind.MELEE);
        c.sound("entity.player.attack.crit", 1, 1.2f);
        return true;
    }

    private static boolean share(SkillContext c) {
        Player p = c.player();
        var r = c.plugin().runtime();
        var target = r.aim(p, c.d("range", 10), e -> r.ally(p, e));
        if (target == null) { c.noTarget(); return false; }
        for (var type : List.of(PotionEffectType.POISON, PotionEffectType.SLOWNESS)) {
            var effect = target.getPotionEffect(type);
            if (effect == null || p.hasPotionEffect(type)) continue;
            int cap = c.i("duration", 3) * 20;
            int ticks = effect.isInfinite() ? cap : Math.min(cap, effect.getDuration());
            if (ticks < 1) continue;
            target.removePotionEffect(type);
            if (target.hasPotionEffect(type)) return false;
            if (!p.addPotionEffect(new PotionEffect(type, ticks, effect.getAmplifier()))) {
                target.addPotionEffect(effect);
                return false;
            }
            Fx.dustLine(target.getEyeLocation(), p.getEyeLocation(), Color.GREEN, 0.3);
            return true;
        }
        c.noTarget();
        return false;
    }

    private static boolean overflow(SkillContext c) {
        Player p = c.player();
        if (c.plugin().runtime().active(p, "dawn_prayer")) return false;
        c.plugin().runtime().window(p, LIGHT, 20 * c.i("duration", 5), null, null);
        c.sound("block.beacon.power_select", 1, 1.4f);
        return true;
    }

    static void distribute(SkillContext c, Player first, double excess) {
        var r = c.plugin().runtime();
        Player p = c.player();
        if (!r.active(p, LIGHT)) return;
        r.remove(p, LIGHT);
        var def = c.plugin().skills().find(c.profile(), LIGHT);
        if (def == null || excess <= 0 || !r.ally(p, first)) return;
        double radius = def.d("radius", 5);
        Location at = first.getLocation();
        first.getWorld().getPlayers().stream().filter(q -> !q.equals(first) && r.ally(p, q)
                && q.getLocation().distanceSquared(at) <= radius * radius
                && ClericMath.injured(q.getHealth(), q.getAttribute(Attribute.MAX_HEALTH).getValue())
                && r.visible(first.getEyeLocation(), q.getEyeLocation(), radius + 1))
                .min(Comparator.comparingDouble(q -> q.getLocation().distanceSquared(at))).ifPresent(q -> {
                    c.combat().healExact(p, q, Math.min(excess, def.d("cap", 4)));
                    Fx.dustLine(first.getEyeLocation(), q.getEyeLocation(), Color.YELLOW, 0.3);
                });
    }
}
