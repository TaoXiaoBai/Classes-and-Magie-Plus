package fr.cykalos.cykclasses.skill.runtime;

import fr.cykalos.cykclasses.CykClasses;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Boss;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.logging.Level;

/** Main-thread, plugin-scoped leases. Phase lookup may also be read by asynchronous placeholders. */
public final class SkillRuntime implements Listener, AutoCloseable {
    private record Key(UUID owner, String id) {}
    private record Lease(long end, Location point, Runnable cleanup, Predicate<Player> tick,
                         Runnable expire, UUID victim, Predicate<Loss> loss) {}
    private record Phase(long end, Predicate<Player> action) {}
    private record Focus(UUID owner, UUID previous, long end, boolean forget, boolean stop) {}
    public record Loss(Player victim, LivingEntity source, double amount, boolean melee) {}

    private final CykClasses plugin;
    private final SkillSpace space;
    private final DungeonRoster roster;
    private static final String TEMP = "cam_skill_display";
    private final Set<UUID> displays = new HashSet<>();
    private final BukkitTask task;
    private volatile long tick;
    private final Map<Key, Lease> leases = new LinkedHashMap<>();
    private final Map<Key, Mark<?>> marks = new HashMap<>();
    private long serial;

    /** Owner + slot is unique. An old callback can never consume the replacement cast. */
    public static final class Mark<T> {
        public final UUID owner, host;
        public final String skill;
        public final long cast, start, end;
        public final T value;
        private boolean reserved;

        private Mark(Player owner, Entity host, String skill, long cast, long start, long end, T value) {
            this.owner = owner.getUniqueId();
            this.host = host.getUniqueId();
            this.skill = skill;
            this.cast = cast;
            this.start = start;
            this.end = end;
            this.value = value;
        }
    }

    public long now() { return tick; }

    public <T> Mark<T> mark(Player owner, String slot, Entity host, String skill, int ticks, T value, Runnable cleanup) {
        Key key = new Key(owner.getUniqueId(), slot);
        Mark<T> mark = new Mark<>(owner, host, skill, ++serial, tick, end(ticks), java.util.Objects.requireNonNull(value));
        marks.put(key, mark);
        install(owner, slot, new Lease(mark.end, null, () -> {
            marks.remove(key, mark);
            safe(cleanup);
        }, p -> host.isValid() && !host.isDead() && sameRoom(p.getLocation(), host.getLocation()), null,
                host instanceof Player ? mark.host : null, null));
        return mark;
    }

    @SuppressWarnings("unchecked")
    public <T> Mark<T> mark(Player owner, String slot, Class<T> type) {
        Mark<?> mark = marks.get(new Key(owner.getUniqueId(), slot));
        if (mark == null || mark.reserved || mark.end <= tick || !type.isInstance(mark.value)) return null;
        Entity host = Bukkit.getEntity(mark.host);
        return alive(owner) && host != null && host.isValid() && !host.isDead()
                && sameRoom(owner.getLocation(), host.getLocation()) ? (Mark<T>) mark : null;
    }

    public boolean consume(Player owner, String slot, Mark<?> mark, java.util.function.BooleanSupplier apply) {
        if (mark == null || mark(owner, slot, Object.class) != mark) return false;
        mark.reserved = true;
        try {
            if (!apply.getAsBoolean()) return false;
            if (marks.get(new Key(owner.getUniqueId(), slot)) == mark) remove(owner, slot);
            return true;
        } finally { mark.reserved = false; }
    }
    private final Map<Key, Phase> phases = new ConcurrentHashMap<>();
    private final Set<Key> casting = new HashSet<>();
    private final Map<UUID, Focus> focus = new HashMap<>();
    private final Map<UUID, ArrayDeque<Long>> control = new HashMap<>();
    private final Map<UUID, Long> protectedUntil = new HashMap<>();
    private final Map<UUID, Long> combatUntil = new ConcurrentHashMap<>();
    private final Map<UUID, Pending> pending = new LinkedHashMap<>();
    private static final Set<String> DUNGEON_BOSSES = Set.of("TownDunOldGatekeeper", "TownDunMoldGolem", "TownDunSiftWarden");

