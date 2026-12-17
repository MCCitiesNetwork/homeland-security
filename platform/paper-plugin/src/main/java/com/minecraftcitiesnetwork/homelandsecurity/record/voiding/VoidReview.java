package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.fine.Cents;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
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
     * @param action what was clicked
     */
    private static @NotNull Optional<VoidRefusal> refusal(@NotNull RecordVoider voider, @NotNull UUID voidUuid,
            @NotNull VoidRules.ReviewAction action) {
        return VoidRules.reviewRefusal(voider.find(voidUuid), action);
    }

    /** {@link #refusal} for opening a void or its case, which only needs the void to exist. */
    private static @NotNull Optional<VoidRefusal> refusal(@NotNull RecordVoider voider, @NotNull UUID voidUuid) {
        return voider.find(voidUuid).isEmpty() ? Optional.of(VoidRefusal.NOT_VOIDED) : Optional.empty();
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
            @NotNull VoidRules.ReviewAction action) {
        return report(viewer, refusal(voider, voidUuid, action));
    }

    /** {@link #reportStale(RecordVoider, Player, UUID, VoidRules.ReviewAction)} for opening a void or its case. */
    static boolean reportStale(@NotNull RecordVoider voider, @NotNull Player viewer, @NotNull UUID voidUuid) {
        return report(viewer, refusal(voider, voidUuid));
    }

    private static boolean report(@NotNull Player viewer, @NotNull Optional<VoidRefusal> why) {
        why.ifPresent(refusal -> MenuNavigator.complete(viewer, StatusLine.error(VoidReplies.refusalText(refusal))));
        return why.isPresent();
    }

    /** The case's reference; empty for a charge filed by hand. */
    static @NotNull Optional<String> caseReference(@NotNull RecordVoid recordVoid) {
        return recordVoid.caseId().map(CaseReference::label);
    }

    /** The players' names joined; empty when there are none. */
    static @NotNull String players(@NotNull Collection<UUID> players) {
        if (players.isEmpty()) {
            return "";
        }
        return PlayerNames.displayNames(players);
    }

    /** The placeholders of one snapshot charge, except its sentence and reason, which may be missing. */
    static @NotNull Map<String, String> chargeValues(@NotNull RecordHost plugin, @NotNull VoidedCharge charge) {
        Map<String, String> values = new HashMap<>();
        values.put("%player_name%", PlayerNames.displayName(charge.criminal()));
        values.put("%points%", String.valueOf(charge.wantedPoints()));
        values.put("%fine%", Cents.format(plugin.payoutService(), charge.fineCents()));
        values.put("%filed%", DisplayValues.dateTime(charge.filedAtEpochMs()));
        return values;
    }

    /** The charge's time, formatted, or null for a charge filed before charges had one. */
    static @NotNull String sentence(@NotNull VoidedCharge charge) {
        OptionalInt minutes = charge.sentenceMinutes();
        return minutes.isPresent() ? DurationUtil.format(minutes.getAsInt() * 60_000L) : "";
    }
}
