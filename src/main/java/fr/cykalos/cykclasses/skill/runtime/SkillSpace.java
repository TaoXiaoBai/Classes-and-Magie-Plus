package fr.cykalos.cykclasses.skill.runtime;

import fr.cykalos.cykclasses.CykClasses;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

/** Reads only the generated geography data, never Denizen's executable scripts or runtime flags. */
final class SkillSpace {
    private record Room(String name, BoundingBox box) {}
    private final List<Room> rooms = new ArrayList<>();
    private String world;
    private boolean invalid;

    SkillSpace(CykClasses plugin) {
        reload(plugin);
    }

    void reload(CykClasses plugin) {
        rooms.clear();
        invalid = false;
        world = plugin.getConfig().getString("skill-runtime.dungeon-world", "Wild");
        File data = new File(plugin.getDataFolder().getParentFile(), "Denizen/scripts/town_dungeon_geo.dsc");
        if (!data.exists()) return; // standalone CaM+ server
        try {
            var yaml = new YamlConfiguration();
            yaml.load(data);
            var root = yaml.getConfigurationSection("town_dungeon_geo");
            if (root == null) throw new IllegalArgumentException("missing town_dungeon_geo");
            for (String id : root.getKeys(false)) {
                var dungeon = root.getConfigurationSection(id);
                if (dungeon == null) continue;
                var boxes = dungeon.getConfigurationSection("rooms");
                if (boxes == null) throw new IllegalArgumentException("missing rooms: " + id);
                for (String name : boxes.getKeys(false)) {
                    rooms.add(new Room(id + "/" + name, box(boxes.getIntegerList(name))));
                }
                // Corridors are not a room: never allow a shortcut from them to a named room.
                rooms.add(new Room(id + "/corridor", box(dungeon.getIntegerList("inner"))));
            }
            if (rooms.isEmpty()) throw new IllegalArgumentException("empty geometry");
        } catch (Exception e) {
            invalid = true;
            plugin.getLogger().log(Level.WARNING, "Unsafe dungeon geometry; new ranged/movement skills blocked in " + world, e);
        }
    }

    private static BoundingBox box(List<Integer> b) {
        if (b.size() != 6) throw new IllegalArgumentException("expected six coordinates: " + b);
        return new BoundingBox(b.get(0), b.get(1), b.get(2), b.get(3) + 1, b.get(4) + 1, b.get(5) + 1);
    }

    private String room(Location at) {
        if (!world.equalsIgnoreCase(at.getWorld().getName())) return "";
        if (invalid) return null;
        for (Room room : rooms) if (room.box.contains(at.getX(), at.getY(), at.getZ())) return room.name;
        return "";
    }

    boolean sameRoom(Location a, Location b) {
        if (a == null || b == null || a.getWorld() == null || a.getWorld() != b.getWorld()) return false;
        String from = room(a);
        return from != null && from.equals(room(b));
    }

    boolean inRoom(Location at) {
        return !"".equals(room(at));
    }

    private static boolean loaded(World w, BoundingBox b) {
        if (b.getMinY() < w.getMinHeight() || b.getMaxY() > w.getMaxHeight()) return false;
        for (int x = (int) Math.floor(b.getMinX()) >> 4; x <= (int) Math.floor(b.getMaxX()) >> 4; x++) {
            for (int z = (int) Math.floor(b.getMinZ()) >> 4; z <= (int) Math.floor(b.getMaxZ()) >> 4; z++) {
                if (!w.isChunkLoaded(x, z)) return false;
            }
        }
        return w.getWorldBorder().isInside(b.getMin().toLocation(w)) && w.getWorldBorder().isInside(b.getMax().toLocation(w));
    }

    boolean visible(Location from, Location to, double range) {
        if (!sameRoom(from, to) || !(range >= 0 && range <= 128)) return false;
        Vector delta = to.toVector().subtract(from.toVector());
        double distance = delta.length();
        if (!(distance <= range) || !loaded(from.getWorld(), BoundingBox.of(from, to))) return false;
        if (distance <= 1e-5) return true;
        for (int i = 1; i < distance * 4; i++) {
            if (!sameRoom(from, from.clone().add(delta.clone().multiply(i / (distance * 4))))) return false;
        }
        return from.getWorld().rayTraceBlocks(from, delta, distance - 1e-5, FluidCollisionMode.NEVER, false) == null;
    }

    boolean safeLanding(LivingEntity entity, Location to) {
        var feet = to.getBlock();
        var floor = to.clone().subtract(0, 0.08, 0).getBlock();
        if (floor.getCollisionShape().getBoundingBoxes().isEmpty()) return false;
        for (var block : List.of(floor, feet, feet.getRelative(0, 1, 0))) {
            switch (block.getType()) {
                case LAVA, FIRE, SOUL_FIRE, CACTUS, MAGMA_BLOCK, CAMPFIRE, SOUL_CAMPFIRE,
                        POWDER_SNOW, SWEET_BERRY_BUSH, NETHER_PORTAL, END_PORTAL, END_GATEWAY -> { return false; }
                default -> { }
            }
        }
        return entity.wouldCollideUsing(entity.getBoundingBox().shift(to.toVector().subtract(entity.getLocation().toVector())).shift(0, -0.08, 0));
    }

    boolean canMove(LivingEntity entity, Location to, double range) {
        if (!entity.isValid() || entity.isDead() || entity.isInsideVehicle() || !entity.getPassengers().isEmpty()) return false;
        Location from = entity.getLocation();
        if (!sameRoom(from, to) || !(range >= 0 && range <= 128)) return false;
        Vector delta = to.toVector().subtract(from.toVector());
        if (!(delta.lengthSquared() <= range * range)) return false;
        int steps = Math.max(1, (int) Math.ceil(delta.length() * 8));
        BoundingBox body = entity.getBoundingBox();
        for (int i = 1; i <= steps; i++) {
            Vector offset = delta.clone().multiply((double) i / steps);
            Location at = from.clone().add(offset);
            BoundingBox box = body.clone().shift(offset);
            if (!sameRoom(from, at) || !loaded(from.getWorld(), box) || entity.wouldCollideUsing(box)) return false;
        }
        return true;
    }
}
