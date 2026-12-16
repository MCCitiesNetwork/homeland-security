package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Event fired when a player is jailed.
 */
public class PlayerJailedEvent extends Event {

	private static final @NotNull HandlerList HANDLER_LIST = new HandlerList();

	private final @NotNull JailHistoryDto jailHistoryDto;
	private final @NotNull Player player;
	private final @NotNull Region region;

	/**
	 * Constructs a new PlayerJailedEvent.
	 *
	 * @param jailHistoryDto the jail history DTO
	 * @param player         the player being jailed
	 * @param region         the jail region
	 */
	public PlayerJailedEvent(@NotNull JailHistoryDto jailHistoryDto, @NotNull Player player, @NotNull Region region) {
		this.jailHistoryDto = jailHistoryDto;
		this.player = player;
		this.region = region;
	}

	/**
	 * Gets the jail history data.
	 *
	 * @return the DTO
	 */
	public @NotNull JailHistoryDto jailHistory() {
		return jailHistoryDto;
	}

	/**
	 * Gets the player being jailed.
	 *
	 * @return the player
	 */
	public @NotNull Player player() {
		return player;
	}

	/**
	 * Gets the jail region.
	 *
	 * @return the region
	 */
	public @NotNull Region region() {
		return region;
	}

	@Override
	public @NotNull HandlerList getHandlers() {
		return HANDLER_LIST;
	}

	public static @NotNull HandlerList getHandlerList() {
		return HANDLER_LIST;
	}
}

