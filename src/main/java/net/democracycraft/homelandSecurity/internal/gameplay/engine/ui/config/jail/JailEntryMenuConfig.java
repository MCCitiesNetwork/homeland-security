package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Configuration for the jail entry detail menu: the full data of a single jail history event,
 * opened from a row of the jail history menu.
 * <p>
 * Available placeholders (pre-bound per entry):
 * <ul>
 *   <li>{@code %player_name%} - The name of the criminal player</li>
 *   <li>{@code %event_type%} - JAIL or RELEASE</li>
 *   <li>{@code %date%} - When the event happened</li>
 *   <li>{@code %actor%} - Who caused the event (resolved username or system identifier)</li>
 *   <li>{@code %reason%} - The recorded reason</li>
 *   <li>{@code %region%} - The jail region identifier</li>
 *   <li>{@code %sentence%} - The formatted sentence length</li>
 *   <li>{@code %remaining%} - Live remaining time while the sentence is active, Finished otherwise</li>
 * </ul>
 */
public class JailEntryMenuConfig implements DialogConfig {

	private final String menuTitleMiniMessage;

	private final String entryDetailMiniMessage;

	private final int entryDetailWidth;

	private final String auditButtonMiniMessage;

	private final int auditButtonWidth;

	private final String backButtonMiniMessage;

	private final int backButtonWidth;

	protected final Map<String, String> placeholders;

	public JailEntryMenuConfig(
			@NotNull String menuTitleMiniMessage,
			@NotNull String entryDetailMiniMessage, @Range(from = 1, to = 1024) int entryDetailWidth,
			@NotNull String auditButtonMiniMessage, @Range(from = 1, to = 1024) int auditButtonWidth,
			@NotNull String backButtonMiniMessage, @Range(from = 1, to = 1024) int backButtonWidth,
			@NotNull Map<String, String> placeholders
	) {
		this.menuTitleMiniMessage = menuTitleMiniMessage;
		this.entryDetailMiniMessage = entryDetailMiniMessage;
		this.entryDetailWidth = entryDetailWidth;
		this.auditButtonMiniMessage = auditButtonMiniMessage;
		this.auditButtonWidth = auditButtonWidth;
		this.backButtonMiniMessage = backButtonMiniMessage;
		this.backButtonWidth = backButtonWidth;
		this.placeholders = placeholders;
	}

	public JailEntryMenuConfig(@NotNull JailEntryMenuSettings settings, @NotNull Map<String, String> placeholders) {
		this(
				settings.menuTitleMiniMessage(),
				settings.entryDetailMiniMessage(),
				settings.entryDetailWidth(),
				settings.auditButtonMiniMessage(),
				settings.auditButtonWidth(),
				settings.backButtonMiniMessage(),
				settings.backButtonWidth(),
				placeholders
		);
	}

	@Override
	public @NotNull Component title() {
		return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
	}

	public @NotNull Component getEntryDetail() {
		return MiniMessageUtil.parseOrPlain(entryDetailMiniMessage, placeholders);
	}

	public @Range(from = 1, to = 1024) int getEntryDetailWidth() {
		return entryDetailWidth;
	}

	public @NotNull Component getAuditButton() {
		return MiniMessageUtil.parseOrPlain(auditButtonMiniMessage, placeholders);
	}

	public @Range(from = 1, to = 1024) int getAuditButtonWidth() {
		return auditButtonWidth;
	}

	public @NotNull Component getBackButton() {
		return MiniMessageUtil.parseOrPlain(backButtonMiniMessage, placeholders);
	}

	public @Range(from = 1, to = 1024) int getBackButtonWidth() {
		return backButtonWidth;
	}
}
