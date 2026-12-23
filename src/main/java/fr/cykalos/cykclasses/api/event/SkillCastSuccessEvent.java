package fr.cykalos.cykclasses.api.event;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/** One committed cast, not a hit. Location is captured before movement. */
public final class SkillCastSuccessEvent extends PlayerEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    // Stable field names for Denizen's internal Bukkit event bridge.
    private final Player actor;
    private final String skillId;
    private final Location origin;

    public SkillCastSuccessEvent(Player actor, String skillId, Location origin) {
        super(actor);
        this.actor = actor;
        this.skillId = skillId;
        this.origin = origin.clone();
    }

    public String getSkillId() { return skillId; }
    public Location getOrigin() { return origin.clone(); }
    @Override public @NotNull HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
