package net.democracycraft.homelandSecurity.internal.gameplay.event;

import net.democracycraft.homelandSecurity.api.data.record.JailHistoryDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Event fired when a player is jailed.
 */
public class PlayerJailedEvent extends Event {

	private static final HandlerList HANDLER_LIST = new HandlerList();

	private final JailHistoryDto jailHistoryDto;
	private final Player player;
	private final Region region;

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
	public @NotNull JailHistoryDto getJailHistory() {
		return jailHistoryDto;
	}

	/**
	 * Gets the player being jailed.
	 *
	 * @return the player
	 */
	public @NotNull Player getPlayer() {
		return player;
	}

	/**
	 * Gets the jail region.
	 *
	 * @return the region
	 */
	public @NotNull Region getRegion() {
		return region;
	}

	@Override
	public @NotNull HandlerList getHandlers() {
		return HANDLER_LIST;
	}

	public static HandlerList getHandlerList() {
		return HANDLER_LIST;
	}
}

