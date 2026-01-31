package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.BlockToolMenuConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

@Configurable(name = "GeneratedInvestigationScannerMainMenuConfig")
public class InvestigationScannerMainMenuConfig extends BlockToolMenuConfig {
    @ConfigValue(fieldName = "open-available-clues-menu-button-mini-message")
    private final String openAvailableCluesMenuButtonMiniMessage;

    @ConfigValue(fieldName = "open-available-clues-menu-button-width")
    private final int openAvailableCluesMenuButtonWidth;



    public InvestigationScannerMainMenuConfig(
            int blockDisplayWidth,
            int blockDisplayHeight,
            @NotNull String openAvailableCluesMenuButtonMiniMessage,
            int openAvailableCluesMenuButtonWidth,
            @Range(from = 1, to = 1024) int titleWidth,
            @Range(from = 1, to = 1024) int descriptionWidth,
            @NotNull String title,
            @NotNull Map<String,String> placeholders) {
        super(blockDisplayWidth, blockDisplayHeight, titleWidth, descriptionWidth, title, placeholders);
        this.openAvailableCluesMenuButtonMiniMessage = openAvailableCluesMenuButtonMiniMessage;
        this.openAvailableCluesMenuButtonWidth = openAvailableCluesMenuButtonWidth;
    }

    public Component openAvailableCluesMenuButtonText(){
        return MiniMessageUtil.parseOrPlain(openAvailableCluesMenuButtonMiniMessage, placeholders);
    }

    public int openAvailableCluesMenuButtonWidth(){
        return openAvailableCluesMenuButtonWidth;
    }

    @Contract(" -> new")
    public static @NotNull InvestigationScannerMainMenuConfig createTestConfig() {


        return new InvestigationScannerMainMenuConfig(
                20,          // blockDisplayWidth
                20,          // blockDisplayHeight
                "<aqua>Available Clues</aqua>",    // openAvailableCluesMenuButtonText
                200,           // openAvailableCluesMenuButtonWidth
                500,           // titleWidth
                800,           // descriptionWidth
                "<yellow>Scanner Menu</yellow>",      // title
                Map.of()
        );
    }
}
