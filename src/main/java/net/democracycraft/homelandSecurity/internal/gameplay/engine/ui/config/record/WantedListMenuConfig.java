package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The text of a wanted list, with the tooltip of its rows.
 * <p>
 * Screen-wide placeholders, bound when the config is built: {@code %wanted_count%}. Each row also
 * binds {@code %player_name%} and {@code %wanted_level%} for the player it shows.
 */
public class WantedListMenuConfig extends ScreenText<WantedListMenuSettings> {

    public WantedListMenuConfig(@NotNull WantedListMenuSettings settings, @NotNull Map<String, String> placeholders) {
        super(settings, placeholders);
    }

    /**
     * The hover tooltip of one row: what the player is still wanted for.
     * <p>
     * The charges are listed oldest first, one line each. More than {@code charges-max-lines} are
     * cut and the rest counted.
     *
     * @param rowPlaceholders {@code %player_name%} and {@code %wanted_level%} for this row
     * @param charges         the outstanding reasons, oldest first
     */
    public @NotNull Component chargesTooltip(@NotNull Map<String, String> rowPlaceholders, @NotNull List<String> charges) {
        List<Component> lines = new ArrayList<>();
        addLine(lines, settings().chargesHeaderMiniMessage(), rowPlaceholders);

        if (charges.isEmpty()) {
            addLine(lines, settings().chargesEmptyMiniMessage(), rowPlaceholders);
        } else {
            int limit = settings().chargesMaxLines();
            for (String reason : charges.subList(0, Math.min(limit, charges.size()))) {
                Map<String, String> lineValues = new HashMap<>(rowPlaceholders);
                // Text somebody typed, bound as a placeholder value so it cannot be read as MiniMessage.
                lineValues.put("%reason%", reason);
                addLine(lines, settings().chargesLineMiniMessage(), lineValues);
            }

            int hidden = charges.size() - limit;
            if (hidden > 0) {
                Map<String, String> moreValues = new HashMap<>(rowPlaceholders);
                moreValues.put("%count%", String.valueOf(hidden));
                addLine(lines, settings().chargesMoreMiniMessage(), moreValues);
            }
        }

        return Component.join(JoinConfiguration.newlines(), lines);
    }

    /** A blank template adds no line, so an operator drops a tooltip line by emptying its key. */
    private void addLine(@NotNull List<Component> lines, @Nullable String template,
                                @NotNull Map<String, String> values) {
        if (template != null && !template.isBlank()) {
            lines.add(text(template, values));
        }
    }
}
