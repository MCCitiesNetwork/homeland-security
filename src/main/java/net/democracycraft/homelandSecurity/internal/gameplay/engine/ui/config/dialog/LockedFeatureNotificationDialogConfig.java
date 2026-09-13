package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.dialog;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

public class LockedFeatureNotificationDialogConfig implements DialogConfig {

    private final String title;

    private final String bodyText;

    private final String okButton;

    private final int okButtonWidth;

    public LockedFeatureNotificationDialogConfig(
            @NotNull String title,
            @NotNull String bodyText,
            @NotNull String okButton,
            int okButtonWidth
    ) {
        this.title = title;
        this.bodyText = bodyText;
        this.okButton = okButton;
        this.okButtonWidth = okButtonWidth;
    }

    public LockedFeatureNotificationDialogConfig(
            @NotNull LockedFeatureNotificationDialogSettings generatedLockedFeatureNotificationDialogConfig
    ){
        this.title = generatedLockedFeatureNotificationDialogConfig.title();
        this.bodyText = generatedLockedFeatureNotificationDialogConfig.bodyText();
        this.okButton = generatedLockedFeatureNotificationDialogConfig.okButton();
        this.okButtonWidth = generatedLockedFeatureNotificationDialogConfig.okButtonWidth();
    }

    @Override
    public Component title() {
        return MiniMessageUtil.parseOrPlain(title);
    }

    public Component getOkButton() {
        return MiniMessageUtil.parseOrPlain(okButton);
    }

    public int getOkButtonWidth() {
        return okButtonWidth > 0 ? Math.min(okButtonWidth, 1024) : 180;
    }

    public Component getBodyText(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(bodyText, placeholders);
    }
}

