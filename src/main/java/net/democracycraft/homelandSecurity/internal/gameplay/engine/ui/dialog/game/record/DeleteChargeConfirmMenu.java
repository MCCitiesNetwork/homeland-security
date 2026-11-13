package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.DeleteChargeConfirmMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordEraser;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Asks before one wanted charge is deleted outright, then deletes it.
 * <p>
 * The body is what {@code /hs admin wanted <player> delete <reason>} prints: the charge, the jailings
 * and sentences it takes with it, the fines cancelled, and each jailing kept. Confirming does what
 * {@code delete <reason> confirm} does, through {@link CaseRecordEraser#eraseCharge}. Unlike Void
 * Charge, nothing is kept for review. A delete that goes through lands on the wanted points list with
 * a status line at the top.
 */
public class DeleteChargeConfirmMenu extends ConfirmScreen {

    private final @NotNull CriminalRecord record;
    private final @NotNull String playerName;
    private final @NotNull WantedLevelHistoryEntryDto charge;
    private final @NotNull CaseRecordEraser eraser;
    private final @NotNull CaseRecordEraser.Preview preview;

    private DeleteChargeConfirmMenu(@NotNull HomelandSecurity plugin, @NotNull CaseRecordEraser eraser,
                                    @NotNull CriminalRecord record,
                                    @NotNull String playerName, @NotNull WantedLevelHistoryEntryDto charge,
                                    @NotNull CaseRecordEraser.Preview preview) {
        super(plugin);
        this.eraser = eraser;
        this.record = record;
        this.playerName = playerName;
        this.charge = charge;
        this.preview = preview;
    }

    /**
     * Shows the confirmation on top of the wanted entry screen. Main thread.
     *
     * @param eraser  the eraser the way in found, so the click does not look for it again
     * @param preview what deleting the charge takes off, from {@link CaseRecordEraser#previewCharge}
     */
    static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin, @NotNull CaseRecordEraser eraser,
                     @NotNull CriminalRecord record,
                     @NotNull String playerName, @NotNull WantedLevelHistoryEntryDto charge,
                     @NotNull CaseRecordEraser.Preview preview) {
        MenuNavigator.open(viewer, new DeleteChargeConfirmMenu(plugin, eraser, record, playerName, charge, preview));
    }

    /** Read as it is now, since {@code /hs reload} swaps the settings. */
    @Override
    protected @NotNull ScreenText<DeleteChargeConfirmMenuSettings> text() {
        // The charge is described exactly as the wanted entry screen it was opened from describes it.
        Map<String, String> placeholders = WantedEntryPlaceholders.of(plugin, record, playerName, charge, Map.of())
                .placeholders();
        return new ScreenText<>(plugin.getDeleteChargeConfirmMenuConfig(), placeholders);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new DeleteChargeConfirmMenu(plugin, eraser, record, playerName, charge, preview);
    }

    @Override
    protected @NotNull ButtonRole role() {
        return ButtonRole.IRREVERSIBLE;
    }

    @Override
    protected @NotNull Component confirmLabel() {
        ScreenText<DeleteChargeConfirmMenuSettings> text = text();
        return text.text(text.settings().confirmLabel());
    }

    /** The click arrives from the client, so the permission is asked again rather than trusted to the button. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return HomelandSecurityPermission.ADMIN_TOOLS.has(player);
    }

    /** The command's preview lines, one per line, then the line saying nothing is kept. */
    @Override
    protected @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style) {
        ScreenText<DeleteChargeConfirmMenuSettings> text = text();
        DeleteChargeConfirmMenuSettings settings = text.settings();
        List<Component> lines = new ArrayList<>();
        lines.add(text.text(settings.infoMiniMessage(), Map.of(
                "%jailings%", String.valueOf(preview.jailings()),
                "%released%", String.valueOf(preview.released()))));
        if (preview.fineCents() > 0L) {
            lines.add(text.text(settings.finesMiniMessage(),
                    Map.of("%amount%", Cents.format(plugin.getPayoutService(), preview.fineCents()))));
        }
        for (CaseRecordEraser.KeptJailingRow kept : preview.keptJailings()) {
            lines.add(text.text(settings.keptJailingMiniMessage(), kept.placeholders()));
        }
        lines.add(text.text(settings.noReviewMiniMessage()));
        return List.of(MenuDialogs.text(style, Component.join(JoinConfiguration.newlines(), lines)));
    }

    /** Asks again that the charge is still on the record, then deletes it, as the command's confirm does. */
    @Override
    protected @NotNull CompletableFuture<@Nullable Outcome> act(@NotNull Player admin,
                                                                @NotNull DialogResponseView response) {
        ScreenText<DeleteChargeConfirmMenuSettings> text = text();
        if (!CaseRecordEraser.isOnRecord(record, charge.changeUuid())) {
            return Outcome.error(text.text(text.settings().notOnRecordStatus()),
                    WantedLevelHistoryMenu.class).now();
        }

        int oldLevel = record.getWantedLevel();
        CaseRecordEraser.Outcome outcome = eraser.eraseCharge(record, charge.changeUuid());
        return Outcome.ok(deletedStatus(text, oldLevel, outcome),
                WantedLevelHistoryMenu.class).now();
    }

    /** What the command says once the charge is deleted, as one status line. */
    private @NotNull Component deletedStatus(@NotNull ScreenText<DeleteChargeConfirmMenuSettings> text, int oldLevel,
                                             @NotNull CaseRecordEraser.Outcome outcome) {
        DeleteChargeConfirmMenuSettings settings = text.settings();
        List<Component> lines = new ArrayList<>();
        lines.add(text.text(settings.deletedStatus(), Map.of(
                "%from%", String.valueOf(oldLevel),
                "%to%", String.valueOf(record.getWantedLevel()),
                "%jailings%", String.valueOf(outcome.jailings()),
                "%released%", String.valueOf(outcome.released()))));
        for (CaseRecordEraser.KeptJailingReport kept : outcome.kept()) {
            Map<String, String> row = kept.row().placeholders();
            lines.add(text.text(settings.keptJailingStatus(), row));
            if (kept.reasonsNotFound() > 0) {
                lines.add(text.text(settings.reasonNotFoundStatus(), row));
            }
        }
        return Component.join(JoinConfiguration.newlines(), lines);
    }
}
