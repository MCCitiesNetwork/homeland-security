package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.HashMap;
import java.util.Map;

/**
 * Configuration for the jail history menu.
 * Shows paginated history of jail events (jailed and released).
 * <p>
 * Available placeholders:
 * <ul>
 *   <li>{@code %player_name%} - The name of the criminal player</li>
 *   <li>{@code %current_page%} - The current page number (1-based)</li>
 *   <li>{@code %total_pages%} - The total number of pages</li>
 * </ul>
 */
@Configurable(name = "GeneratedJailHistoryMenuConfig")
public class JailHistoryMenuConfig implements DialogConfig {

	@ConfigValue(fieldName = "menu-title-minimessage", comment = "The MiniMessage title of the menu. Placeholders: %player_name%")
	private final String menuTitleMiniMessage;

	@ConfigValue(fieldName = "menu-title-width", comment = "Width of the menu title in pixels")
	private final int menuTitleWidth;

	@ConfigValue(fieldName = "player-name-minimessage", comment = "Label showing the player name. Placeholders: %player_name%")
	private final String playerNameMiniMessage;

	@ConfigValue(fieldName = "player-name-width", comment = "Width of the player name label in pixels")
	private final int playerNameWidth;

	@ConfigValue(fieldName = "no-jail-history-message-minimessage", comment = "Message shown when there is no jail history")
	private final String noJailHistoryMessageMiniMessage;

	@ConfigValue(fieldName = "jail-event-minimessage", comment = "One row in the list: enough to tell the events apart and pick one, no more. Everything else is on the screen the row opens, which is what clicking it is for - a row that already says it all is a row nobody has any reason to click. Placeholders: %event_type%, %date%, %actor%, %reason%, %region%, %sentence%, %remaining% (live countdown, or Finished)")
	private final String jailEventMiniMessage;

	@ConfigValue(fieldName = "jail-event-width", comment = "Width of each jail event button in pixels")
	private final int jailEventWidth;

	@ConfigValue(fieldName = "page-info-minimessage", comment = "Page information text. Placeholders: %current_page%, %total_pages%")
	private final String pageInfoMiniMessage;

	@ConfigValue(fieldName = "page-info-width", comment = "Width of the page info text in pixels")
	private final int pageInfoWidth;

	@ConfigValue(fieldName = "previous-page-button-minimessage", comment = "Text for the previous page button")
	private final String previousPageButtonMiniMessage;

	@ConfigValue(fieldName = "previous-page-button-width", comment = "Width of the previous page button in pixels")
	private final int previousPageButtonWidth;

	@ConfigValue(fieldName = "next-page-button-minimessage", comment = "Text for the next page button")
	private final String nextPageButtonMiniMessage;

	@ConfigValue(fieldName = "next-page-button-width", comment = "Width of the next page button in pixels")
	private final int nextPageButtonWidth;

	@ConfigValue(fieldName = "back-button-minimessage", comment = "Text for the back button (returns to criminal record)")
	private final String backButtonMiniMessage;

	@ConfigValue(fieldName = "back-button-width", comment = "Width of the back button in pixels")
	private final int backButtonWidth;

	protected final Map<String, String> placeholders;

	public JailHistoryMenuConfig(
			@NotNull String menuTitleMiniMessage, @Range(from = 1, to = 1024) int menuTitleWidth,
			@NotNull String playerNameMiniMessage, @Range(from = 1, to = 1024) int playerNameWidth,
			@NotNull String noJailHistoryMessageMiniMessage,
			@NotNull String jailEventMiniMessage, @Range(from = 1, to = 1024) int jailEventWidth,
			@NotNull String pageInfoMiniMessage, @Range(from = 1, to = 1024) int pageInfoWidth,
			@NotNull String previousPageButtonMiniMessage, @Range(from = 1, to = 1024) int previousPageButtonWidth,
			@NotNull String nextPageButtonMiniMessage, @Range(from = 1, to = 1024) int nextPageButtonWidth,
			@NotNull String backButtonMiniMessage, @Range(from = 1, to = 1024) int backButtonWidth,
			@NotNull Map<String, String> placeholders
	) {
		this.menuTitleMiniMessage = menuTitleMiniMessage;
		this.menuTitleWidth = menuTitleWidth;
		this.playerNameMiniMessage = playerNameMiniMessage;
		this.playerNameWidth = playerNameWidth;
		this.noJailHistoryMessageMiniMessage = noJailHistoryMessageMiniMessage;
		this.jailEventMiniMessage = jailEventMiniMessage;
		this.jailEventWidth = jailEventWidth;
		this.pageInfoMiniMessage = pageInfoMiniMessage;
		this.pageInfoWidth = pageInfoWidth;
		this.previousPageButtonMiniMessage = previousPageButtonMiniMessage;
		this.previousPageButtonWidth = previousPageButtonWidth;
		this.nextPageButtonMiniMessage = nextPageButtonMiniMessage;
		this.nextPageButtonWidth = nextPageButtonWidth;
		this.backButtonMiniMessage = backButtonMiniMessage;
		this.backButtonWidth = backButtonWidth;
		this.placeholders = placeholders;
	}

