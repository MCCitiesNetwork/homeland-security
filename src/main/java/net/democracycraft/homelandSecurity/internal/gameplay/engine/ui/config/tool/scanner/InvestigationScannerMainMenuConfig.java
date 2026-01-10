package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.BlockToolMenuConfig;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;


public class InvestigationScannerMainMenuConfig extends BlockToolMenuConfig {

    private final Component openAvailableCluesMenuButtonText;

    private final int openAvailableCluesMenuButtonWidth;

    private final Component title;

    public InvestigationScannerMainMenuConfig(int blockDisplayWidth, int blockDisplayHeight, Component openAvailableCluesMenuButtonText, int openAvailableCluesMenuButtonWidth, @Range(from = 1, to = 1024) int titleWidth, @Range(from = 1, to = 1024) int descriptionWidth, Component title) {
        super(blockDisplayWidth, blockDisplayHeight, titleWidth, descriptionWidth, title);
        this.openAvailableCluesMenuButtonText = openAvailableCluesMenuButtonText;
        this.openAvailableCluesMenuButtonWidth = openAvailableCluesMenuButtonWidth;
        this.title = title;
    }

    public Component openAvailableCluesMenuButtonText(){
        return openAvailableCluesMenuButtonText;
    }

    public int openAvailableCluesMenuButtonWidth(){
        return openAvailableCluesMenuButtonWidth;
    }

    @Override
    public Component title() {
        return title;
    }

    @Contract(" -> new")
    public static @NotNull InvestigationScannerMainMenuConfig createTestConfig() {
        Component testTitle = Component.text("Scanner Menu");
        Component buttonText = Component.text("Available Clues");


        return new InvestigationScannerMainMenuConfig(
                20,          // blockDisplayWidth
                20,          // blockDisplayHeight
                buttonText,    // openAvailableCluesMenuButtonText
                200,           // openAvailableCluesMenuButtonWidth
                500,           // titleWidth
                800,           // descriptionWidth
                testTitle      // title
        );
    }
}
