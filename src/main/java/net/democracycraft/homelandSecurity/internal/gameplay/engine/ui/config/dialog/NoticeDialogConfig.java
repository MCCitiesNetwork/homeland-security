package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.dialog;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The shared furniture for a one-off notice: an outcome shown on screen rather than in chat.
 * <p>
 * A notice carries its own title and wording from the caller, because the words belong to the
 * action that produced them. Only the dismiss button is shared, and that is what lives here.
 */
public class NoticeDialogConfig implements DialogConfig {

    private final String okButton;

    private final int okButtonWidth;

    private final @Nullable Component titleOverride;

    public NoticeDialogConfig(@NotNull String okButton, int okButtonWidth) {
        this(okButton, okButtonWidth, null);
    }

    private NoticeDialogConfig(
            @NotNull String okButton, int okButtonWidth, @Nullable Component titleOverride) {
        this.okButton = okButton;
        this.okButtonWidth = okButtonWidth;
        this.titleOverride = titleOverride;
    }

    public NoticeDialogConfig(@NotNull NoticeDialogSettings settings) {
        this(settings.okButton(), settings.okButtonWidth(), null);
    }

    /**
     * A copy of this config wearing the given title, so one config serves every notice.
     */
    public @NotNull NoticeDialogConfig titled(@NotNull Component title) {
        return new NoticeDialogConfig(okButton, okButtonWidth, title);
    }

    @Override
    public @NotNull Component title() {
        return titleOverride == null ? Component.empty() : titleOverride;
    }

    public @NotNull Component getOkButton() {
        return MiniMessageUtil.parseOrPlain(okButton);
    }

    public int getOkButtonWidth() {
        return okButtonWidth > 0 ? Math.min(okButtonWidth, 1024) : 116;
    }
}
