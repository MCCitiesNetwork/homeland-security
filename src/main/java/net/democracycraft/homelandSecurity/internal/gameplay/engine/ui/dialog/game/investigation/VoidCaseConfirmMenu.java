package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.VoidCaseConfirmMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.ReasonConfirmMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.audit.VoidOutcomes;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordEraser;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.RecordVoider;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidRefusal;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidReplies;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Asks why before a whole case is voided, then voids it.
 * <p>
 * A void takes off every record what deleting the case would, so the screen says exactly that, from
 * the eraser's preview: the charges and jailings erased, who is released, the fines cancelled or
 * refunded, and each jailing kept with the minutes coming off it. The case itself is kept for review.
 * <p>
 * Confirming asks the cheap things again - the permission, and that the case is still in play - and
 * {@link RecordVoider#voidCase} re-checks everything else before it changes anything.
 */
public class VoidCaseConfirmMenu extends ReasonConfirmMenu<VoidCaseConfirmMenuConfig> {

    private final @NotNull RecordVoider voider;
    private final @NotNull MurderInvestigation investigation;
    private final @NotNull String victimName;
    private final @NotNull CaseRecordEraser.Preview preview;

    private VoidCaseConfirmMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull RecordVoider voider,
            @NotNull MurderInvestigation investigation,
            @NotNull String victimName,
            @NotNull CaseRecordEraser.Preview preview
    ) {
        super(plugin, new VoidCaseConfirmMenuConfig(
                plugin.getVoidCaseConfirmMenuConfig(),
                Map.of("%case_reference%", CaseReference.of(investigation.getUniqueIdentifier()),
                        "%victim_name%", victimName)));
        this.voider = voider;
        this.investigation = investigation;
        this.victimName = victimName;
        this.preview = preview;
    }

    /**
     * Works out what the void would take off, then shows the confirmation on top of the case screen.
     * The preview reads the records off the main thread and completes on it.
     *
     * @param voider voids the case, and works out what it takes off
     */
    public static void open(
            @NotNull Player viewer,
            @NotNull HomelandSecurity plugin,
            @NotNull RecordVoider voider,
            @NotNull MurderInvestigation investigation,
            @NotNull String victimName
    ) {
        MenuNavigator.show(plugin, viewer, MenuNavigator.Placement.ON_TOP,
                voider.previewCase(investigation), preview ->
                        Opening.screen(new VoidCaseConfirmMenu(plugin, voider, investigation, victimName, preview)));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new VoidCaseConfirmMenu(plugin, voider, investigation, victimName, preview);
    }

    @Override
    protected @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style) {
        return List.of(MenuDialogs.text(style, infoText()));
    }

    @Override
    public boolean permitted(@NotNull Player player) {
        return HomelandSecurityPermission.VOID.has(player);
    }

    private @NotNull Component infoText() {
        if (preview.isEmpty()) {
            return text.text(text.settings().nothingToEraseTextMiniMessage());
        }
        Map<String, String> effect = preview.placeholders(Cents.format(plugin.getPayoutService(), preview.fineCents()));
        return text.info(effect, preview.keptJailingLines(
                values -> text.text(text.settings().keptJailingLineMiniMessage(), values)));
    }

    @Override
    protected @NotNull CompletableFuture<@Nullable Outcome> actWithReason(
            @NotNull Player officer, @NotNull String reason) {
        // The click arrives from the client, and the case can have been voided, deleted or unloaded
        // while this sat on screen.
        Optional<VoidRefusal> refusal = voider.caseRefusal(investigation);
        if (refusal.isPresent()) {
            return Outcome.done(StatusLine.error(VoidReplies.refusalText(refusal.get()))).now();
        }

        // The case leaves gameplay even when its records were not cleared, so the officer lands on the
        // case board, or on the read-only case screen when the board is not on the trail.
        return voider.voidCase(officer, investigation, reason).handle((result, failure) -> VoidOutcomes.of(
                result, failure, CaseBoardScreen.class::isInstance,
                erased -> text.text(text.settings().voidedStatusMiniMessage(), Map.of(
                        "%charges%", String.valueOf(erased.charges()),
                        "%players%", String.valueOf(preview.players()),
                        "%released%", String.valueOf(erased.released())))));
    }
}
