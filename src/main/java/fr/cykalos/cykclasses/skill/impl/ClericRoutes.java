package fr.cykalos.cykclasses.skill.impl;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.skill.SkillContext;
import fr.cykalos.cykclasses.skill.SkillService;
import fr.cykalos.cykclasses.skill.runtime.SkillRuntime;
import fr.cykalos.cykclasses.util.Fx;
import org.bukkit.Color;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Comparator;
import java.util.Map;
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
    }

    private static boolean dawn(SkillContext c) {
        var r = c.plugin().runtime();
        if (r.active(c.player(), "overflow")) return false;
        r.window(c.player(), "dawn_prayer", 100, null, null);
        c.sound("block.beacon.power_select", 1, 1.6f);
        return true;
    }

    private static double deficit(Player q) {
        var max = q.getAttribute(Attribute.MAX_HEALTH);
        return max == null ? 0 : ClericMath.deficit(q.getHealth(), max.getValue());
    }

    static void relay(SkillContext c, Player first, double left) {
        Player p = c.player();
        var r = c.plugin().runtime();
        var recipients = first.getLocation().getNearbyLivingEntities(6).stream()
                .filter(Player.class::isInstance).map(Player.class::cast)
                .filter(q -> !q.equals(first) && r.ally(p, q) && deficit(q) > 0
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
        r.mark(p, SEAL, q, SEAL, 160, q, () -> holders.remove(id, p));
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
