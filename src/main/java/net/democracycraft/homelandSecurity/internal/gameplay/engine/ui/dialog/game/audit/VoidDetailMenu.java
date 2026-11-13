package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.audit;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.EntityCorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit.VoidDetailMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.InvestigationScreens;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.RecordVoid;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.RecordVoider;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidKind;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidRefusedException;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidRefusal;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidReplies;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidReviewActions;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidRules;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidedCharge;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.democracycraft.homelandSecurity.internal.util.Failures;
import net.democracycraft.homelandSecurity.internal.util.NameLookups;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationPersistenceService;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Predicate;

/**
 * The review screen for one void: what was voided, by whom and why, and every wanted entry it took
 * off, read from the void's snapshot.
 * <p>
 * Its buttons come from {@link VoidReviewActions}: Open Case, Mark Upheld, Reinstate or Clear
 * Records, and Delete for an admin. Back to the list is in the exit slot. Each one the viewer may not use now is left
 * out, and each handler asks again, because two reviewers can act on one void and this screen can
 * sit open meanwhile. A stale click, and anything an action comes to, is said at the top of this
 * screen, in the shared lines of {@link VoidReplies} for a refusal or a failure.
 */
public class VoidDetailMenu implements NavigableMenu {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull RecordVoider voider;
    private final @NotNull Player viewer;
    private final @NotNull RecordVoid recordVoid;
    private final @NotNull List<VoidedCharge> charges;
    private final @NotNull VoidDetailMenuConfig text;

