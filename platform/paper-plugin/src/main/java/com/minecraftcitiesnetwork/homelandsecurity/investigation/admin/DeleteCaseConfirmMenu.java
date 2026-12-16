package com.minecraftcitiesnetwork.homelandsecurity.investigation.admin;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.fine.Cents;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScreens;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.record.CaseRecordEraser;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Asks before a case is deleted from Case Admin, saying what {@code /hs admin investigation delete}
 * prints: the case, and the eraser's preview of what comes off criminal records. Confirming does
 * what {@code delete <case> confirm} does, through {@link CaseAdministration#delete}. Once the
 * records and the rows are done, the player lands on the case board or the screen they reached the
 * case from, with what happened at the top.
 */
public class DeleteCaseConfirmMenu extends ConfirmScreen {

    /** This feature's view of the plugin, beside the base class's, which keeps only what every confirmation needs. */
    private final @NotNull InvestigationHost investigationHost;

    /** What came off the records, or why it did not. */
    private sealed interface RecordsResult permits RecordsErased, RecordsFailed {
    }

    /** The records came off. */
    private record RecordsErased(@NotNull CaseRecordEraser.Outcome outcome) implements RecordsResult {
    }

    /** The records could not be taken off. */
    private record RecordsFailed(@NotNull Throwable failure) implements RecordsResult {
    }

    private final @NotNull MurderInvestigation investigation;
    private final @NotNull String victimName;
    private final @NotNull CaseRecordEraser.Preview preview;

    DeleteCaseConfirmMenu(@NotNull InvestigationHost plugin, @NotNull MurderInvestigation investigation,
                          @NotNull String victimName, @NotNull CaseRecordEraser.Preview preview) {
        super(plugin);
        this.investigationHost = plugin;
        this.investigation = investigation;
        this.victimName = victimName;
        this.preview = preview;
    }

    /** Read as it is now, since {@code /hs reload} swaps the settings. */
    @Override
    protected @NotNull DeleteCaseConfirmMenuConfig text() {
        return new DeleteCaseConfirmMenuConfig(
                investigationHost.investigationMenuConfigProvider().deleteCaseConfirmMenuConfig(),
                CaseAdminMenu.placeholders(investigation, victimName));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new DeleteCaseConfirmMenu(investigationHost, investigation, victimName, preview);
    }

    @Override
    protected @NotNull ButtonRole role() {
        return ButtonRole.IRREVERSIBLE;
    }

    @Override
    protected @NotNull Component confirmLabel() {
        DeleteCaseConfirmMenuConfig text = text();
        return text.text(text.settings().confirmLabel());
    }

    /** The case, then what comes off the records and the fines, as the command prints them. */
    @Override
    protected @NotNull List<? extends DialogBody> details(@NotNull DialogStyle style) {
        DeleteCaseConfirmMenuConfig text = text();
        DeleteCaseConfirmMenuSettings settings = text.settings();
        List<DialogBody> body = new ArrayList<>();
        body.add(MenuDialogs.text(style, text.infoText(DisplayValues.statusComponent(investigation.status()),
                investigation.detectives().size(), investigation.clues().size())));
        if (preview.isEmpty()) {
            return body;
        }
        Component kept = preview.keptJailingLines(values -> text.text(settings.keptJailingEntry(), values));
        String fines = Cents.format(investigationHost.payoutService(), preview.fineCents());
        body.add(MenuDialogs.text(style, text.recordsText(preview.placeholders(fines), kept)));
        if (preview.fineCents() > 0L) {
            body.add(MenuDialogs.text(style, text.text(settings.finesTextMiniMessage(), Map.of("%fines%", fines))));
        }
        return body;
    }

    /** Lost the admin node while the screen sat open: the dialog closes. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return CaseAdminMenu.access(investigationHost, player, investigation).adminTools();
    }

    /**
     * Deletes the case. The case is gone, so the player lands where {@link CaseScreens#afterLeaving}
     * says: the case board on their trail, or else the screen they reached the case from, never a
     * screen of the deleted case.
     */
    @Override
    protected @NotNull CompletableFuture<Outcome> act(@NotNull Player admin,
                                                                @NotNull DialogResponseView response) {
        Optional<Outcome> stale = CaseAdminMenu.stale(investigationHost, admin, investigation, victimName);
        if (stale.isPresent()) {
            return stale.get().now();
        }
        CaseAdministration.Deletion deletion = new CaseAdministration(investigationHost).delete(investigation);
        CompletableFuture<CaseRecordEraser.Outcome> records = deletion.records()
                .orElseGet(() -> CompletableFuture.failedFuture(new IllegalStateException("the records or the jail are still starting up")));

        return records.<RecordsResult>handle((outcome, failure) -> failure == null
                        ? new RecordsErased(outcome) : new RecordsFailed(failure))
                .thenCombine(deletion.rows().handle((_, failure) -> failure == null
                        ? List.<Throwable>of() : List.of(failure)), this::statusFor)
                .thenApplyAsync(line -> CaseScreens.afterLeaving(admin, investigationHost, investigation.uniqueIdentifier(), line),
                        mainThread(admin));
    }

    /** One line for the whole deletion: what came off the records, or each part that failed. */
    private @NotNull StatusLine statusFor(@NotNull RecordsResult records, @NotNull List<Throwable> rowsFailures) {
        DeleteCaseConfirmMenuConfig text = text();
        DeleteCaseConfirmMenuSettings settings = text.settings();
        List<Component> failures = new ArrayList<>();
        if (records instanceof RecordsFailed failed) {
            failures.add(text.text(settings.recordsFailedStatusMiniMessage(),
                    Map.of("%error%", Failures.messageOf(failed.failure()))));
        }
        for (Throwable rowsFailure : rowsFailures) {
            failures.add(text.text(settings.rowsFailedStatusMiniMessage(),
                    Map.of("%error%", Failures.messageOf(rowsFailure))));
        }
        if (!failures.isEmpty()) {
            return StatusLine.error(Component.join(JoinConfiguration.newlines(), failures));
        }
        CaseRecordEraser.Outcome outcome = ((RecordsErased) records).outcome();
        return StatusLine.ok(text.text(settings.deletedResult(), Map.of(
                "%charges%", String.valueOf(outcome.charges()),
                "%jailings%", String.valueOf(outcome.jailings()),
                "%released%", String.valueOf(outcome.released()))));
    }
}
