package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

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
public class JailHistoryMenuConfig implements DialogConfig {

	private final String menuTitleMiniMessage;

	private final int menuTitleWidth;

	private final String playerNameMiniMessage;

	private final int playerNameWidth;

	private final String noJailHistoryMessageMiniMessage;

	private final String jailEventMiniMessage;

	private final int jailEventWidth;

	private final String pageInfoMiniMessage;

	private final int pageInfoWidth;

	private final String previousPageButtonMiniMessage;

	private final int previousPageButtonWidth;

	private final String nextPageButtonMiniMessage;

	private final int nextPageButtonWidth;

	private final String backButtonMiniMessage;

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

	public JailHistoryMenuConfig(@NotNull JailHistoryMenuSettings settings, @NotNull Map<String, String> placeholders) {
		this(
				settings.menuTitleMiniMessage(),
				settings.menuTitleWidth(),
				settings.playerNameMiniMessage(),
				settings.playerNameWidth(),
				settings.noJailHistoryMessageMiniMessage(),
				settings.jailEventMiniMessage(),
				settings.jailEventWidth(),
				settings.pageInfoMiniMessage(),
				settings.pageInfoWidth(),
				settings.previousPageButtonMiniMessage(),
				settings.previousPageButtonWidth(),
				settings.nextPageButtonMiniMessage(),
				settings.nextPageButtonWidth(),
				settings.backButtonMiniMessage(),
				settings.backButtonWidth(),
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

