package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Configuration for the wanted level entry detail menu: the full data of a single wanted level
 * change, opened from a row of the wanted level history menu.
 * <p>
 * Available placeholders (pre-bound per entry):
 * <ul>
 *   <li>{@code %player_name%} - The name of the criminal player</li>
 *   <li>{@code %wanted_level%} - The wanted level after the change</li>
 *   <li>{@code %previous_wanted_level%} - The wanted level before the change</li>
 *   <li>{@code %date%} - When the change happened</li>
 *   <li>{@code %officer%} - Who caused the change (resolved username or system identifier)</li>
 *   <li>{@code %reason%} - The recorded reason</li>
 *   <li>{@code %investigation%} - The linked investigation title or identifier, N/A when none</li>
 *   <li>{@code %metadata%} - The note recorded with the change, already labelled (for example
 *       {@code Victim: Steve}), N/A when the entry has none</li>
 * </ul>
 */
@Configurable(name = "GeneratedWantedEntryMenuConfig")
public class WantedEntryMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "The MiniMessage title of the menu. Placeholders: %player_name%, %date%")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "entry-detail-minimessage", comment = "Body showing the full change data. Placeholders: %player_name%, %wanted_level%, %previous_wanted_level%, %date%, %officer%, %reason%, %investigation%, %metadata% (the note recorded with the change, already labelled, e.g. Victim: Steve)")
    private final String entryDetailMiniMessage;

    @ConfigValue(fieldName = "entry-detail-width", comment = "Width of the detail body in pixels")
    private final int entryDetailWidth;

    @ConfigValue(fieldName = "audit-button-minimessage", comment = "Button that opens the audit search for this entry (its related investigations and their attacks). Only shown to the audit permission.")
    private final String auditButtonMiniMessage;

    @ConfigValue(fieldName = "audit-button-width", comment = "Width of the audit button in pixels")
    private final int auditButtonWidth;

    @ConfigValue(fieldName = "back-button-minimessage", comment = "Text for the back button (returns to the wanted level history)")
    private final String backButtonMiniMessage;

    @ConfigValue(fieldName = "back-button-width", comment = "Width of the back button in pixels")
    private final int backButtonWidth;

    protected final Map<String, String> placeholders;

    public WantedEntryMenuConfig(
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

    public WantedEntryMenuConfig(@NotNull GeneratedWantedEntryMenuConfig config, @NotNull Map<String, String> placeholders) {
        this(
                config.getMenuTitleMiniMessage(),
                config.getEntryDetailMiniMessage(),
                config.getEntryDetailWidth(),
                config.getAuditButtonMiniMessage(),
                config.getAuditButtonWidth(),
                config.getBackButtonMiniMessage(),
                config.getBackButtonWidth(),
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
