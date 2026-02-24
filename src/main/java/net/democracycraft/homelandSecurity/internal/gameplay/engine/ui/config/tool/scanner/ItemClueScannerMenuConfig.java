package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue.ItemClueMenuConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

@Configurable(name = "GeneratedItemClueScannerMenuConfig")
public class ItemClueScannerMenuConfig extends ItemClueMenuConfig {

    @ConfigValue(fieldName = "scan-clue-button-width", comment = "The width of the scan clue button")
    private final int scanClueButtonWidth;

    @ConfigValue(fieldName = "scan-clue-button-label-mini-message", comment = "The MiniMessage label of the scan clue button")
    private final String scanClueButtonLabel;

    @ConfigValue(fieldName = "next-available-clue-button-width", comment = "The width of the next available clue button")
    private final int nextAvailableClueButtonWidth;

    @ConfigValue(fieldName = "next-available-clue-button-label-mini-message", comment = "The MiniMessage label of the next available clue button")
    private final String nextAvailableClueButtonLabel;

    public ItemClueScannerMenuConfig(
            @NotNull String clueTitle,
            @NotNull String clueDescription,
            @Range(from = 1, to = 1024) int clueTitleWidth,
            @Range(from = 1, to = 1024) int clueDescriptionWidth,
            @NotNull String ownerInfo,
            @NotNull String title,
            @Range(from = 1, to = 256) int itemClueDisplayWidth,
            @Range(from = 1, to = 256) int itemClueDisplayHeight,
            @Range(from = 1, to = 1024) int scanClueButtonWidth,
            @NotNull String scanClueButtonLabel,
            @Range(from = 1, to = 1024) int nextAvailableClueButtonWidth,
            @NotNull String nextAvailableClueButtonLabel,
            @NotNull Map<String, String> placeholders
    ) {
        super(
                clueTitle,
                clueDescription,
                clueTitleWidth,
                clueDescriptionWidth,
                ownerInfo,
                title,
                itemClueDisplayWidth,
                itemClueDisplayHeight,
                placeholders
        );
        this.scanClueButtonWidth = scanClueButtonWidth;
        this.scanClueButtonLabel = scanClueButtonLabel;
        this.nextAvailableClueButtonWidth = nextAvailableClueButtonWidth;
        this.nextAvailableClueButtonLabel = nextAvailableClueButtonLabel;
    }

    public ItemClueScannerMenuConfig(@NotNull GeneratedItemClueScannerMenuConfig config, @NotNull Map<String, String> placeholders) {
        super(
                config.getClueNameMiniMessage(),
                config.getClueDescriptionMiniMessage(),
                config.getClueTitleWidth(),
                config.getClueDescriptionWidth(),
                config.getOwnerInfoMiniMessage(),
                config.getClueMenuTitleMiniMessage(),
                config.getItemClueDisplayWidth(),
                config.getItemClueDisplayHeight(),
                placeholders
        );
        this.scanClueButtonWidth = config.getScanClueButtonWidth();
        this.scanClueButtonLabel = config.getScanClueButtonLabel();
        this.nextAvailableClueButtonWidth = config.getNextAvailableClueButtonWidth();
        this.nextAvailableClueButtonLabel = config.getNextAvailableClueButtonLabel();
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
}
