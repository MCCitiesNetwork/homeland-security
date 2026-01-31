package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue.ItemClueMenuConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

@Configurable(name = "GeneratedItemClueScannerMenuConfig")
public class ItemClueScannerMenuConfig extends ItemClueMenuConfig {

    @ConfigValue(fieldName = "scan-clue-button-width")
    private final int scanClueButtonWidth;

    @ConfigValue(fieldName = "scan-clue-button-label-mini-message")
    private final String scanClueButtonLabel;

    @ConfigValue(fieldName = "next-available-clue-button-width")
    private final int nextAvailableClueButtonWidth;

    @ConfigValue(fieldName = "next-available-clue-button-label-mini-message")
    private final String nextAvailableClueButtonLabel;

    public ItemClueScannerMenuConfig(
            @NotNull String clueTitle,
            @NotNull String clueDescription,
            @Range(from = 1, to = 1024) int clueTitleWidth,
            @Range(from = 1, to = 1024) int clueDescriptionWidth,
            @NotNull String ownerName,
            @NotNull String title,
            @Range(from = 1, to = 256) int itemClueDisplayWidth,
            @Range(from = 1, to = 256) int itemClueDisplayHeight,
            @Range(from = 1, to = 1024) int scanClueButtonWidth,
            @NotNull String scanClueButtonLabel,
            @Range(from = 1, to = 1024) int nextAvailableClueButtonWidth,
            @NotNull String nextAvailableClueButtonLabel,
            @NotNull Map<String, String> placeholders
    ) {
        super(clueTitle, clueDescription, clueTitleWidth, clueDescriptionWidth, ownerName, title, itemClueDisplayWidth, itemClueDisplayHeight, placeholders);
        this.scanClueButtonWidth = scanClueButtonWidth;
        this.scanClueButtonLabel = scanClueButtonLabel;
        this.nextAvailableClueButtonWidth = nextAvailableClueButtonWidth;
        this.nextAvailableClueButtonLabel = nextAvailableClueButtonLabel;
    }

    public @Range(from = 1, to = 1024) int getScanClueButtonWidth() {
        return scanClueButtonWidth;
    }

    public Component getScanClueButtonLabel() {
        return MiniMessageUtil.parseOrPlain(scanClueButtonLabel, placeholders);
    }

    public Component getNextAvailableClueButtonLabel(){
        return MiniMessageUtil.parseOrPlain(nextAvailableClueButtonLabel, placeholders);
    }

    public @Range(from = 1, to = 1024) int getNextAvailableClueButtonWidth(){
        return nextAvailableClueButtonWidth;
    }

    @Contract(" -> new")
    public static @NotNull ItemClueScannerMenuConfig test() {
        return new ItemClueScannerMenuConfig(
                "clue test title", // clueTitle
               "Test Clue Description", // clueDescription
                400,                                      // clueTitleWidth
                800,                                      // clueDescriptionWidth
                "Test",                // ownerName
                "Clue Preview",      // title
                20,                                      // itemClueDisplayWidth
                20,                                      // itemClueDisplayHeight
                150,                                      // scanClueButtonWidth
                "<gold>Scan clue</gold>", // scanClueButtonLabel
                180,                                      // nextAvailableClueButtonWidth
               "<aqua>Next clue</aqua>", // nextAvailableClueButtonLabel
                Map.of() // placeholders
        );
    }
}
