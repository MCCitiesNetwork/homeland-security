package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidKind;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * The text of the review screen of one void, which composes its facts from lines and styled pieces.
 * <p>
 * Screen-wide placeholders: {@code %kind%} and {@code %case_reference%}, which reads the
 * filed-by-hand text for a charge with no case. Why an action was refused or failed is said by
 * {@code messages.yml}, which every void screen shares.
 */
public class VoidDetailMenuConfig extends ScreenText<VoidDetailMenuSettings> {

    private final @NotNull Map<String, String> heading;

    /** @param caseReference the case's reference, or null for a charge filed by hand */
    public VoidDetailMenuConfig(@NotNull VoidDetailMenuSettings settings, @NotNull VoidHeadingSettings headings,
            @NotNull VoidKind kind, @Nullable String caseReference) {
        this(settings, headings.heading(kind, caseReference));
    }

    private VoidDetailMenuConfig(@NotNull VoidDetailMenuSettings settings, @NotNull Map<String, String> heading) {
        super(settings, heading);
        this.heading = heading;
    }

    /**
     * The facts of the void.
     *
     * @param facts         {@code %voided_by%}, {@code %date%}, {@code %reason%}, {@code %charges%},
     *                      {@code %jailings%}, {@code %released%} and {@code %fines%}
     * @param players       the players it took wanted points off, joined, or null for nobody
     * @param recordsErased whether its records are cleared
     * @param chargeLines   the charge lines, rendered, or null when it took nothing off
     */
    public @NotNull Component body(@NotNull Map<String, String> facts, @Nullable String players,
            boolean recordsErased, @Nullable Component chargeLines) {
        Map<String, String> values = new HashMap<>(heading);
        values.putAll(facts);
        values.put("%players%", MiniMessageUtil.valueOr(players, settings().noPlayersText()));
        Map<String, Component> slots = new HashMap<>();
        slots.put("%records_status%", MiniMessageUtil.parseOrPlain(recordsErased
                ? settings().recordsClearedTextMiniMessage() : settings().recordsNotClearedTextMiniMessage()));
        slots.put("%charge_lines%", chargeLines != null
                ? chargeLines : MiniMessageUtil.parseOrPlain(settings().noChargesTextMiniMessage()));
        return MiniMessageUtil.parseOrPlain(settings().bodyMiniMessage(), values, slots);
    }

    /**
     * One wanted entry the void took off.
     *
     * @param line     {@code %player_name%}, {@code %points%}, {@code %fine%} and {@code %filed%}
     * @param sentence its time, formatted, or null when it has none
     * @param reason   its reason, or null when it has none
     */
    public @NotNull Component chargeLine(@NotNull Map<String, String> line, @Nullable String sentence,
            @Nullable String reason) {
        Map<String, String> values = new HashMap<>(line);
        values.put("%sentence%", MiniMessageUtil.valueOr(sentence, settings().noSentenceText()));
        values.put("%reason%", MiniMessageUtil.valueOr(reason, settings().noReasonText()));
        return text(settings().chargeLineMiniMessage(), values);
    }
}