    private VoidDetailMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull RecordVoider voider,
            @NotNull Player viewer,
            @NotNull RecordVoid recordVoid,
            @NotNull List<VoidedCharge> charges
    ) {
        this.plugin = plugin;
        this.voider = voider;
        this.viewer = viewer;
        this.recordVoid = recordVoid;
        this.charges = charges;
        this.text = new VoidDetailMenuConfig(plugin.getVoidDetailMenuConfig(), plugin.getVoidHeadingConfig(), recordVoid.kind(),
                VoidReview.caseReference(recordVoid));
    }

    /**
     * Reads the void's snapshot charges, then opens the screen on top of the list. The read runs on
     * the database's executor; the voider completes it on the main thread.
     */
    static void open(@NotNull HomelandSecurity plugin, @NotNull RecordVoider voider, @NotNull Player viewer,
            @NotNull RecordVoid recordVoid) {
        MenuNavigator.show(plugin, viewer, MenuNavigator.Placement.ON_TOP, voider.charges(recordVoid.voidUuid()),
                charges -> Opening.screen(new VoidDetailMenu(plugin, voider, viewer, recordVoid, List.copyOf(charges))));
    }

    /**
     * Rebuilds from the void as it stands now; the snapshot charges never change, so they are kept.
     * A void that is gone keeps the facts it had, and the screen says it is gone.
     */
    @Override
    public @NotNull NavigableMenu reopen() {
        RecordVoid now = voider.find(recordVoid.voidUuid()).orElse(recordVoid);
        return new VoidDetailMenu(plugin, voider, viewer, now, charges);
    }

    /** The review node can be taken away while this sat on screen. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return VoidedListMenu.PERMISSION.has(player);
    }

    @Override
    public @NotNull Component subject() {
        return text.title();
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle current = plugin.getDialogStyle();
        boolean gone = voider.find(recordVoid.voidUuid()).isEmpty();
        VoidReviewActions actions = VoidReview.actions(voider, viewer, recordVoid.voidUuid());
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                Arrays.asList(
                        gone ? MenuDialogs.text(current, text.text(text.settings().goneTextMiniMessage())) : null,
                        upheldText(current),
                        body(current)),
                List.of(),
                Arrays.asList(
                        openCaseButton(current, actions),
                        markUpheldButton(current, actions),
                        reinstateButton(current, actions),
                        clearRecordsButton(current, actions),
                        deleteButton(current, actions)),
                MenuDialogs.backExit(current, viewer));
    }

    /** Who marked the void upheld and when, or null while it is left to review. */
    private @Nullable DialogBody upheldText(@NotNull DialogStyle style) {
        Long reviewedAt = recordVoid.reviewedAtEpochMs();
        if (reviewedAt == null) {
            return null;
        }
        return MenuDialogs.text(style, text.text(text.settings().upheldTextMiniMessage(), Map.of(
                "%reviewed_by%", PlayerNames.displayName(recordVoid.reviewedBy()),
                "%reviewed_date%", DisplayValues.dateTime(reviewedAt))));
    }

    private @Nullable DialogBody body(@NotNull DialogStyle style) {
        Map<String, String> facts = new HashMap<>();
        facts.put("%voided_by%", PlayerNames.displayName(recordVoid.voidedBy()));
        facts.put("%date%", DisplayValues.dateTime(recordVoid.voidedAtEpochMs()));
        facts.put("%reason%", recordVoid.reason());
        facts.put("%charges%", String.valueOf(charges.size()));
        facts.put("%jailings%", String.valueOf(recordVoid.jailingsErased()));
        facts.put("%released%", String.valueOf(recordVoid.playersReleased()));
        facts.put("%fines%", Cents.format(plugin.getPayoutService(), recordVoid.fineCentsCancelled()));

        Component lines = null;
        for (VoidedCharge charge : charges) {
            Component line = text.chargeLine(VoidReview.chargeValues(plugin, charge), VoidReview.sentence(charge),
                    charge.reason());
            lines = lines == null ? line : lines.append(line);
        }
        String players = VoidReview.players(recordVoid.criminals());
        return MenuDialogs.text(style, text.body(facts, players, recordVoid.recordsErased(), lines));
    }

    private @Nullable MenuButton openCaseButton(@NotNull DialogStyle style, @NotNull VoidReviewActions actions) {
        if (!actions.openCase()) {
            return null;
        }
        return MenuDialogs.button(style, ButtonRole.OPEN, text.text(text.settings().openCaseLabel()), null,
                (reviewer, _) -> openCase(reviewer));
    }

    /**
     * Opens the case the void came from, as DHS saw it, with nothing on it that changes the case.
     * A case void's case is read back on its own and never registered, so nothing in gameplay finds
     * it and it never saves. A charge void's case is still live and opens as it is, unless it has
     * since been voided whole, when it is read back like a case void's.
     */
    private void openCase(@NotNull Player reviewer) {
        if (!acting(reviewer, VoidReviewActions::openCase, null)) return;
        UUID caseId = recordVoid.caseId();
        if (caseId == null) return;

        // Built before the voider, so it is up whenever this screen is open.
        MurderInvestigationPersistenceService persistence = plugin.getMurderInvestigationPersistence();
        MurderInvestigation live = recordVoid.kind() == VoidKind.CHARGE ? liveCase(caseId).orElse(null) : null;
        CompletableFuture<CaseRead> read = live != null
                ? victimNames(live.getVictim().getUniqueIdentifier())
                        .thenApply(names -> new CaseRead(live, Optional.empty(), names))
                : persistence.loadOneDtoAsync(caseId).thenCompose(dto -> victimNames(dto.map(VoidDetailMenu::victimOf)
                        .orElse(null)).thenApply(names -> new CaseRead(null, dto, names)));
        MenuNavigator.show(plugin, reviewer, MenuNavigator.Placement.ON_TOP, read, found -> {
            MurderInvestigation investigation = found.live() != null
                    ? found.live() : found.dto().flatMap(persistence::buildUnregistered).orElse(null);
            return investigation == null
                    ? Opening.refused(StatusLine.error(VoidReplies.refusalText(VoidRefusal.CASE_ROWS_GONE)))
                    : InvestigationScreens.reviewScreen(plugin, reviewer, investigation, found.names());
        });
    }

    /** What opening the case reads: the live case or the stored one, and its victim's name. */
    private record CaseRead(@Nullable MurderInvestigation live, @NotNull Optional<MurderInvestigationDto> dto,
            @NotNull Map<UUID, String> names) {
    }

    private @NotNull CompletableFuture<Map<UUID, String>> victimNames(@Nullable UUID victimId) {
        return NameLookups.players(plugin, victimId == null ? List.of() : List.of(victimId));
    }

    private static @Nullable UUID victimOf(@NotNull MurderInvestigationDto dto) {
        return dto.corpse() instanceof EntityCorpseDto corpse ? corpse.getEntityUniqueIdentifier() : null;
    }

    /**
     * The live case, when the manager still holds it and it was not voided whole since. The manager
     * is built before the voider, so it is up whenever this screen is open.
     */
    private @NotNull Optional<MurderInvestigation> liveCase(@NotNull UUID caseId) {
        if (voider.isCaseVoided(caseId)) {
            return Optional.empty();
        }
        return plugin.findInvestigationManager()
                .map(manager -> manager.getInvestigation(caseId))
                .filter(MurderInvestigation.class::isInstance)
                .map(MurderInvestigation.class::cast);
    }

    /** Shown once the records are cleared, until somebody marks the void upheld. */
    private @Nullable MenuButton markUpheldButton(@NotNull DialogStyle style, @NotNull VoidReviewActions actions) {
        if (!actions.uphold()) {
            return null;
        }
        return MenuDialogs.button(style, ButtonRole.ACTION, text.text(text.settings().markUpheldLabel()), null,
                (reviewer, _) -> markUpheld(reviewer));
    }

    private void markUpheld(@NotNull Player reviewer) {
        if (!acting(reviewer, VoidReviewActions::uphold, VoidRules.ReviewAction.UPHOLD)) return;

        MenuNavigator.act(plugin, reviewer, this, () -> voider.uphold(reviewer, recordVoid.voidUuid())
                .handle((_, failure) -> upheldOutcome(failure)));
    }

    /**
     * What marking the void upheld came to, shown on the Voided list. A refusal the voider gives is
     * expected and answers here; any other failure is rethrown for the engine to log and show.
     */
    private @NotNull ConfirmScreen.Outcome upheldOutcome(@Nullable Throwable failure) {
        if (failure == null) {
            return ConfirmScreen.Outcome.ok(text.text(text.settings().upheldStatus()),
                    VoidedListMenu.class);
        }
        if (Failures.unwrap(failure) instanceof VoidRefusedException) {
            return ConfirmScreen.Outcome.error(VoidReplies.failureText(failure),
                    VoidedListMenu.class);
        }
        throw new CompletionException(failure);
    }

    private @Nullable MenuButton reinstateButton(@NotNull DialogStyle style, @NotNull VoidReviewActions actions) {
        if (!actions.reinstate()) {
            return null;
        }
        return MenuDialogs.button(style, ButtonRole.ACTION, text.text(text.settings().reinstateLabel()), null,
                (reviewer, _) -> reinstate(reviewer));
    }

    private void reinstate(@NotNull Player reviewer) {
        if (!acting(reviewer, VoidReviewActions::reinstate, VoidRules.ReviewAction.REINSTATE)) return;
        ReinstateVoidConfirmMenu.open(plugin, voider, reviewer, recordVoid, charges);
    }

    /** Shown only while the records still carry the void's wanted points; it runs the clearing again. */
    private @Nullable MenuButton clearRecordsButton(@NotNull DialogStyle style, @NotNull VoidReviewActions actions) {
        if (!actions.clearRecords()) {
            return null;
        }
        return MenuDialogs.button(style, ButtonRole.ACTION, text.text(text.settings().clearRecordsLabel()), null,
                (reviewer, _) -> clearRecords(reviewer));
    }

    private void clearRecords(@NotNull Player reviewer) {
        if (!acting(reviewer, VoidReviewActions::clearRecords, VoidRules.ReviewAction.CLEAR_RECORDS)) return;

        MenuNavigator.act(plugin, reviewer, this, () -> voider.clearRecords(recordVoid.voidUuid())
                .handle((result, failure) -> clearOutcome(result, failure)));
    }

    /** What clearing the records came to, shown at the top of this screen. */
    private @NotNull ConfirmScreen.Outcome clearOutcome(@Nullable RecordVoider.Result result,
            @Nullable Throwable failure) {
        return VoidOutcomes.of(result, failure, VoidDetailMenu.class::isInstance,
                cleared -> text.text(text.settings().recordsClearedStatus(), Map.of(
                        "%charges%", String.valueOf(cleared.charges()),
                        "%released%", String.valueOf(cleared.released()))));
    }

    /** For case voids only, and only with admin tools: the review node alone reinstates but never purges. */
    private @Nullable MenuButton deleteButton(@NotNull DialogStyle style, @NotNull VoidReviewActions actions) {
        if (!actions.delete()) {
            return null;
        }
        return MenuDialogs.button(style, ButtonRole.IRREVERSIBLE, text.text(text.settings().deleteLabel()), null,
                (reviewer, _) -> delete(reviewer));
    }

    private void delete(@NotNull Player reviewer) {
        if (!acting(reviewer, VoidReviewActions::delete, VoidRules.ReviewAction.DELETE_CASE)) return;
        DeleteVoidedCaseConfirmMenu.open(plugin, voider, reviewer, recordVoid, charges.size());
    }

    /**
     * Whether the clicking player may still do this to the void now. Otherwise the screen says why -
     * see {@link VoidReview#reportStale}.
     *
     * @param action the voider's action the click asks for, or null for opening the case
     */
    private boolean acting(@NotNull Player reviewer, @NotNull Predicate<VoidReviewActions> allowed,
            @Nullable VoidRules.ReviewAction action) {
        if (allowed.test(VoidReview.actions(voider, reviewer, recordVoid.voidUuid()))) {
            return true;
        }
        // No refusal to show means a node this one button needs was lost: close, as the gate does.
        if (!VoidReview.reportStale(voider, reviewer, recordVoid.voidUuid(), action)) {
            reviewer.closeDialog();
        }
        return false;
    }
}