    public SkillRuntime(CykClasses plugin) {
        this.plugin = plugin;
        this.space = new SkillSpace(plugin);
        this.roster = new DungeonRoster(plugin.getLogger());
        for (var world : Bukkit.getWorlds()) sweep(world.getEntitiesByClass(org.bukkit.entity.Display.class));
        Bukkit.getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::pulse, 1L, 1L);
    }

    public boolean sameRoom(Location from, Location to) { return space.sameRoom(from, to); }

    /** Optional visual only. All first-batch anchors use particles and need no entity. */
    public void display(Player owner, String id, org.bukkit.entity.Display visual, int ticks) {
        visual.setPersistent(false);
        visual.addScoreboardTag(TEMP);
        displays.add(visual.getUniqueId());
        put(owner, id, visual.getLocation(), ticks, () -> {
            displays.remove(visual.getUniqueId());
            visual.remove();
        });
    }

    @EventHandler public void loaded(org.bukkit.event.world.EntitiesLoadEvent event) { sweep(event.getEntities()); }

    private void sweep(Iterable<? extends Entity> entities) {
        for (Entity e : entities) {
            if (e instanceof org.bukkit.entity.Display && e.getScoreboardTags().contains(TEMP)
                    && !displays.contains(e.getUniqueId())) e.remove();
        }
    }
    public boolean inRoom(Player player) { return space.inRoom(player.getLocation()); }
    public boolean visible(Location from, Location to, double range) { return space.visible(from, to, range); }
    public boolean canMove(LivingEntity entity, Location to, double range) {
        return !boss(entity) && space.canMove(entity, to, range);
    }
    public boolean move(LivingEntity entity, Location to, double range) {
        return canMove(entity, to, range) && entity.teleport(to);
    }

    public boolean canLand(LivingEntity entity, Location to, double range) {
        return canMove(entity, to, range) && space.safeLanding(entity, to);
    }

    public boolean land(LivingEntity entity, Location to, double range) {
        return canLand(entity, to, range) && entity.teleport(to);
    }

    private static final String MOVEMENT = "@guard_movement";

    public void guardMovement(Player player, int ticks) {
        put(player, MOVEMENT, player.getLocation(), ticks, null);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void guard(PlayerMoveEvent event) {
        if (event instanceof PlayerTeleportEvent || !event.hasChangedBlock()) return;
        Lease guard = leases.get(new Key(event.getPlayer().getUniqueId(), MOVEMENT));
        if (guard != null && !sameRoom(guard.point, event.getTo())) {
            event.setCancelled(true);
            event.getPlayer().setVelocity(new org.bukkit.util.Vector());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void teleport(PlayerTeleportEvent event) {
        remove(event.getPlayer(), MOVEMENT);
        doorway(event);
    }

    private static boolean alive(Player p) {
        return p != null && p.isOnline() && !p.isDead() && p.isValid() && p.getGameMode() != GameMode.SPECTATOR;
    }

    public boolean ally(Player owner, Entity target) {
        return target instanceof Player p && alive(owner) && alive(p) && !p.hasMetadata("NPC")
                && plugin.combat().sameTrial(owner, p)
                && (owner.equals(p) || plugin.parties().sameParty(owner, p)) && sameRoom(owner.getLocation(), p.getLocation());
    }

    private String mythic(Entity e) {
        return plugin.mythic() == null ? "" : plugin.mythic().info(e).map(info -> info.internalName()).orElse("");
    }

    public boolean boss(Entity e) {
        if (e instanceof Boss || e.getScoreboardTags().contains("cam_boss")) return true;
        String id = mythic(e);
        return id.startsWith("TownBoss") || id.equals("TownTrialKeeper") || DUNGEON_BOSSES.contains(id)
                || plugin.getConfig().getStringList("skill-runtime.bosses").contains(id)
                || space.inRoom(e.getLocation()) && roster.status(null, e) == DungeonRoster.Status.BOSS;
    }

    public boolean enemy(Player owner, Entity target) {
        if (!(target instanceof Mob mob) || !alive(owner) || !mob.isValid() || mob.isDead() || mob.isInvulnerable()
                || mob.hasMetadata("NPC") || mob instanceof Tameable tame && tame.isTamed()
                || !plugin.combat().sameTrial(owner, mob) || !sameRoom(owner.getLocation(), mob.getLocation())) return false;
        if (space.inRoom(mob.getLocation())) {
            switch (roster.status(owner, mob)) {
                case STALE -> { return false; }
                case MEMBER, BOSS -> { return true; }
                case UNMARKED -> { }
            }
        }
        return mob instanceof Enemy || !mythic(mob).isEmpty() || boss(mob) || mob.getScoreboardTags().contains("cam_enemy");
    }

    public boolean ordinary(Player owner, Entity target) { return enemy(owner, target) && !boss(target); }

    /** Strict provenance for route-only attack reactions. Legacy basicAttack stays unchanged. */
    public boolean nativeMob(Entity entity) {
        return entity instanceof Mob && (plugin.mythic() == null || plugin.mythic().confirmedNonMythic(entity));
    }

    /** Unknown Mythic skill damage can look like a normal melee hit. Fail closed. */
    public boolean basicAttack(Player owner, LivingEntity source, EntityDamageEvent event) {
        if (!ordinary(owner, source) || !mythic(source).isEmpty()) return false;
        return event instanceof EntityDamageByEntityEvent hit && switch (hit.getCause()) {
            case ENTITY_ATTACK -> hit.getDamager().equals(source);
            case PROJECTILE -> hit.getDamager() instanceof org.bukkit.entity.AbstractArrow arrow
                    && source.equals(arrow.getShooter());
            default -> false;
        };
    }

    public List<Mob> nearby(Player owner, Location center, double radius) {
        if (!(radius > 0 && radius <= 128) || !sameRoom(owner.getLocation(), center)) return List.of();
        return center.getNearbyLivingEntities(radius).stream().filter(e -> enemy(owner, e)).map(Mob.class::cast)
                .filter(e -> e.getLocation().distanceSquared(center) <= radius * radius)
                .filter(e -> visible(center.clone().add(0, 0.1, 0), e.getEyeLocation(), radius + 3))
                .sorted(Comparator.comparingDouble(e -> e.getLocation().distanceSquared(center))).toList();
    }

    public LivingEntity aim(Player owner, double range, Predicate<LivingEntity> filter) {
        return aim(owner, owner.getEyeLocation(), owner.getEyeLocation().getDirection(), range, filter);
    }

    public LivingEntity aim(Player owner, Location from, org.bukkit.util.Vector dir, double range, Predicate<LivingEntity> filter) {
        if (!(range > 0 && range <= 128) || !(dir.lengthSquared() > 0) || !sameRoom(owner.getLocation(), from)) return null;
        var hit = from.getWorld().rayTrace(from, dir, range, FluidCollisionMode.NEVER, false, 0.15,
                e -> !e.equals(owner) && e instanceof LivingEntity l && (ally(owner, e) || enemy(owner, e)) && filter.test(l));
        if (hit == null || !(hit.getHitEntity() instanceof LivingEntity victim)) return null;
        return visible(from, hit.getHitPosition().toLocation(from.getWorld()), range + 1e-5) ? victim : null;
    }

    public void touchCombat(Player p) {
        // Loadout exclusion only. Mana regeneration retains the original profile combat clock.
        combatUntil.put(p.getUniqueId(), System.currentTimeMillis() + 10_000L);
    }

    public boolean inCombat(Player p) {
        return inCombat(p.getUniqueId());
    }

    public boolean inCombat(UUID id) {
        var profile = plugin.profiles().getIfLoaded(id);
        long now = System.currentTimeMillis();
        return now < combatUntil.getOrDefault(id, 0L) || profile != null && now - profile.getLastCombat() < 10_000L;
    }

    public boolean claimProtection(Player p) {
        if (!alive(p) || protectedUntil.getOrDefault(p.getUniqueId(), 0L) > tick) return false;
        protectedUntil.put(p.getUniqueId(), tick + 160);
        return true;
    }

    /** Reserve before nested damage events, release if no protection was delivered. */
    public boolean claimProtection(Player p, java.util.function.BooleanSupplier apply) {
        if (!claimProtection(p)) return false;
        boolean delivered = false;
        try {
            delivered = apply.getAsBoolean();
            return delivered;
        } finally {
            if (!delivered) protectedUntil.remove(p.getUniqueId(), tick + 160);
        }
    }

    private long end(int ticks) {
        if (ticks < 1) throw new IllegalArgumentException("duration must be positive");
        return tick + ticks;
    }

    public void phase(Player p, String id, int ticks, Predicate<Player> action) {
        Key k = new Key(p.getUniqueId(), id);
        if (!casting.contains(k)) phases.put(k, new Phase(end(ticks), action));
    }

    public long phaseRemaining(Player p, String id) {
        Phase phase = phases.get(new Key(p.getUniqueId(), id));
        return phase == null ? 0 : Math.max(0, Math.ceilDiv(phase.end - tick, 20L));
    }

    public boolean hasPhase(Player p, String id) { return phaseRemaining(p, id) > 0; }
    public boolean hasPhase(UUID owner, String id) {
        Phase phase = phases.get(new Key(owner, id));
        return phase != null && phase.end > tick;
    }
    public void cancelPhase(Player p, String id) { phases.remove(new Key(p.getUniqueId(), id)); }

    public boolean usePhase(Player p, String id) {
        Key k = new Key(p.getUniqueId(), id);
        Phase phase = phases.get(k);
        if (phase == null || phase.end <= tick || !alive(p) || !casting.add(k)) return false;
        try {
            if (!phase.action.test(p)) return false;
            phases.remove(k, phase);
            touchCombat(p);
            return true;
        } finally {
            casting.remove(k);
        }
    }

    private void install(Player p, String id, Lease lease) {
        Key k = new Key(p.getUniqueId(), id);
        Lease old = leases.put(k, lease);
        if (old != null) safe(old.cleanup);
    }

    public void put(Player owner, String id, Location at, int ticks, Runnable cleanup) {
        install(owner, id, new Lease(end(ticks), at.clone(), cleanup, null, null, null, null));
    }

    public void window(Player owner, String id, int ticks, Predicate<Player> onTick, Runnable onExpire) {
        install(owner, id, new Lease(end(ticks), null, null, onTick, onExpire, null, null));
    }

    public void loss(Player owner, String id, Player target, int ticks, Predicate<Loss> callback) {
        install(owner, id, new Lease(end(ticks), null, null, null, null, target.getUniqueId(), callback));
    }

    public boolean active(Player owner, String id) { return leases.containsKey(new Key(owner.getUniqueId(), id)); }
    public Location point(Player owner, String id) {
        Lease lease = leases.get(new Key(owner.getUniqueId(), id));
        return lease == null || lease.point == null ? null : lease.point.clone();
    }

    public void remove(Player owner, String id) {
        Lease lease = leases.remove(new Key(owner.getUniqueId(), id));
        if (lease != null) safe(lease.cleanup);
    }

    private void safe(Runnable action) {
        if (action == null) return;
        try { action.run(); }
        catch (RuntimeException e) { plugin.getLogger().log(Level.SEVERE, "Skill callback failed", e); }
    }

    public boolean taunt(Player owner, Mob mob, int ticks) { return focus(owner, mob, ticks, false, false); }
    public boolean forget(Player owner, Mob mob, int ticks) { return focus(owner, mob, ticks, true, false); }
    public boolean stop(Player owner, Mob mob, int ticks) { return focus(owner, mob, ticks, true, true); }

    private boolean focus(Player p, Mob mob, int ticks, boolean forget, boolean stop) {
        if (!ordinary(p, mob) || ticks < 1 || !visible(p.getEyeLocation(), mob.getEyeLocation(), 128)) return false;
        UUID id = mob.getUniqueId();
        if (focus.containsKey(id)) return false;
        if (stop) {
            ArrayDeque<Long> history = control.computeIfAbsent(id, k -> new ArrayDeque<>());
            ticks = Math.min(ticks, 40 - history.size());
            if (ticks <= 0) return false;
        }
        LivingEntity previous = mob.getTarget();
        LivingEntity desired = forget ? null : p;
        mob.setTarget(desired);
        if (!java.util.Objects.equals(mob.getTarget(), desired)) return false;
        focus.put(id, new Focus(p.getUniqueId(), previous == null ? null : previous.getUniqueId(), end(ticks), forget, stop));
        if (forget) mob.getPathfinder().stopPathfinding();
        if (stop) control.get(id).addLast(tick);
        return true;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void target(EntityTargetLivingEntityEvent event) {
        Focus state = focus.get(event.getEntity().getUniqueId());
        if (state == null) return;
        LivingEntity desired = state.forget ? null : Bukkit.getPlayer(state.owner);
        if (!java.util.Objects.equals(desired, event.getTarget())) event.setCancelled(true);
    }

    public void releaseForget(Player owner, Mob mob) {
        Focus state = focus.get(mob.getUniqueId());
        if (state != null && state.owner.equals(owner.getUniqueId()) && state.forget && !state.stop) {
            release(mob.getUniqueId());
        }
    }

    private void release(UUID id) {
        Focus state = focus.remove(id);
        if (state == null || !(Bukkit.getEntity(id) instanceof Mob mob) || mob.isDead() || boss(mob)) return;
        LivingEntity current = mob.getTarget();
        if (current != null && !current.getUniqueId().equals(state.owner)) return;
        Entity old = state.previous == null ? null : Bukkit.getEntity(state.previous);
        mob.setTarget(old instanceof LivingEntity l && l.isValid() && !l.isDead() && sameRoom(mob.getLocation(), l.getLocation()) ? l : null);
    }

    private void updateFocus(UUID id, Focus state) {
        Player owner = Bukkit.getPlayer(state.owner);
        if (tick >= state.end || !(Bukkit.getEntity(id) instanceof Mob mob) || !ordinary(owner, mob)) {
            release(id);
            return;
        }
        LivingEntity desired = state.forget ? null : owner;
        if (!java.util.Objects.equals(mob.getTarget(), desired)) mob.setTarget(desired);
        if (state.stop) {
            control.computeIfAbsent(id, k -> new ArrayDeque<>()).addLast(tick);
            mob.getPathfinder().stopPathfinding();
            mob.setVelocity(mob.getVelocity().setX(0).setZ(0));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onStoppedAttack(EntityDamageByEntityEvent event) {
        Focus state = focus.get(event.getDamager().getUniqueId());
        if (state != null && state.stop) event.setCancelled(true);
    }

    // Capture the listeners active at impact, never a replacement installed later in the tick.
    private record Pending(Player victim, LivingEntity source, EntityDamageEvent event, double before, Map<Key, Lease> callbacks) {}

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void damage(EntityDamageEvent event) {
        LivingEntity source = null;
        if (event instanceof EntityDamageByEntityEvent attack) {
            if (attack.getDamager() instanceof LivingEntity l) source = l;
            else if (attack.getDamager() instanceof Projectile arrow && arrow.getShooter() instanceof LivingEntity l) source = l;
            if (source instanceof Player attacker) touchCombat(attacker);
        }
        if (!(event.getEntity() instanceof Player victim)) return;
        UUID id = victim.getUniqueId();
        settle(pending.remove(id)); // previous hit already applied; don't merge two hits from the same tick
        if (event instanceof EntityDamageByEntityEvent) touchCombat(victim);
        if (event.getFinalDamage() <= 0 || leases.isEmpty()) return;
        Map<Key, Lease> callbacks = new LinkedHashMap<>();
        leases.forEach((key, lease) -> { if (lease.loss != null && id.equals(lease.victim)) callbacks.put(key, lease); });
        if (!callbacks.isEmpty()) pending.put(id, new Pending(victim, source, event, victim.getHealth(), callbacks));
    }

    private void settle(Pending hit) {
        if (hit == null || hit.event.isCancelled() || !alive(hit.victim)) return;
        double lost = Math.min(hit.event.getFinalDamage(), hit.before - hit.victim.getHealth());
        if (!(lost > 0) || hit.event.getFinalDamage() >= hit.before) return;
        Loss loss = new Loss(hit.victim, hit.source, lost, hit.event.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK);
        hit.callbacks.forEach((key, lease) -> {
            Player owner = Bukkit.getPlayer(key.owner);
            if (leases.get(key) != lease || !alive(owner) || !basicAttack(owner, hit.source, hit.event)) return;
            safe(() -> { if (lease.loss.test(loss)) leases.remove(key, lease); });
        });
    }

    private void pulse() {
        tick++;
        for (UUID id : List.copyOf(pending.keySet())) settle(pending.remove(id));
        phases.entrySet().removeIf(e -> e.getValue().end <= tick);
        protectedUntil.values().removeIf(end -> end <= tick);
        if (tick % 20 == 0) combatUntil.values().removeIf(end -> end <= System.currentTimeMillis());
        control.values().removeIf(history -> {
            while (!history.isEmpty() && history.peekFirst() <= tick - 120) history.removeFirst();
            return history.isEmpty();
        });
        for (var entry : new ArrayList<>(focus.entrySet())) safe(() -> updateFocus(entry.getKey(), entry.getValue()));
        for (var entry : new ArrayList<>(leases.entrySet())) {
            Key key = entry.getKey();
            Lease lease = entry.getValue();
            if (leases.get(key) != lease) continue;
            Player p = Bukkit.getPlayer(key.owner);
            boolean keep = alive(p);
            if (keep && lease.tick != null) {
                try { keep = lease.tick.test(p); }
                catch (RuntimeException e) {
                    keep = false;
                    plugin.getLogger().log(Level.SEVERE, "Window failed: " + key.id, e);
                }
            }
            if ((!keep || tick >= lease.end) && leases.remove(key, lease)) {
                safe(lease.cleanup);
                if (keep) safe(lease.expire);
            }
        }
    }

    @EventHandler public void quit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        var profile = plugin.profiles().getIfLoaded(id);
        if (profile != null) combatUntil.merge(id, profile.getLastCombat() + 10_000L, Math::max);
        clear(id);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void death(PlayerDeathEvent e) { clear(e.getEntity()); }
    @EventHandler public void world(PlayerChangedWorldEvent e) { clear(e.getPlayer()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void doorway(PlayerMoveEvent e) {
        if (e.hasChangedBlock() && !sameRoom(e.getFrom(), e.getTo())) clear(e.getPlayer());
    }

    public void clear(Player player) { clear(player.getUniqueId()); }
    public void clear(UUID owner) {
        pending.remove(owner);
        phases.keySet().removeIf(k -> k.owner.equals(owner));
        for (var entry : new ArrayList<>(leases.entrySet())) {
            Lease lease = entry.getValue();
            if ((owner.equals(entry.getKey().owner) || owner.equals(lease.victim)) && leases.remove(entry.getKey(), lease)) safe(lease.cleanup);
        }
        for (var entry : new ArrayList<>(focus.entrySet())) if (owner.equals(entry.getValue().owner)) release(entry.getKey());
        // Combat / protection lockouts are not buffs: disconnecting must not reset them.
    }

    public void clearAll() {
        reset();
        space.reload(plugin);
    }

    private void reset() {
        pending.clear();
        phases.clear();
        var old = List.copyOf(leases.values());
        leases.clear();
        for (Lease lease : old) safe(lease.cleanup);
        for (UUID id : List.copyOf(focus.keySet())) release(id);
        control.clear();
        protectedUntil.clear();
    }

    @Override public void close() {
        task.cancel();
        HandlerList.unregisterAll(this);
        reset();
        combatUntil.clear();
    }
}
