package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ReasonConfirmMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.fine.Cents;
import com.minecraftcitiesnetwork.homelandsecurity.record.CaseRecordEraser;
import com.minecraftcitiesnetwork.homelandsecurity.record.CaseRecordErasure;
import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedEntryPlaceholders;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedLevelHistoryMenu;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Asks why before one wanted charge is voided, then voids it.
 * <p>
 * A void takes off the record what a delete would - the charge's points, the jailing it alone led
 * to or its minutes from a shared one, its fine - but keeps the charge under the reason typed here,
 * so it can be reviewed and reinstated. It works on served charges as well as outstanding ones. The
 * screen says what comes off, from the preview the wanted entry screen worked out.
 * <p>
 * Confirming asks the cheap things again - the permission, and that the charge is still on the
 * record - and {@link RecordVoider#voidCharge} works out the rest once more, since somebody else
 * can void or delete the charge while this sits on screen.
 */
public class VoidChargeConfirmMenu extends ReasonConfirmMenu<VoidChargeConfirmMenuConfig> {

    /** This feature's view of the plugin, beside the base class's, which keeps only what every confirmation needs. */
    private final @NotNull RecordHost recordHost;

    private final @NotNull RecordVoider voider;
    private final @NotNull CriminalRecord record;
    private final @NotNull CaseRecordEraser.Preview preview;
    private final @NotNull WantedLevelHistoryEntryDto charge;

    private VoidChargeConfirmMenu(
            @NotNull VoidChargeConfirmMenuConfig config,
            @NotNull RecordHost plugin,
            @NotNull RecordVoider voider,
            @NotNull CriminalRecord record,
            @NotNull CaseRecordEraser.Preview preview,
            @NotNull WantedLevelHistoryEntryDto charge
    ) {
        super(plugin, config);
        this.recordHost = plugin;
        this.voider = voider;
        this.record = record;
        this.preview = preview;
        this.charge = charge;
    }

    /**
     * Shows the confirmation for one charge on top of the wanted entry screen. Cancel goes back to
     * it, and a void that goes through lands on the wanted points list. Main thread.
     *
     * @param viewer       who is voiding it
     * @param plugin       the plugin
     * @param voider       voids the charge
     * @param record       the record the charge is on
     * @param playerName   the name of the player the record belongs to
     * @param preview      what voiding the charge takes off, from {@link RecordVoider#previewCharge}
     * @param charge       the charge to void
     */
    public static void open(
            @NotNull Player viewer,
            @NotNull RecordHost plugin,
            @NotNull RecordVoider voider,
            @NotNull CriminalRecord record,
            @NotNull String playerName,
            @NotNull CaseRecordEraser.Preview preview,
            @NotNull WantedLevelHistoryEntryDto charge
    ) {
        // The charge is described exactly as the wanted entry screen it was opened from describes it.
        Map<String, String> placeholders =
                WantedEntryPlaceholders.of(plugin, record, playerName, charge, Map.of()).placeholders();
        VoidChargeConfirmMenuConfig config = new VoidChargeConfirmMenuConfig(plugin.voidChargeConfirmMenuConfig(),
                placeholders);
        MenuNavigator.open(viewer, new VoidChargeConfirmMenu(config, plugin, voider, record, preview, charge));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new VoidChargeConfirmMenu(text, recordHost, voider, record, preview, charge);
    }

    @Override
    protected @NotNull List<? extends DialogBody> details(@NotNull DialogStyle style) {
        return List.of(MenuDialogs.text(style, text.info(effect())));
    }

    /**
     * The click arrives from the client, so the permission is asked again rather than trusted to the
     * button having been shown.
     */
    @Override
    public boolean permitted(@NotNull Player player) {
        return HomelandSecurityPermission.VOID.has(player);
    }

    /** The effect lines that apply, from the preview's one plan, one per line. */
    private @NotNull Component effect() {
        VoidChargeConfirmMenuSettings settings = text.settings();
        List<Component> lines = new ArrayList<>();
        lines.add(text.text(settings.effectRemovalLine()));
        for (CaseRecordErasure.Plan plan : preview.plans()) {
            if (plan.wantedPointsToRemove() > 0) {
                lines.add(text.text(settings.effectLevelLine(),
                        Map.of("%points_removed%", String.valueOf(plan.wantedPointsToRemove()))));
            }
            if (plan.jailingsDeleted() > 0) {
                lines.add(text.text(settings.effectJailingLine(),
                        Map.of("%jailings%", String.valueOf(plan.jailingsDeleted()))));
            }
        }
        for (CaseRecordEraser.KeptJailingRow kept : preview.keptJailings()) {
            lines.add(text.text(settings.effectKeptEntry(), kept.placeholders()));
        }
        if (preview.released() > 0) {
            lines.add(text.text(settings.effectReleasedLine()));
        }
        if (preview.fineCents() > 0) {
            lines.add(text.text(settings.effectFineLine(),
                    Map.of("%fine_cancelled%", Cents.format(recordHost.payoutService(), preview.fineCents()))));
        }
        return Component.join(JoinConfiguration.newlines(), lines);
    }

    /**
     * Re-checks, then voids. A blank reason shows the confirmation again saying one is needed. A void
     * that goes through lands on the wanted points list with a status line at the top. A refusal or
     * a failure is said at the top of the wanted entry screen.
     */
    @Override
    protected @NotNull CompletableFuture<Outcome> actWithReason(
            @NotNull Player officer, @NotNull String reason) {
        if (!CaseRecordEraser.isOnRecord(record, charge.changeUuid())) {
            return Outcome.done(StatusLine.error(VoidReplies.refusalText(VoidRefusal.NOTHING_TO_TAKE_OFF))).now();
        }

        // The charge is gone even when its records were not cleared, so the officer lands on the
        // wanted points list, or on the screen under this one when the list is not on the trail.
        return VoidOutcomes.of(voider.voidCharge(officer, record, charge.changeUuid(), reason),
                WantedLevelHistoryMenu.class::isInstance, this::voidedStatus);
    }

    /** Main thread: the voider completes there. */
    private @NotNull Component voidedStatus(@NotNull CaseRecordEraser.Outcome outcome) {
        return text.voidedStatus(
                String.valueOf(record.wantedLevel()),
                String.valueOf(outcome.jailings()),
                String.valueOf(outcome.released()));
    }
}
