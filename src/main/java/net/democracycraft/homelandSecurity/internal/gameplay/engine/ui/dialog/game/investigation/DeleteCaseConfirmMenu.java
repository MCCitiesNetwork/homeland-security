package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.DeleteCaseConfirmMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.DeleteCaseConfirmMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CaseAdministration;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordEraser;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.democracycraft.homelandSecurity.internal.util.Failures;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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

    /** What came off the records, or why it did not. */
    private record RecordsResult(@Nullable CaseRecordEraser.Outcome outcome, @Nullable Throwable failure) {
    }

    private final @NotNull MurderInvestigation investigation;
    private final @NotNull String victimName;
    private final @NotNull CaseRecordEraser.Preview preview;

    DeleteCaseConfirmMenu(@NotNull HomelandSecurity plugin, @NotNull MurderInvestigation investigation,
                          @NotNull String victimName, @NotNull CaseRecordEraser.Preview preview) {
        super(plugin);
        this.investigation = investigation;
        this.victimName = victimName;
        this.preview = preview;
    }

    /** Read as it is now, since {@code /hs reload} swaps the settings. */
    @Override
    protected @NotNull DeleteCaseConfirmMenuConfig text() {
        return new DeleteCaseConfirmMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getDeleteCaseConfirmMenuConfig(),
                CaseAdminMenu.placeholders(investigation, victimName));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new DeleteCaseConfirmMenu(plugin, investigation, victimName, preview);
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
    protected @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style) {
        DeleteCaseConfirmMenuConfig text = text();
        DeleteCaseConfirmMenuSettings settings = text.settings();
        List<DialogBody> body = new ArrayList<>();
        body.add(MenuDialogs.text(style, text.infoText(DisplayValues.statusComponent(investigation.getStatus()),
                investigation.getDetectives().size(), investigation.getClues().size())));
        if (preview.isEmpty()) {
            return body;
        }
        Component kept = preview.keptJailingLines(values -> text.text(settings.keptJailingLineMiniMessage(), values));
        String fines = Cents.format(plugin.getPayoutService(), preview.fineCents());
        body.add(MenuDialogs.text(style, text.recordsText(preview.placeholders(fines), kept)));
        if (preview.fineCents() > 0L) {
            body.add(MenuDialogs.text(style, text.text(settings.finesTextMiniMessage(), Map.of("%fines%", fines))));
        }
        return body;
    }

    /** Lost the admin node while the screen sat open: the dialog closes. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return CaseAdminMenu.access(plugin, player, investigation).adminTools();
    }

    /**
     * Deletes the case. The case is gone, so the player lands where {@link CaseScreens#afterLeaving}
     * says: the case board on their trail, or else the screen they reached the case from, never a
     * screen of the deleted case.
     */
    @Override
    protected @NotNull CompletableFuture<@Nullable Outcome> act(@NotNull Player admin,
                                                                @NotNull DialogResponseView response) {
        Optional<Outcome> stale = CaseAdminMenu.stale(plugin, admin, investigation, victimName);
        if (stale.isPresent()) {
            return stale.get().now();
        }
        CaseAdministration.Deletion deletion = new CaseAdministration(plugin).delete(investigation);
        CompletableFuture<CaseRecordEraser.Outcome> records = deletion.records() != null
                ? deletion.records()
                : CompletableFuture.failedFuture(new IllegalStateException("the records or the jail are still starting up"));

        return records.handle(RecordsResult::new)
                .thenCombine(deletion.rows().handle((_, failure) -> failure), this::statusFor)
                .thenApplyAsync(line -> CaseScreens.afterLeaving(admin, plugin, investigation.getUniqueIdentifier(), line),
                        mainThread(admin));
    }

    /** One line for the whole deletion: what came off the records, or each part that failed. */
    private @NotNull StatusLine statusFor(@NotNull RecordsResult records, @Nullable Throwable rowsFailure) {
        DeleteCaseConfirmMenuConfig text = text();
        DeleteCaseConfirmMenuSettings settings = text.settings();
        List<Component> failures = new ArrayList<>();
        if (records.failure() != null) {
            failures.add(text.text(settings.recordsFailedStatusMiniMessage(),
                    Map.of("%error%", Failures.messageOf(records.failure()))));
        }
        if (rowsFailure != null) {
            failures.add(text.text(settings.rowsFailedStatusMiniMessage(),
                    Map.of("%error%", Failures.messageOf(rowsFailure))));
        }
        if (!failures.isEmpty()) {
            return StatusLine.error(Component.join(JoinConfiguration.newlines(), failures));
        }
        CaseRecordEraser.Outcome outcome = records.outcome();
        return StatusLine.ok(text.text(settings.deletedStatusMiniMessage(), Map.of(
                "%charges%", String.valueOf(outcome == null ? 0 : outcome.charges()),
                "%jailings%", String.valueOf(outcome == null ? 0 : outcome.jailings()),
                "%released%", String.valueOf(outcome == null ? 0 : outcome.released()))));
    }
}
