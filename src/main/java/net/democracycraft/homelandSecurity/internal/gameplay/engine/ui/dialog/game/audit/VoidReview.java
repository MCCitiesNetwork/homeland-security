package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.audit;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.RecordVoid;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.RecordVoider;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidRefusal;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidReplies;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidReviewActions;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidRules;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidedCharge;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * What the void review screens share: the void as it stands now, what the viewer may do with it,
 * and how a void's facts read on screen. Their lines for a refusal or a failure are
 * {@link VoidReplies}, which every void screen shares.
 */
final class VoidReview {

    private VoidReview() {
    }

    /** What the viewer may do with the void now. Every screen builds its buttons from this, and every handler asks again. */
    static @NotNull VoidReviewActions actions(@NotNull RecordVoider voider, @NotNull Player viewer,
            @NotNull UUID voidUuid) {
        return VoidReviewActions.of(voider.find(voidUuid),
                VoidedListMenu.PERMISSION.has(viewer),
                HomelandSecurityPermission.ADMIN_TOOLS.has(viewer));
    }

    /**
     * Why a click on a screen was not acted on: the refusal the voider would give now, or that the void
     * is gone. Empty when the void still allows it. A lost node is not this: a confirmation asks
     * {@code permitted} for that.
     *
     * @param action what was clicked, or null for opening a void or its case, which only needs the
     *               void to exist
     */
    private static @NotNull Optional<VoidRefusal> refusal(@NotNull RecordVoider voider, @NotNull UUID voidUuid,
            @Nullable VoidRules.ReviewAction action) {
        Optional<RecordVoid> current = voider.find(voidUuid);
        return action == null
                ? current.isEmpty() ? Optional.of(VoidRefusal.NOT_VOIDED) : Optional.empty()
                : VoidRules.reviewRefusal(current, action);
    }

    /**
     * What a confirmation lands with when its void changed while it sat on screen: the screen under it
     * with the refusal at the top. Empty when the void still allows the action. A confirmation returns
     * it from {@code act}.
     */
    static @NotNull Optional<ConfirmScreen.Outcome> stale(@NotNull RecordVoider voider, @NotNull UUID voidUuid,
            @NotNull VoidRules.ReviewAction action) {
        return refusal(voider, voidUuid, action).map(why ->
                ConfirmScreen.Outcome.done(StatusLine.error(VoidReplies.refusalText(why))));
    }

    /**
     * Says why a click on a list or review screen was not acted on, at the top of the screen under any
     * confirmation. A lost node is the engine gate's to answer, so a click with no refusal shows nothing.
     *
     * @return true when a refusal was shown
     */
    static boolean reportStale(@NotNull RecordVoider voider, @NotNull Player viewer, @NotNull UUID voidUuid,
            @Nullable VoidRules.ReviewAction action) {
        Optional<VoidRefusal> why = refusal(voider, voidUuid, action);
        why.ifPresent(refusal -> MenuNavigator.complete(viewer, StatusLine.error(VoidReplies.refusalText(refusal))));
        return why.isPresent();
    }

    /** The case's reference, or null for a charge filed by hand. */
    static @Nullable String caseReference(@NotNull RecordVoid recordVoid) {
        return recordVoid.caseId() == null ? null : CaseReference.of(recordVoid.caseId());
    }

    /** The players' names joined, or null when there are none. */
    static @Nullable String players(@NotNull Collection<UUID> players) {
        if (players.isEmpty()) {
            return null;
        }
        return PlayerNames.displayNames(players);
    }

    /** The placeholders of one snapshot charge, except its sentence and reason, which may be missing. */
    static @NotNull Map<String, String> chargeValues(@NotNull HomelandSecurity plugin, @NotNull VoidedCharge charge) {
        Map<String, String> values = new HashMap<>();
        values.put("%player_name%", PlayerNames.displayName(charge.criminal()));
        values.put("%points%", String.valueOf(charge.wantedPoints()));
        values.put("%fine%", Cents.format(plugin.getPayoutService(), charge.fineCents()));
        values.put("%filed%", DisplayValues.dateTime(charge.filedAtEpochMs()));
        return values;
    }

    /** The charge's time, formatted, or null for a charge filed before charges had one. */
    static @Nullable String sentence(@NotNull VoidedCharge charge) {
        Integer minutes = charge.sentenceMinutes();
        return minutes == null ? null : DurationUtil.format(minutes * 60_000L);
    }
}
