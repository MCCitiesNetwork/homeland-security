package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue.CorpseClueMenuConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Configuration for the corpse clue detail menu opened from a row of the murder investigation clue
 * list menu. Title, clue name, clue description and corpse head display all come from the inherited
 * corpse clue menu keys; this config only adds the button that returns to the clue list.
 * <p>
 * Available placeholders (pre-bound per clue by the clue list menu):
 * <ul>
 *   <li>{@code %investigation_title%} - The title of the investigation the clue belongs to</li>
 *   <li>{@code %victim_name%} - The resolved name of the victim of that investigation</li>
 *   <li>{@code %clue_name%} - The display name of the clue</li>
 *   <li>{@code %clue_description%} - The description of the clue</li>
 *   <li>{@code %clue_type%} - The type of the clue</li>
 *   <li>{@code %location%} - The block coordinates of the clue, formatted as x, y, z</li>
 * </ul>
 * The owner info line is the exception: {@code %owner_name%} is bound by the menu itself when the
 * body is rendered, not by these placeholders.
 */
@Configurable(name = "GeneratedInvestigationCorpseClueMenuConfig")
public class InvestigationCorpseClueMenuConfig extends CorpseClueMenuConfig {

    @ConfigValue(fieldName = "back-button-minimessage", comment = "Text for the back button that returns to the clue list. Placeholders: %investigation_title%, %victim_name%, %clue_name%, %clue_description%, %clue_type%, %location%")
    private final String backButtonMiniMessage;

    @ConfigValue(fieldName = "back-button-width", comment = "Width of the back button in pixels")
    private final int backButtonWidth;

    public InvestigationCorpseClueMenuConfig(
            @NotNull String clueName,
            @NotNull String clueDescription,
            @Range(from = 1, to = 1024) int clueTitleWidth,
            @Range(from = 1, to = 1024) int clueDescriptionWidth,
            @NotNull String ownerInfo,
            @NotNull String title,
            @Range(from = 1, to = 256) int corpseHeadDisplayHeight,
            @Range(from = 1, to = 256) int corpseHeadDisplayWidth,
            @NotNull String backButtonMiniMessage,
            @Range(from = 1, to = 1024) int backButtonWidth,
            @NotNull Map<String, String> placeholders
    ) {
        super(
                clueName,
                clueDescription,
                clueTitleWidth,
                clueDescriptionWidth,
                ownerInfo,
                title,
                corpseHeadDisplayHeight,
                corpseHeadDisplayWidth,
                placeholders
        );
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
    }

    public InvestigationCorpseClueMenuConfig(@NotNull GeneratedInvestigationCorpseClueMenuConfig config, @NotNull Map<String, String> placeholders) {
        super(
                config.getClueNameMiniMessage(),
                config.getClueDescriptionMiniMessage(),
                config.getClueTitleWidth(),
                config.getClueDescriptionWidth(),
                config.getOwnerInfoMiniMessage(),
                config.getClueMenuTitleMiniMessage(),
                config.getCorpseHeadDisplayHeight(),
                config.getCorpseHeadDisplayWidth(),
                placeholders
        );
        this.backButtonMiniMessage = config.getBackButtonMiniMessage();
        this.backButtonWidth = config.getBackButtonWidth();
    }

    public @NotNull Component getBackButton() {
        return MiniMessageUtil.parseOrPlain(backButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getBackButtonWidth() {
        return backButtonWidth;
    }
}
