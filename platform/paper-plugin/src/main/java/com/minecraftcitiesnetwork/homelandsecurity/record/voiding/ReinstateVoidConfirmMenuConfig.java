package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The text of the confirmation shown before a void is reinstated, which composes what reinstating
 * does from one line per wanted entry.
 * <p>
 * Screen-wide placeholders: {@code %kind%} and {@code %case_reference%}, which reads the
 * filed-by-hand text for a charge with no case. Why a reinstate was refused or failed is said by
 * {@code messages.yml}, which every void screen shares.
 */
public class ReinstateVoidConfirmMenuConfig extends ScreenText<ReinstateVoidConfirmMenuSettings> {

    private final @NotNull VoidKind kind;
    private final @NotNull Map<String, String> heading;

    /** @param caseReference the case's reference */
    public ReinstateVoidConfirmMenuConfig(@NotNull ReinstateVoidConfirmMenuSettings settings,
            @NotNull VoidHeadingSettings headings, @NotNull VoidKind kind, @NotNull String caseReference) {
        this(settings, kind, headings.heading(
                kind == VoidKind.CASE ? settings.kindCaseText() : settings.kindChargeText(), caseReference));
    }

    /** The text for a void of a charge filed by hand, which has no case: the filed-by-hand text stands for it. */
    public ReinstateVoidConfirmMenuConfig(@NotNull ReinstateVoidConfirmMenuSettings settings,
            @NotNull VoidHeadingSettings headings, @NotNull VoidKind kind) {
        this(settings, headings, kind, headings.filedByHandText());
    }

    private ReinstateVoidConfirmMenuConfig(@NotNull ReinstateVoidConfirmMenuSettings settings, @NotNull VoidKind kind,
            @NotNull Map<String, String> heading) {
        super(settings, heading);
        this.kind = kind;
        this.heading = heading;
    }

    /**
     * What reinstating does.
     *
     * @param charges     how many wanted entries are filed again
     * @param chargeLines the charge lines, rendered, in order; empty when there are none
     * @param caseNote    what becomes of the case, from {@link #caseNote(InvestigationStatus)} or
     *                    {@link #caseNoteNotKnown()}
     */
    public @NotNull Component infoText(int charges, @NotNull List<Component> chargeLines, @NotNull Component caseNote) {
        Map<String, String> values = new HashMap<>(heading);
        values.put("%charges%", String.valueOf(charges));
        Map<String, Component> slots = new HashMap<>();
        slots.put("%case_note%", caseNote);
        slots.put("%charge_lines%", chargeLines.isEmpty()
                ? MiniMessageUtil.parseOrPlain(settings().noChargesTextMiniMessage()) : VoidLines.joined(chargeLines));
        return MiniMessageUtil.parseOrPlain(settings().infoLine(), values, slots);
    }

    /**
     * What reinstating does to the case, which had {@code statusBeforeVoid} when it was voided:
     * it comes back cold when that status needed the scene the void tore down, and as it was
     * otherwise. Nothing for a void of one wanted entry.
     */
    public @NotNull Component caseNote(@NotNull InvestigationStatus statusBeforeVoid) {
        if (kind != VoidKind.CASE) {
            return Component.empty();
        }
        InvestigationStatus comesBackAs = VoidRules.reinstatedStatus(statusBeforeVoid);
        if (comesBackAs != statusBeforeVoid) {
            return MiniMessageUtil.parseOrPlain(settings().caseBackColdTextMiniMessage());
        }
        return MiniMessageUtil.parseOrPlain(settings().caseBackAsTextMiniMessage(), Map.of(),
                Map.of("%status%", DisplayValues.statusComponent(comesBackAs)));
    }

    /** What reinstating does to the case, when its stored status could not be read: the general rule. */
    public @NotNull Component caseNoteNotKnown() {
        return kind == VoidKind.CASE
                ? MiniMessageUtil.parseOrPlain(settings().caseNoteTextMiniMessage()) : Component.empty();
    }

    /**
     * One wanted entry filed again.
     *
     * @param line   {@code %player_name%} and {@code %points%}
     * @param reason its reason; blank when it has none
     */
    public @NotNull Component chargeLine(@NotNull Map<String, String> line, @NotNull String reason) {
        Map<String, String> values = new HashMap<>(line);
        values.put("%reason%", MiniMessageUtil.valueOr(reason, settings().noReasonText()));
        return text(settings().chargeEntry(), values);
    }
}
