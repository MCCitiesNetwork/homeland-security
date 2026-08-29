package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.dialog;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

@Configurable(name = "GeneratedLockedFeatureNotificationDialogConfig")
public class LockedFeatureNotificationDialogConfig implements DialogConfig {

    @ConfigValue(fieldName = "title", comment = "Menu title ")
    private final String title;

    @ConfigValue(fieldName = "body-text", comment = "body/help text. placeholders (%current-progress%, %required-progress%, %section%)")
    private final String bodyText;

    @ConfigValue(fieldName = "ok-button", comment = "OK button text ")
    private final String okButton;

    public LockedFeatureNotificationDialogConfig(
            @NotNull String title,
            @NotNull String bodyText,
            @NotNull String footer,
            @NotNull String okButton
    ) {
        this.title = title;
        this.bodyText = footer;
        this.okButton = okButton;
    }

    public LockedFeatureNotificationDialogConfig(
            @NotNull GeneratedLockedFeatureNotificationDialogConfig generatedLockedFeatureNotificationDialogConfig
    ){
        this.title = generatedLockedFeatureNotificationDialogConfig.getTitle();
        this.bodyText = generatedLockedFeatureNotificationDialogConfig.getBodyText();
        this.okButton = generatedLockedFeatureNotificationDialogConfig.getOkButton();
    }

    @Override
    public Component title() {
        return MiniMessageUtil.parseOrPlain(title);
    }

    public Component getOkButton() {
        return MiniMessageUtil.parseOrPlain(okButton);
    }

    public Component getBodyText(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(bodyText, placeholders);
    }
}

