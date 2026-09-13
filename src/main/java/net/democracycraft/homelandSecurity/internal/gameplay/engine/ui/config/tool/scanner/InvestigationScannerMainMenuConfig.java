package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.ToolMenuConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;

import java.util.Map;

public class InvestigationScannerMainMenuConfig extends ToolMenuConfig {
    private final String carriedEvidenceHeaderMiniMessage;

    private final String carriedEvidenceLineMiniMessage;

    private final String carriedEvidenceNoneMiniMessage;

    private final int carriedEvidenceWidth;

    private final String analyseButtonMiniMessage;

    private final int analyseButtonWidth;

    private final String closeButtonMiniMessage;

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

    public InvestigationScannerMainMenuConfig(@NotNull InvestigationScannerMainMenuSettings settings, @NotNull Map<String, String>placeholders) {
        super(
                settings.titleWidth(),
                settings.descriptionWidth(),
                settings.title(),
                placeholders
        );
        this.carriedEvidenceHeaderMiniMessage = settings.carriedEvidenceHeaderMiniMessage();
        this.carriedEvidenceLineMiniMessage = settings.carriedEvidenceLineMiniMessage();
        this.carriedEvidenceNoneMiniMessage = settings.carriedEvidenceNoneMiniMessage();
        this.carriedEvidenceWidth = settings.carriedEvidenceWidth();
        this.analyseButtonMiniMessage = settings.analyseButtonMiniMessage();
        this.analyseButtonWidth = settings.analyseButtonWidth();
        this.closeButtonMiniMessage = settings.closeButtonMiniMessage();
        this.closeButtonWidth = settings.closeButtonWidth();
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
