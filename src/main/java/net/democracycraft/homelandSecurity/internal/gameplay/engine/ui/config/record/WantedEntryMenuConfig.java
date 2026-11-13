package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * The text of the screen for one wanted point, opened from a row of either wanted points list.
 * <p>
 * Placeholders (bound per charge): {@code %player_name%}, {@code %wanted_level%},
 * {@code %previous_wanted_level%}, {@code %points%}, {@code %sentence%}, {@code %fine%},
 * {@code %date%}, {@code %filed%}, {@code %officer%}, {@code %reason%}, {@code %investigation%},
 * {@code %case_reference%}, {@code %metadata%}, and {@code %when%}, {@code %by%} and {@code %why%}
 * for the status line. {@code %status%} is a configured fragment, composed in before parsing.
 */
public class WantedEntryMenuConfig extends ScreenText<WantedEntryMenuSettings> {

    /** Configured MiniMessage composed into the body before it is parsed: the status line. */
    private final @NotNull Map<String, String> fragments;

    public WantedEntryMenuConfig(
            @NotNull WantedEntryMenuSettings settings,
            @NotNull Map<String, String> placeholders,
            @NotNull Map<String, String> fragments) {
        super(settings, placeholders);
        this.fragments = fragments;
    }

    /**
     * The body, in the form for a charge that came from a case or the form for one filed by hand.
     *
     * @param fromCase whether the charge names a case
     */
    public @NotNull Component entryDetail(boolean fromCase) {
        String template = fromCase ? settings().entryDetailCaseMiniMessage() : settings().entryDetailNoCaseMiniMessage();
        return text(MiniMessageUtil.composeTemplate(template, fragments));
    }
}
