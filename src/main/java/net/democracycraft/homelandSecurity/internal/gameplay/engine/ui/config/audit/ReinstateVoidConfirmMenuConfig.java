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

    /** @param caseReference the case's reference, or null for a charge filed by hand */
    public ReinstateVoidConfirmMenuConfig(@NotNull ReinstateVoidConfirmMenuSettings settings,
            @NotNull VoidHeadingSettings headings, @NotNull VoidKind kind, @Nullable String caseReference) {
        this(settings, kind, headings.heading(
                kind == VoidKind.CASE ? settings.kindCaseText() : settings.kindChargeText(), caseReference));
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
     * @param chargeLines the charge lines, rendered, or null when there are none
     */
    public @NotNull Component infoText(int charges, @Nullable Component chargeLines) {
        Map<String, String> values = new HashMap<>(heading);
        values.put("%charges%", String.valueOf(charges));
        Map<String, Component> slots = new HashMap<>();
        slots.put("%case_note%", kind == VoidKind.CASE
                ? MiniMessageUtil.parseOrPlain(settings().caseNoteTextMiniMessage()) : Component.empty());
        slots.put("%charge_lines%", chargeLines != null
                ? chargeLines : MiniMessageUtil.parseOrPlain(settings().noChargesTextMiniMessage()));
        return MiniMessageUtil.parseOrPlain(settings().infoTextMiniMessage(), values, slots);
    }

    /**
     * One wanted entry filed again.
     *
     * @param line   {@code %player_name%} and {@code %points%}
     * @param reason its reason, or null when it has none
     */
    public @NotNull Component chargeLine(@NotNull Map<String, String> line, @Nullable String reason) {
        Map<String, String> values = new HashMap<>(line);
        values.put("%reason%", MiniMessageUtil.valueOr(reason, settings().noReasonText()));
        return text(settings().chargeLineMiniMessage(), values);
    }
}
