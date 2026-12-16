package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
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

    /** @param caseReference the case's reference */
    public VoidDetailMenuConfig(@NotNull VoidDetailMenuSettings settings, @NotNull VoidHeadingSettings headings,
            @NotNull VoidKind kind, @NotNull String caseReference) {
        this(settings, headings.heading(kind, caseReference));
    }

    /** The text for a void of a charge filed by hand, which has no case: the filed-by-hand text stands for it. */
    public VoidDetailMenuConfig(@NotNull VoidDetailMenuSettings settings, @NotNull VoidHeadingSettings headings,
            @NotNull VoidKind kind) {
        this(settings, headings, kind, headings.filedByHandText());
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
     * @param players       the players it took wanted points off, joined; blank for nobody
     * @param recordsErased whether its records are cleared
     * @param chargeLines   the charge lines, rendered, in order; empty when it took nothing off
     */
    public @NotNull Component body(@NotNull Map<String, String> facts, @NotNull String players,
            boolean recordsErased, @NotNull List<Component> chargeLines) {
        Map<String, String> values = new HashMap<>(heading);
        values.putAll(facts);
        values.put("%players%", MiniMessageUtil.valueOr(players, settings().noPlayersText()));
        Map<String, Component> slots = new HashMap<>();
        slots.put("%records_status%", MiniMessageUtil.parseOrPlain(recordsErased
                ? settings().recordsClearedTextMiniMessage() : settings().recordsNotClearedTextMiniMessage()));
        slots.put("%charge_lines%", chargeLines.isEmpty()
                ? MiniMessageUtil.parseOrPlain(settings().noChargesTextMiniMessage()) : VoidLines.joined(chargeLines));
        return MiniMessageUtil.parseOrPlain(settings().bodyLine(), values, slots);
    }

    /**
     * One wanted entry the void took off.
     *
     * @param line     {@code %player_name%}, {@code %points%}, {@code %fine%} and {@code %filed%}
     * @param sentence its time, formatted; blank when it has none
     * @param reason   its reason; blank when it has none
     */
    public @NotNull Component chargeLine(@NotNull Map<String, String> line, @NotNull String sentence,
            @NotNull String reason) {
        Map<String, String> values = new HashMap<>(line);
        values.put("%sentence%", MiniMessageUtil.valueOr(sentence, settings().noSentenceText()));
        values.put("%reason%", MiniMessageUtil.valueOr(reason, settings().noReasonText()));
        return text(settings().chargeEntry(), values);
    }
}
