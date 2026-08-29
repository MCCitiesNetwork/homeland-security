package net.democracycraft.homelandSecurity.internal.gameplay.event;

import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Event fired when a player's wanted level changes (increase or decrease).
 */
public class WantedLevelChangedEvent extends Event {

	private static final HandlerList HANDLER_LIST = new HandlerList();

	private final WantedLevelHistoryEntryDto wantedLevelChangeDto;
	private final UUID playerUniqueIdentifier;

	/**
	 * Constructs a new WantedLevelChangedEvent.
	 *
	 * @param wantedLevelChangeDto the wanted level change DTO
	 * @param playerUniqueIdentifier               the player whose wanted level changed
	 */
	public WantedLevelChangedEvent(@NotNull WantedLevelHistoryEntryDto wantedLevelChangeDto, @NotNull UUID playerUniqueIdentifier) {
		this.wantedLevelChangeDto = wantedLevelChangeDto;
		this.playerUniqueIdentifier = playerUniqueIdentifier;
	}

	/**
	 * Gets the wanted level change data.
	 *
	 * @return the DTO
	 */
	public @NotNull WantedLevelHistoryEntryDto getWantedLevelChange() {
		return wantedLevelChangeDto;
	}

	/**
	 * Gets the player whose wanted level changed.
	 *
	 * @return the player
	 */
	public @NotNull UUID getPlayerUniqueIdentifier() {
		return playerUniqueIdentifier;
	}

	@Override
	public @NotNull HandlerList getHandlers() {
		return HANDLER_LIST;
	}

	public static HandlerList getHandlerList() {
		return HANDLER_LIST;
	}
}