	public JailHistoryMenuConfig(@NotNull GeneratedJailHistoryMenuConfig config, @NotNull Map<String, String> placeholders) {
		this(
				config.getMenuTitleMiniMessage(),
				config.getMenuTitleWidth(),
				config.getPlayerNameMiniMessage(),
				config.getPlayerNameWidth(),
				config.getNoJailHistoryMessageMiniMessage(),
				config.getJailEventMiniMessage(),
				config.getJailEventWidth(),
				config.getPageInfoMiniMessage(),
				config.getPageInfoWidth(),
				config.getPreviousPageButtonMiniMessage(),
				config.getPreviousPageButtonWidth(),
				config.getNextPageButtonMiniMessage(),
				config.getNextPageButtonWidth(),
				config.getBackButtonMiniMessage(),
				config.getBackButtonWidth(),
				placeholders
		);
	}

	@Override
	public @NotNull Component title() {
		return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
	}

	public @Range(from = 1, to = 1024) int getMenuTitleWidth() {
		return menuTitleWidth;
	}

	public @NotNull Component getPlayerName() {
		return MiniMessageUtil.parseOrPlain(playerNameMiniMessage, placeholders);
	}

	public @Range(from = 1, to = 1024) int getPlayerNameWidth() {
		return playerNameWidth;
	}

	public @NotNull Component getNoJailHistoryMessage() {
		return MiniMessageUtil.parseOrPlain(noJailHistoryMessageMiniMessage, placeholders);
	}

	public @NotNull Component getJailEvent() {
		return MiniMessageUtil.parseOrPlain(jailEventMiniMessage, placeholders);
	}

	/**
	 * Renders one jail event row, merging the menu-level placeholders with the per-event ones
	 * ({@code %event_type%}, {@code %date%}, {@code %actor%}, {@code %reason%}, {@code %region%},
	 * {@code %sentence%}).
	 */
	public @NotNull Component getJailEvent(@NotNull Map<String, String> eventPlaceholders) {
		Map<String, String> merged = new HashMap<>(placeholders);
		merged.putAll(eventPlaceholders);
		return MiniMessageUtil.parseOrPlain(jailEventMiniMessage, merged);
	}

	public @Range(from = 1, to = 1024) int getJailEventWidth() {
		return jailEventWidth;
	}

	public @NotNull Component getPageInfo() {
		return MiniMessageUtil.parseOrPlain(pageInfoMiniMessage, placeholders);
	}

	public @Range(from = 1, to = 1024) int getPageInfoWidth() {
		return pageInfoWidth;
	}

	public @NotNull Component getPreviousPageButton() {
		return MiniMessageUtil.parseOrPlain(previousPageButtonMiniMessage, placeholders);
	}

	public @Range(from = 1, to = 1024) int getPreviousPageButtonWidth() {
		return previousPageButtonWidth;
	}

	public @NotNull Component getNextPageButton() {
		return MiniMessageUtil.parseOrPlain(nextPageButtonMiniMessage, placeholders);
	}

	public @Range(from = 1, to = 1024) int getNextPageButtonWidth() {
		return nextPageButtonWidth;
	}

	public @NotNull Component getBackButton() {
		return MiniMessageUtil.parseOrPlain(backButtonMiniMessage, placeholders);
	}

	public @Range(from = 1, to = 1024) int getBackButtonWidth() {
		return backButtonWidth;
	}

	// Getters for raw values
	public String getMenuTitleMiniMessage() { return menuTitleMiniMessage; }
	public String getPlayerNameMiniMessage() { return playerNameMiniMessage; }
	public String getNoJailHistoryMessageMiniMessage() { return noJailHistoryMessageMiniMessage; }
	public String getJailEventMiniMessage() { return jailEventMiniMessage; }
	public String getPageInfoMiniMessage() { return pageInfoMiniMessage; }
	public String getPreviousPageButtonMiniMessage() { return previousPageButtonMiniMessage; }
	public String getNextPageButtonMiniMessage() { return nextPageButtonMiniMessage; }
	public String getBackButtonMiniMessage() { return backButtonMiniMessage; }
}

