package fr.cykalos.cykclasses.skill.runtime;

import fr.cykalos.cykclasses.CykClasses;
import org.bukkit.Location;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Native arrows only. No virtual projectile or speculative damage cancellation. */
public final class ArrowTracks implements Listener {
    @FunctionalInterface
    public interface Interceptor {
        boolean intercept(Player owner, Mob shooter, Location from, Location to);
    }

    private record Flight(Arrow arrow, Mob shooter, Location last, long end) {}
    private final Map<UUID, Flight> flights = new HashMap<>();
    private final CykClasses plugin;
    private final Interceptor interceptor;

    public ArrowTracks(CykClasses plugin, Interceptor interceptor) {
        this.plugin = plugin;
        this.interceptor = interceptor;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::pulse, 1L, 1L);
    }

    private boolean nativeSource(Mob mob) {
        if (!mob.isValid() || mob.isDead() || plugin.runtime().boss(mob)) return false;
        if (plugin.mythic() != null) return !plugin.mythic().isMythicMob(mob);
        return !plugin.getServer().getPluginManager().isPluginEnabled("MythicMobs");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void launch(ProjectileLaunchEvent event) {
        if (event.getEntity() instanceof Arrow arrow && arrow.getShooter() instanceof Mob mob && nativeSource(mob)) {
            flights.put(arrow.getUniqueId(), new Flight(arrow, mob, arrow.getLocation(), plugin.runtime().now() + 200));
        }
    }

    private boolean live(Flight f) {
        return f.arrow.isValid() && !f.arrow.isDead() && f.end > plugin.runtime().now()
                && f.shooter.equals(f.arrow.getShooter()) && f.shooter.isValid() && !f.shooter.isDead()
                && plugin.runtime().sameRoom(f.last, f.arrow.getLocation())
                && plugin.runtime().sameRoom(f.last, f.shooter.getLocation());
    }

    private boolean intercept(Flight f, Location to) {
        if (f.last.distanceSquared(to) < 1e-10 || f.last.distanceSquared(to) > 64) return false;
        for (Player owner : to.getWorld().getPlayers()) {
            if (interceptor.intercept(owner, f.shooter, f.last, to)) {
                f.arrow.remove();
                return true;
            }
        }
        return false;
    }

    public boolean eligible(Player owner, Mob shooter) {
        return nativeSource(shooter) && plugin.runtime().ordinary(owner, shooter);
    }

    private void pulse() {
        if (flights.isEmpty()) return;
        for (Flight f : java.util.List.copyOf(flights.values())) {
            UUID id = f.arrow.getUniqueId();
            if (!live(f) || f.arrow.isInBlock()) { flights.remove(id, f); continue; }
            Location now = f.arrow.getLocation();
            if (intercept(f, now)) flights.remove(id, f);
            else flights.replace(id, f, new Flight(f.arrow, f.shooter, now, f.end));
        }
    }

    // Pre-hit may run before the arrow's location has advanced this tick. Clip the
    // final sample to the first face of the victim, never to a point behind it.
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void hit(ProjectileHitEvent event) {
        Flight f = flights.remove(event.getEntity().getUniqueId());
        if (f == null || !live(f)) return;
        Location from = f.arrow.getLocation();
        Vector velocity = f.arrow.getVelocity();
        if (velocity.lengthSquared() < 1e-10 || velocity.lengthSquared() > 64) return;
        var box = event.getHitEntity() != null ? event.getHitEntity().getBoundingBox()
                : event.getHitBlock() != null ? event.getHitBlock().getBoundingBox() : null;
        if (box == null) return;
        if (event.getHitEntity() != null) box.expand(.3);
        var hit = box.contains(from.toVector()) ? null : box.rayTrace(from.toVector(), velocity, velocity.length());
        Location end = hit == null ? from : hit.getHitPosition().toLocation(from.getWorld());
        if (intercept(f, end)) event.setCancelled(true);
    }
}
