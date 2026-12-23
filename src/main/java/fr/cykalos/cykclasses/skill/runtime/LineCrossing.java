package fr.cykalos.cykclasses.skill.runtime;

import org.bukkit.Location;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/** One bounded segment and its previous tick sample. A new cast gets a new history. */
public final class LineCrossing {
    private final Location start, end, center;
    private final Vector direction;
    private final double length;
    private Map<UUID, Location> previous = Map.of();

    public LineCrossing(Location start, Location end) {
        this.start = start.clone();
        this.end = end.clone();
        this.direction = end.toVector().subtract(start.toVector());
        this.length = direction.length();
        this.center = start.clone().add(direction.clone().multiply(0.5));
    }

    /** Keep movement samples only for a continuous, unobstructed tether. Never sweep a teleport. */
    public LineCrossing follow(SkillRuntime runtime, Location next) {
        if (!runtime.visible(end, next, 4) || !runtime.visible(start, next, 6)
                || start.distanceSquared(next) < 1e-6) return null;
        LineCrossing line = new LineCrossing(start, next);
        line.previous = previous;
        return line;
    }

    /** Continue sampling until one eligible crossing is accepted, or the line becomes obstructed. */
    public boolean sample(SkillRuntime runtime, Player owner, Predicate<Mob> accept) {
        if (!runtime.sameRoom(owner.getLocation(), center) || !runtime.visible(start, end, length + 1e-6)) return false;
        Map<UUID, Location> current = new HashMap<>();
        for (Mob mob : runtime.nearby(owner, center, length / 2 + 4)) {
            Location at = mob.getLocation();
            current.put(mob.getUniqueId(), at);
            Location last = previous.get(mob.getUniqueId());
            Vector travel = last == null ? new Vector() : last.toVector().subtract(at.toVector());
            // Do not count a teleport through a wall as a crossing.
            if (travel.lengthSquared() > 16 || last != null && !runtime.visible(last.clone().add(0, .25, 0), at.clone().add(0, .25, 0), 4)) {
                travel.zero();
            }
            int steps = Math.max(1, (int) Math.ceil(travel.length() * 8));
            var body = mob.getBoundingBox();
            for (int i = 0; i <= steps; i++) {
                var sample = body.clone().shift(travel.clone().multiply((double) i / steps));
                if (sample.contains(start.toVector()) || sample.rayTrace(start.toVector(), direction, length) != null) {
                    if (accept.test(mob)) return false;
                    break;
                }
            }
        }
        previous = current;
        return true;
    }
}
