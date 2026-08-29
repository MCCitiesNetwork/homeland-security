package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

@Configurable(name = "GeneratedInvestigationScannerAvailableCluesMenuConfig")
public class InvestigationScannerAvailableCluesMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "title", comment = "The title for the available clues menu")
    private final String title;

    @ConfigValue(fieldName = "clues-menu-introduction", comment = "The introduction text for the available clues menu")
    private final String cluesMenuIntroduction;

    public InvestigationScannerAvailableCluesMenuConfig(
            @NotNull String title,
            @NotNull String cluesMenuIntroduction
    ) {
        this.title = title;
        this.cluesMenuIntroduction = cluesMenuIntroduction;
    }

    public InvestigationScannerAvailableCluesMenuConfig(@NotNull GeneratedInvestigationScannerAvailableCluesMenuConfig generatedInvestigationScannerAvailableCluesMenuConfig){
        this(
                generatedInvestigationScannerAvailableCluesMenuConfig.getTitle(),
                generatedInvestigationScannerAvailableCluesMenuConfig.getCluesMenuIntroduction()
        );
    }

    @Override
    public Component title() {
        return MiniMessageUtil.parseOrPlain(title);
    }

    public Component getCluesMenuIntroduction() {
        return MiniMessageUtil.parseOrPlain(cluesMenuIntroduction);
    }
}
