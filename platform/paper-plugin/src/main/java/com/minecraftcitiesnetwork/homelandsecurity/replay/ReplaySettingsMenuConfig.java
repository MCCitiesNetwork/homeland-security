package com.minecraftcitiesnetwork.homelandsecurity.replay;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.PlaybackDirection;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayState;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.Map;

/**
 * The text of the replay settings dialog opened by a bare {@code /hs replay} while watching one.
 * Every placeholder, {@code %case%} among them, is bound when the text is built.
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
public class ReplaySettingsMenuConfig extends ScreenText<ReplaySettingsMenuSettings> {

    /**
     * @param caseReference the reference of the case being replayed, for {@code %case%}
     */
    public ReplaySettingsMenuConfig(@NotNull ReplaySettingsMenuSettings settings, @NotNull String caseReference) {
        super(settings, Map.of("%case%", caseReference));
    }

    /**
     * The configured word for a playback state. A blank or missing label - and any state without a
     * key of its own, which only a torn-down replay could produce - reads as a readable form of the
     * constant name rather than the constant itself.
     */
    public @NotNull String stateLabel(@NotNull ReplayState state) {
        String label = switch (state) {
            case PREPARING -> settings().statePreparingLabel();
            case PLAYING -> settings().statePlayingLabel();
            case PAUSED -> settings().statePausedLabel();
            case FINISHED -> settings().stateFinishedLabel();
            case STOPPED -> "";
        };
        return label.isBlank() ? humanise(state.name()) : label;
    }

    /** The configured word for a playback direction, with the same fallback as the states. */
    public @NotNull String directionLabel(@NotNull PlaybackDirection direction) {
        String label = direction == PlaybackDirection.FORWARD
                ? settings().directionForwardLabel()
                : settings().directionReverseLabel();
        return label.isBlank() ? humanise(direction.name()) : label;
    }

    /** The word for a state or a direction when there is no replay to read it from. */
    public @NotNull String unknownLabel() {
        return humanise("UNKNOWN");
    }

    /** PLAYING becomes 'Playing'. Only reached when a label is missing; a net, not the output. */
    private static @NotNull String humanise(@NotNull String constantName) {
        String spaced = constantName.replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }
}
