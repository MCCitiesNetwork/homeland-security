package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Event fired when a player is released from jail.
 */
public class PlayerReleasedEvent extends Event {

	private static final @NotNull HandlerList HANDLER_LIST = new HandlerList();

	private final @NotNull JailHistoryDto jailHistoryDto;
	private final @NotNull OfflinePlayer player;

	/**
	 * Constructs a new PlayerReleasedEvent.
	 *
	 * @param jailHistoryDto the jail history DTO (containing release reason)
	 * @param player         the player being released
	 */
	public PlayerReleasedEvent(@NotNull JailHistoryDto jailHistoryDto, @NotNull OfflinePlayer player) {
		this.jailHistoryDto = jailHistoryDto;
		this.player = player;
	}

	/**
	 * Gets the jail history data (contains release reason).
	 *
	 * @return the DTO
	 */
	public @NotNull JailHistoryDto jailHistory() {
		return jailHistoryDto;
	}

	/**
	 * Gets the player being released.
	 *
	 * @return the player
	 */
	public @NotNull OfflinePlayer player() {
		return player;
	}

	@Override
	public @NotNull HandlerList getHandlers() {
		return HANDLER_LIST;
	}

	public static @NotNull HandlerList getHandlerList() {
		return HANDLER_LIST;
	}
}

