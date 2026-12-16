package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/**
 * The text of the Voided list, whose rows name a void by its kind and case, and of the Voided
 * button on the case search screen that opens it.
 */
public class VoidedListMenuConfig extends ScreenText<VoidedListMenuSettings> {

    private final @NotNull VoidHeadingSettings headings;

    public VoidedListMenuConfig(@NotNull VoidedListMenuSettings settings, @NotNull VoidHeadingSettings headings) {
        super(settings, Map.of());
        this.headings = headings;
    }

    /**
     * One row's label.
     *
     * @param caseReference the case's reference
     * @param date          when it was voided, formatted
     * @param recordsErased whether its records are cleared; when not, the label carries the marker
     * @param upheld        whether a reviewer marked it upheld; when so, the label ends with the upheld marker
     */
    public @NotNull Component rowLabel(@NotNull VoidKind kind, @NotNull String caseReference,
            @NotNull String date, boolean recordsErased, boolean upheld) {
        Map<String, String> values = new HashMap<>(headings.heading(kind, caseReference));
        values.put("%date%", date);
        Component notCleared = recordsErased
                ? Component.empty() : MiniMessageUtil.parseOrPlain(settings().notClearedMarker());
        Component label = MiniMessageUtil.parseOrPlain(settings().rowLabelMiniMessage(), values,
                Map.of("%not_cleared%", notCleared));
        return upheld ? label.append(MiniMessageUtil.parseOrPlain(settings().upheldMarker())) : label;
    }

    /**
     * {@link #rowLabel(VoidKind, String, String, boolean, boolean)} for a void of a charge filed by hand,
     * which has no case: the filed-by-hand text stands for it.
     */
    public @NotNull Component rowLabel(@NotNull VoidKind kind, @NotNull String date, boolean recordsErased,
            boolean upheld) {
        return rowLabel(kind, headings.filedByHandText(), date, recordsErased, upheld);
    }

    /** The text of one Showing option. */
    public @NotNull Component showingLabel(@NotNull VoidShowing showing) {
        return text(switch (showing) {
            case TO_REVIEW -> settings().showingToReviewLabel();
            case UPHELD -> settings().showingUpheldLabel();
            case RECORDS_NOT_CLEARED -> settings().showingRecordsNotClearedLabel();
            case ALL -> settings().showingAllLabel();
        });
    }

    /**
     * One row's tooltip.
     *
     * @param players the players it took wanted points off, joined; blank for nobody
     * @param charges how many wanted entries it took off
     */
    public @NotNull Component rowTooltip(@NotNull String players, @NotNull String voidedBy,
            @NotNull String reason, int charges) {
        return text(settings().rowTooltipMiniMessage(), Map.of(
                "%voided_by%", voidedBy,
                "%reason%", reason,
                "%charges%", String.valueOf(charges),
                "%players%", MiniMessageUtil.valueOr(players, settings().noPlayersText())));
    }
}
