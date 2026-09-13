package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.replay;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.api.gameplay.replay.PlaybackDirection;
import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayState;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;

import java.util.Locale;
import java.util.Map;

/**
 * Configuration for the replay settings dialog opened by a bare {@code /hs replay} while watching
 * one.
 * <p>
 * The status line resolves {@code %state%}, {@code %direction%} and {@code %speed%}, and the words
 * the first two show come from the label keys here - a placeholder value is bound as literal text,
 * so the labels are plain words while the templates around them carry the markup. A blank label
 * falls back to a readable form of the constant name, never to SCREAMING_CASE.
 * <p>
 * The speed slider's range is deliberately <em>not</em> configured here: the menu reads
 * {@code min-speed-multiplier} and {@code max-speed-multiplier} from the live replay config at the
 * moment it is built, so the slider and {@code /hs replay speed} always accept exactly the same
 * values - including right after a {@code /hs reload} moves them.
 */
public class ReplaySettingsMenuConfig implements DialogConfig {

    private static final int DEFAULT_WIDTH = 200;
    private static final float DEFAULT_SPEED_STEP = 0.25f;

    private final String menuTitleMiniMessage;

    private final String statusTextMiniMessage;

    private final int statusTextWidth;

    private final String statePreparingLabel;

    private final String statePlayingLabel;

    private final String statePausedLabel;

    private final String stateFinishedLabel;

    private final String directionForwardLabel;

    private final String directionReverseLabel;

    private final String resumeButtonMiniMessage;

    private final int resumeButtonWidth;

    private final String reverseButtonMiniMessage;

    private final int reverseButtonWidth;

    private final String freecamButtonMiniMessage;

    private final int freecamButtonWidth;

    private final String lockcamButtonMiniMessage;

    private final int lockcamButtonWidth;

    private final String speedInputLabelMiniMessage;

    private final int speedInputWidth;

    private final double speedInputStep;

    private final String applySpeedButtonMiniMessage;

    private final int applySpeedButtonWidth;

    private final String closeButtonMiniMessage;

    private final int closeButtonWidth;

