package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.ToolMenuConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

@Configurable(name = "GeneratedInvestigationScannerMainMenuConfig")
public class InvestigationScannerMainMenuConfig extends ToolMenuConfig {
    @ConfigValue(fieldName = "open-available-clues-menu-button-mini-message", comment = "The MiniMessage text for the button that opens the available clues menu")
    private final String openAvailableCluesMenuButtonMiniMessage;

@ConfigValue(fieldName = "open-available-clues-menu-button-width", comment = "The width of the button that opens the available clues menu")
    private final int openAvailableCluesMenuButtonWidth;


    public InvestigationScannerMainMenuConfig(
            @NotNull String openAvailableCluesMenuButtonMiniMessage,
            int openAvailableCluesMenuButtonWidth,
            @Range(from = 1, to = 1024) int titleWidth,
            @Range(from = 1, to = 1024) int descriptionWidth,
            @NotNull String title,
            @NotNull Map<String,String> placeholders) {
        super(titleWidth, descriptionWidth, title, placeholders);
        this.openAvailableCluesMenuButtonMiniMessage = openAvailableCluesMenuButtonMiniMessage;
        this.openAvailableCluesMenuButtonWidth = openAvailableCluesMenuButtonWidth;
    }

    public InvestigationScannerMainMenuConfig(@NotNull GeneratedInvestigationScannerMainMenuConfig config, @NotNull Map<String, String>placeholders) {
        super(
                config.getTitleWidth(),
                config.getDescriptionWidth(),
                config.getTitle(),
                placeholders
        );
        this.openAvailableCluesMenuButtonMiniMessage = config.getOpenAvailableCluesMenuButtonMiniMessage();
        this.openAvailableCluesMenuButtonWidth = config.getOpenAvailableCluesMenuButtonWidth();
    }

    public Component openAvailableCluesMenuButtonText(){
        return MiniMessageUtil.parseOrPlain(openAvailableCluesMenuButtonMiniMessage, placeholders);
    }

    public int openAvailableCluesMenuButtonWidth(){
        return openAvailableCluesMenuButtonWidth;
    }

}
