package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue.ItemClueMenuConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

public class ItemClueScannerMenuConfig extends ItemClueMenuConfig {

    private final @Range(from = 1, to = 1024) int scanClueButtonWidth;

    private final Component scanClueButtonLabel;

    private final @Range(from = 1, to = 1024) int nextAvailableClueButtonWidth;

    private final Component nextAvailableClueButtonLabel;

    public ItemClueScannerMenuConfig(@NotNull Component clueTitle, @NotNull Component clueDescription, @Range(from = 1, to = 1024) int clueTitleWidth, @Range(from = 1, to = 1024) int clueDescriptionWidth, @NotNull Component ownerName, @NotNull Component title, @Range(from = 1, to = 256) int itemClueDisplayWidth, @Range(from = 1, to = 256) int itemClueDisplayHeight, @Range(from = 1, to = 1024) int scanClueButtonWidth, Component scanClueButtonLabel, @Range(from = 1, to = 1024) int nextAvailableClueButtonWidth, Component nextAvailableClueButtonLabel) {
        super(clueTitle, clueDescription, clueTitleWidth, clueDescriptionWidth, ownerName, title, itemClueDisplayWidth, itemClueDisplayHeight);
        this.scanClueButtonWidth = scanClueButtonWidth;
        this.scanClueButtonLabel = scanClueButtonLabel;
        this.nextAvailableClueButtonWidth = nextAvailableClueButtonWidth;
        this.nextAvailableClueButtonLabel = nextAvailableClueButtonLabel;
    }

    public @Range(from = 1, to = 1024) int getScanClueButtonWidth() {
        return scanClueButtonWidth;
    }

    public  Component getScanClueButtonLabel() {
        return scanClueButtonLabel;
    }

    public Component getNextAvailableClueButtonLabel(){
        return nextAvailableClueButtonLabel;
    }

    public @Range(from = 1, to = 1024) int getNextAvailableClueButtonWidth(){
        return nextAvailableClueButtonWidth;
    }

    @Contract(" -> new")
    public static @NotNull ItemClueScannerMenuConfig test() {
        return new ItemClueScannerMenuConfig(
                Component.text("Test Clue Title"), // clueTitle
                Component.text("Test Clue Description"), // clueDescription
                400,                                      // clueTitleWidth
                800,                                      // clueDescriptionWidth
                Component.text("Test"),                // ownerName
                Component.text("Clue Preview"),      // title
                20,                                      // itemClueDisplayWidth
                20,                                      // itemClueDisplayHeight
                150,                                      // scanClueButtonWidth
                Component.text("Scan clue", NamedTextColor.GOLD), // scanClueButtonLabel
                180,                                      // nextAvailableClueButtonWidth
                Component.text("Next clue", NamedTextColor.AQUA) // nextAvailableClueButtonLabel
        );
    }
}