    public ReplaySettingsMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String statusTextMiniMessage,
            int statusTextWidth,
            @NotNull String statePreparingLabel,
            @NotNull String statePlayingLabel,
            @NotNull String statePausedLabel,
            @NotNull String stateFinishedLabel,
            @NotNull String directionForwardLabel,
            @NotNull String directionReverseLabel,
            @NotNull String resumeButtonMiniMessage,
            int resumeButtonWidth,
            @NotNull String reverseButtonMiniMessage,
            int reverseButtonWidth,
            @NotNull String freecamButtonMiniMessage,
            int freecamButtonWidth,
            @NotNull String lockcamButtonMiniMessage,
            int lockcamButtonWidth,
            @NotNull String speedInputLabelMiniMessage,
            int speedInputWidth,
            double speedInputStep,
            @NotNull String applySpeedButtonMiniMessage,
            int applySpeedButtonWidth,
            @NotNull String closeButtonMiniMessage,
            int closeButtonWidth
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.statusTextMiniMessage = statusTextMiniMessage;
        this.statusTextWidth = statusTextWidth;
        this.statePreparingLabel = statePreparingLabel;
        this.statePlayingLabel = statePlayingLabel;
        this.statePausedLabel = statePausedLabel;
        this.stateFinishedLabel = stateFinishedLabel;
        this.directionForwardLabel = directionForwardLabel;
        this.directionReverseLabel = directionReverseLabel;
        this.resumeButtonMiniMessage = resumeButtonMiniMessage;
        this.resumeButtonWidth = resumeButtonWidth;
        this.reverseButtonMiniMessage = reverseButtonMiniMessage;
        this.reverseButtonWidth = reverseButtonWidth;
        this.freecamButtonMiniMessage = freecamButtonMiniMessage;
        this.freecamButtonWidth = freecamButtonWidth;
        this.lockcamButtonMiniMessage = lockcamButtonMiniMessage;
        this.lockcamButtonWidth = lockcamButtonWidth;
        this.speedInputLabelMiniMessage = speedInputLabelMiniMessage;
        this.speedInputWidth = speedInputWidth;
        this.speedInputStep = speedInputStep;
        this.applySpeedButtonMiniMessage = applySpeedButtonMiniMessage;
        this.applySpeedButtonWidth = applySpeedButtonWidth;
        this.closeButtonMiniMessage = closeButtonMiniMessage;
        this.closeButtonWidth = closeButtonWidth;
    }

    public ReplaySettingsMenuConfig(@NotNull ReplaySettingsMenuSettings settings) {
        this(
                settings.menuTitleMiniMessage(),
                settings.statusTextMiniMessage(),
                settings.statusTextWidth(),
                settings.statePreparingLabel(),
                settings.statePlayingLabel(),
                settings.statePausedLabel(),
                settings.stateFinishedLabel(),
                settings.directionForwardLabel(),
                settings.directionReverseLabel(),
                settings.resumeButtonMiniMessage(),
                settings.resumeButtonWidth(),
                settings.reverseButtonMiniMessage(),
                settings.reverseButtonWidth(),
                settings.freecamButtonMiniMessage(),
                settings.freecamButtonWidth(),
                settings.lockcamButtonMiniMessage(),
                settings.lockcamButtonWidth(),
                settings.speedInputLabelMiniMessage(),
                settings.speedInputWidth(),
                settings.speedInputStep(),
                settings.applySpeedButtonMiniMessage(),
                settings.applySpeedButtonWidth(),
                settings.closeButtonMiniMessage(),
                settings.closeButtonWidth()
        );
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage);
    }

    /** The status line with the live playback values already bound, as literal text. */
    public @NotNull Component getStatusText(@NotNull Map<String, String> values) {
        return MiniMessageUtil.parseOrPlain(statusTextMiniMessage, values);
    }

    public @Range(from = 1, to = 1024) int getStatusTextWidth() {
        return clampWidth(statusTextWidth);
    }

    /**
     * The configured word for a playback state. A blank or missing label - and any state without a
     * key of its own, which only a torn-down replay could produce - reads as a readable form of the
     * constant name rather than the constant itself.
     */
    public @NotNull String stateLabel(@Nullable ReplayState state) {
        if (state == null) {
            return humanise("UNKNOWN");
        }
        String label = switch (state) {
            case PREPARING -> statePreparingLabel;
            case PLAYING -> statePlayingLabel;
            case PAUSED -> statePausedLabel;
            case FINISHED -> stateFinishedLabel;
            case STOPPED -> null;
        };
        return label == null || label.isBlank() ? humanise(state.name()) : label;
    }

    /** The configured word for a playback direction, with the same fallback as the states. */
    public @NotNull String directionLabel(@Nullable PlaybackDirection direction) {
        if (direction == null) {
            return humanise("UNKNOWN");
        }
        String label = direction == PlaybackDirection.FORWARD ? directionForwardLabel : directionReverseLabel;
        return label == null || label.isBlank() ? humanise(direction.name()) : label;
    }

    public @NotNull Component getResumeButton() {
        return MiniMessageUtil.parseOrPlain(resumeButtonMiniMessage);
    }

    public @Range(from = 1, to = 1024) int getResumeButtonWidth() {
        return clampWidth(resumeButtonWidth);
    }

    public @NotNull Component getReverseButton() {
        return MiniMessageUtil.parseOrPlain(reverseButtonMiniMessage);
    }

    public @Range(from = 1, to = 1024) int getReverseButtonWidth() {
        return clampWidth(reverseButtonWidth);
    }

    public @NotNull Component getFreecamButton() {
        return MiniMessageUtil.parseOrPlain(freecamButtonMiniMessage);
    }

    public @Range(from = 1, to = 1024) int getFreecamButtonWidth() {
        return clampWidth(freecamButtonWidth);
    }

    public @NotNull Component getLockcamButton() {
        return MiniMessageUtil.parseOrPlain(lockcamButtonMiniMessage);
    }

    public @Range(from = 1, to = 1024) int getLockcamButtonWidth() {
        return clampWidth(lockcamButtonWidth);
    }

    public @NotNull Component getSpeedInputLabel() {
        return MiniMessageUtil.parseOrPlain(speedInputLabelMiniMessage);
    }

    public @Range(from = 1, to = 1024) int getSpeedInputWidth() {
        return clampWidth(speedInputWidth);
    }

    /** Never zero or negative - a slider that cannot move is not a slider. */
    public float getSpeedInputStep() {
        return speedInputStep > 0 ? (float) speedInputStep : DEFAULT_SPEED_STEP;
    }

    public @NotNull Component getApplySpeedButton() {
        return MiniMessageUtil.parseOrPlain(applySpeedButtonMiniMessage);
    }

    public @Range(from = 1, to = 1024) int getApplySpeedButtonWidth() {
        return clampWidth(applySpeedButtonWidth);
    }

    public @NotNull Component getCloseButton() {
        return MiniMessageUtil.parseOrPlain(closeButtonMiniMessage);
    }

    public @Range(from = 1, to = 1024) int getCloseButtonWidth() {
        return clampWidth(closeButtonWidth);
    }

    /** PLAYING becomes 'Playing'. Only reached when a label is missing; a net, not the output. */
    private static @NotNull String humanise(@NotNull String constantName) {
        String spaced = constantName.replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    private static @Range(from = 1, to = 1024) int clampWidth(int width) {
        return width >= 1 && width <= 1024 ? width : DEFAULT_WIDTH;
    }
}
