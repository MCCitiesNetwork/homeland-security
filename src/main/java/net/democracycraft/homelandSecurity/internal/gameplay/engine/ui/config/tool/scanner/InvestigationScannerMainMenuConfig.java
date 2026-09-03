package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.ToolMenuConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;

import java.util.Map;

@Configurable(name = "GeneratedInvestigationScannerMainMenuConfig")
public class InvestigationScannerMainMenuConfig extends ToolMenuConfig {
    @ConfigValue(fieldName = "carried-evidence-header-mini-message", comment = "Line above the evidence the detective is carrying. Placeholder: %count%. Leave empty for no header.")
    private final String carriedEvidenceHeaderMiniMessage;

    @ConfigValue(fieldName = "carried-evidence-line-mini-message", comment = "One line per piece of evidence carried. Placeholders: %clue_name% and %case%.")
    private final String carriedEvidenceLineMiniMessage;

    @ConfigValue(fieldName = "carried-evidence-none-mini-message", comment = "Shown instead of the list when nothing on the detective is evidence.")
    private final String carriedEvidenceNoneMiniMessage;

    @ConfigValue(fieldName = "carried-evidence-width", comment = "Width of the carried-evidence body in pixels")
    private final int carriedEvidenceWidth;

    @ConfigValue(fieldName = "analyse-button-mini-message", comment = "Button that analyses every piece of evidence carried, in one batch. One press commits the whole batch: the bench then works for a time that scales with how much was brought in, rather than paying out per click.")
    private final String analyseButtonMiniMessage;

    @ConfigValue(fieldName = "analyse-button-width", comment = "The width of the analyse button")
    private final int analyseButtonWidth;

    @ConfigValue(fieldName = "close-button-mini-message", comment = "Button that closes the bench screen without analysing anything")
    private final String closeButtonMiniMessage;

    @ConfigValue(fieldName = "close-button-width", comment = "The width of the close button")
    private final int closeButtonWidth;



    public InvestigationScannerMainMenuConfig(
            @NotNull String carriedEvidenceHeaderMiniMessage,
            @NotNull String carriedEvidenceLineMiniMessage,
            @NotNull String carriedEvidenceNoneMiniMessage,
            int carriedEvidenceWidth,
            @NotNull String analyseButtonMiniMessage,
            int analyseButtonWidth,
            @NotNull String closeButtonMiniMessage,
            int closeButtonWidth,
            @Range(from = 1, to = 1024) int titleWidth,
            @Range(from = 1, to = 1024) int descriptionWidth,
            @NotNull String title,
            @NotNull Map<String,String> placeholders) {
        super(titleWidth, descriptionWidth, title, placeholders);
        this.carriedEvidenceHeaderMiniMessage = carriedEvidenceHeaderMiniMessage;
        this.carriedEvidenceLineMiniMessage = carriedEvidenceLineMiniMessage;
        this.carriedEvidenceNoneMiniMessage = carriedEvidenceNoneMiniMessage;
        this.carriedEvidenceWidth = carriedEvidenceWidth;
        this.analyseButtonMiniMessage = analyseButtonMiniMessage;
        this.analyseButtonWidth = analyseButtonWidth;
        this.closeButtonMiniMessage = closeButtonMiniMessage;
        this.closeButtonWidth = closeButtonWidth;
    }

    public InvestigationScannerMainMenuConfig(@NotNull GeneratedInvestigationScannerMainMenuConfig config, @NotNull Map<String, String>placeholders) {
        super(
                config.getTitleWidth(),
                config.getDescriptionWidth(),
                config.getTitle(),
                placeholders
        );
        this.carriedEvidenceHeaderMiniMessage = config.getCarriedEvidenceHeaderMiniMessage();
        this.carriedEvidenceLineMiniMessage = config.getCarriedEvidenceLineMiniMessage();
        this.carriedEvidenceNoneMiniMessage = config.getCarriedEvidenceNoneMiniMessage();
        this.carriedEvidenceWidth = config.getCarriedEvidenceWidth();
        this.analyseButtonMiniMessage = config.getAnalyseButtonMiniMessage();
        this.analyseButtonWidth = config.getAnalyseButtonWidth();
        this.closeButtonMiniMessage = config.getCloseButtonMiniMessage();
        this.closeButtonWidth = config.getCloseButtonWidth();
    }

    /** The line above the list, or null when the operator wants none. Placeholder: %count%. */
    public @Nullable Component carriedEvidenceHeader(int count) {
        if (carriedEvidenceHeaderMiniMessage == null || carriedEvidenceHeaderMiniMessage.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(carriedEvidenceHeaderMiniMessage,
                Map.of("%count%", String.valueOf(count)));
    }

    /** One carried piece of evidence, named with the case it belongs to. */
    public @NotNull Component carriedEvidenceLine(@NotNull String clueName, @NotNull String caseName) {
        return MiniMessageUtil.parseOrPlain(carriedEvidenceLineMiniMessage,
                Map.of("%clue_name%", clueName, "%case%", caseName));
    }

    public @NotNull Component carriedEvidenceNone() {
        return MiniMessageUtil.parseOrPlain(carriedEvidenceNoneMiniMessage, placeholders);
    }

    public int carriedEvidenceWidth() {
        return carriedEvidenceWidth > 0 ? carriedEvidenceWidth : 300;
    }

    public Component analyseButtonText(){
        return MiniMessageUtil.parseOrPlain(analyseButtonMiniMessage, placeholders);
    }

    public int analyseButtonWidth(){
        return analyseButtonWidth > 0 ? analyseButtonWidth : 240;
    }

    public @NotNull Component closeButtonText() {
        return MiniMessageUtil.parseOrPlain(
                closeButtonMiniMessage == null || closeButtonMiniMessage.isBlank() ? "<gray>Close" : closeButtonMiniMessage,
                placeholders);
    }

    public int closeButtonWidth() {
        return closeButtonWidth > 0 ? closeButtonWidth : 116;
    }

}
