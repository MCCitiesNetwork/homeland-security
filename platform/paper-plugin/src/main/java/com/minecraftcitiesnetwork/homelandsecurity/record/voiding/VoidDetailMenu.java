package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.EntityCorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationScreens;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.fine.Cents;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import com.minecraftcitiesnetwork.homelandsecurity.profile.NameLookups;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.MurderInvestigationPersistenceService;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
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

    private final @NotNull RecordHost plugin;
    private final @NotNull RecordVoider voider;
    private final @NotNull Player viewer;
    private final @NotNull RecordVoid recordVoid;
    private final @NotNull List<VoidedCharge> charges;
    private final @NotNull VoidDetailMenuConfig text;

    private VoidDetailMenu(
            @NotNull RecordHost plugin,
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
        this.text = VoidReview.caseReference(recordVoid)
                .map(caseReference -> new VoidDetailMenuConfig(plugin.voidDetailMenuConfig(), plugin.voidHeadingConfig(),
                        recordVoid.kind(), caseReference))
                .orElseGet(() -> new VoidDetailMenuConfig(plugin.voidDetailMenuConfig(), plugin.voidHeadingConfig(),
                        recordVoid.kind()));
    }

    /**
     * Reads the void's snapshot charges, then opens the screen on top of the list. The read runs on
     * the database's executor; the voider completes it on the main thread.
     */
    static void open(@NotNull RecordHost plugin, @NotNull RecordVoider voider, @NotNull Player viewer,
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
    public @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle current = plugin.dialogStyle();
        boolean gone = voider.find(recordVoid.voidUuid()).isEmpty();
        VoidReviewActions actions = VoidReview.actions(voider, viewer, recordVoid.voidUuid());
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(
                        gone ? MenuDialogs.text(current, text.text(text.settings().goneTextMiniMessage()))
                                : MenuDialogs.noLine(),
                        upheldText(current),
                        body(current)),
                List.of(),
                List.of(
                        openCaseButton(current, actions),
                        markUpheldButton(current, actions),
                        reinstateButton(current, actions),
                        clearRecordsButton(current, actions),
                        deleteButton(current, actions)),
                MenuDialogs.backExit(current, viewer));
    }

    /** Who marked the void upheld and when, or null while it is left to review. */
    private @NotNull DialogBody upheldText(@NotNull DialogStyle style) {
        OptionalLong reviewedAt = recordVoid.reviewedAtEpochMs();
        if (reviewedAt.isEmpty()) {
            return MenuDialogs.noLine();
        }
        String reviewer = recordVoid.reviewedBy().map(id -> PlayerNames.displayName(id)).orElseGet(PlayerNames::unknownName);
        return MenuDialogs.text(style, text.text(text.settings().upheldTextMiniMessage(), Map.of(
                "%reviewed_by%", reviewer,
                "%reviewed_date%", DisplayValues.dateTime(reviewedAt.getAsLong()))));
    }

    private @NotNull DialogBody body(@NotNull DialogStyle style) {
        Map<String, String> facts = new HashMap<>();
        facts.put("%voided_by%", PlayerNames.displayName(recordVoid.voidedBy()));
        facts.put("%date%", DisplayValues.dateTime(recordVoid.voidedAtEpochMs()));
        facts.put("%reason%", recordVoid.reason());
        facts.put("%charges%", String.valueOf(charges.size()));
        facts.put("%jailings%", String.valueOf(recordVoid.jailingsErased()));
        facts.put("%released%", String.valueOf(recordVoid.playersReleased()));
        facts.put("%fines%", Cents.format(plugin.payoutService(), recordVoid.fineCentsCancelled()));

        List<Component> lines = new ArrayList<>();
        for (VoidedCharge charge : charges) {
            lines.add(text.chargeLine(VoidReview.chargeValues(plugin, charge), VoidReview.sentence(charge),
                    charge.reason().orElse("")));
        }
        String players = VoidReview.players(recordVoid.criminals());
        return MenuDialogs.text(style, text.body(facts, players, recordVoid.recordsErased(), lines));
    }

    private @NotNull MenuButton openCaseButton(@NotNull DialogStyle style, @NotNull VoidReviewActions actions) {
        if (!actions.openCase()) {
            return MenuButton.none();
        }
        return MenuDialogs.button(style, ButtonRole.OPEN, text.text(text.settings().openCaseLabel()),
                (reviewer, _) -> openCase(reviewer));
    }

    /**
     * Opens the case the void came from, as DHS saw it, with nothing on it that changes the case.
     * A case void's case is read back on its own and never registered, so nothing in gameplay finds
     * it and it never saves. A charge void's case is still live and opens as it is, unless it has
     * since been voided whole, when it is read back like a case void's.
     */
    private void openCase(@NotNull Player reviewer) {
        if (!acting(reviewer, VoidReviewActions::openCase)) return;
        if (recordVoid.caseId().isEmpty()) return;
        UUID caseId = recordVoid.caseId().orElseThrow();

        // Built before the voider, so it is up whenever this screen is open.
        MurderInvestigationPersistenceService persistence = plugin.murderInvestigationPersistence();
        Optional<MurderInvestigation> live = recordVoid.kind() == VoidKind.CHARGE ? liveCase(caseId) : Optional.empty();
        CompletableFuture<CaseRead> read = live
                .map(found -> victimNames(found.victim().uniqueIdentifier())
                        .thenApply(names -> new CaseRead(live, Optional.empty(), names)))
                .orElseGet(() -> persistence.loadOneDtoAsync(caseId).thenCompose(dto -> dto
                        .flatMap(VoidDetailMenu::victimOf)
                        .map(this::victimNames)
                        .orElseGet(this::victimNames)
                        .thenApply(names -> new CaseRead(Optional.empty(), dto, names))));
        MenuNavigator.show(plugin, reviewer, MenuNavigator.Placement.ON_TOP, read, found -> found.live()
                .or(() -> found.dto().flatMap(persistence::buildUnregistered))
                .map(investigation -> InvestigationScreens.reviewScreen(plugin.investigationHost(), reviewer, investigation, found.names()))
                .orElseGet(() -> Opening.refused(StatusLine.error(VoidReplies.refusalText(VoidRefusal.CASE_ROWS_GONE)))));
    }

    /** What opening the case reads: the live case or the stored one, and its victim's name. */
    private record CaseRead(@NotNull Optional<MurderInvestigation> live, @NotNull Optional<MurderInvestigationDto> dto,
            @NotNull Map<UUID, String> names) {
    }

    private @NotNull CompletableFuture<Map<UUID, String>> victimNames(@NotNull UUID victimId) {
        return NameLookups.players(plugin::homelandDatabase, plugin::profileService, List.of(victimId));
    }

    /** No victim to name. */
    private @NotNull CompletableFuture<Map<UUID, String>> victimNames() {
        return NameLookups.players(plugin::homelandDatabase, plugin::profileService, List.of());
    }

    private static @NotNull Optional<UUID> victimOf(@NotNull MurderInvestigationDto dto) {
        return dto.corpse() instanceof EntityCorpseDto corpse ? Optional.of(corpse.entityUniqueIdentifier()) : Optional.empty();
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
                .flatMap(manager -> manager.getInvestigation(caseId))
                .filter(MurderInvestigation.class::isInstance)
                .map(MurderInvestigation.class::cast);
    }

    /** Shown once the records are cleared, until somebody marks the void upheld. */
    private @NotNull MenuButton markUpheldButton(@NotNull DialogStyle style, @NotNull VoidReviewActions actions) {
        if (!actions.uphold()) {
            return MenuButton.none();
        }
        return MenuDialogs.button(style, ButtonRole.ACTION, text.text(text.settings().markUpheldLabel()),
                (reviewer, _) -> markUpheld(reviewer));
    }

    private void markUpheld(@NotNull Player reviewer) {
        if (!acting(reviewer, VoidReviewActions::uphold, VoidRules.ReviewAction.UPHOLD)) return;

        MenuNavigator.act(plugin, reviewer, this, () -> voider.uphold(reviewer, recordVoid.voidUuid())
                .handle((_, failure) -> failure == null ? upheldOutcome() : upheldFailure(failure)));
    }

    /**
     * What marking the void upheld came to, shown on the Voided list. A refusal the voider gives is
     * expected and answers here; any other failure is rethrown for the engine to log and show.
     */
    private @NotNull ConfirmScreen.Outcome upheldOutcome() {
        return ConfirmScreen.Outcome.ok(text.text(text.settings().upheldStatus()), VoidedListMenu.class);
    }

    private @NotNull ConfirmScreen.Outcome upheldFailure(@NotNull Throwable failure) {
        if (Failures.unwrap(failure) instanceof VoidRefusedException) {
            return ConfirmScreen.Outcome.error(VoidReplies.failureText(failure),
                    VoidedListMenu.class);
        }
        throw new CompletionException(failure);
    }

    private @NotNull MenuButton reinstateButton(@NotNull DialogStyle style, @NotNull VoidReviewActions actions) {
        if (!actions.reinstate()) {
            return MenuButton.none();
        }
        return MenuDialogs.button(style, ButtonRole.ACTION, text.text(text.settings().reinstateLabel()),
                (reviewer, _) -> reinstate(reviewer));
    }

    private void reinstate(@NotNull Player reviewer) {
        if (!acting(reviewer, VoidReviewActions::reinstate, VoidRules.ReviewAction.REINSTATE)) return;
        ReinstateVoidConfirmMenu.open(plugin, voider, reviewer, recordVoid, charges);
    }

    /** Shown only while the records still carry the void's wanted points; it runs the clearing again. */
    private @NotNull MenuButton clearRecordsButton(@NotNull DialogStyle style, @NotNull VoidReviewActions actions) {
        if (!actions.clearRecords()) {
            return MenuButton.none();
        }
        return MenuDialogs.button(style, ButtonRole.ACTION, text.text(text.settings().clearRecordsLabel()),
                (reviewer, _) -> clearRecords(reviewer));
    }

    private void clearRecords(@NotNull Player reviewer) {
        if (!acting(reviewer, VoidReviewActions::clearRecords, VoidRules.ReviewAction.CLEAR_RECORDS)) return;

        // What clearing the records came to is shown at the top of this screen.
        MenuNavigator.act(plugin, reviewer, this, () -> VoidOutcomes.of(voider.clearRecords(recordVoid.voidUuid()),
                VoidDetailMenu.class::isInstance,
                cleared -> text.text(text.settings().recordsTakenOffResult(), Map.of(
                        "%charges%", String.valueOf(cleared.charges()),
                        "%released%", String.valueOf(cleared.released())))));
    }

    /** For case voids only, and only with admin tools: the review node alone reinstates but never purges. */
    private @NotNull MenuButton deleteButton(@NotNull DialogStyle style, @NotNull VoidReviewActions actions) {
        if (!actions.delete()) {
            return MenuButton.none();
        }
        return MenuDialogs.button(style, ButtonRole.IRREVERSIBLE, text.text(text.settings().deleteLabel()),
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
     * @param action the voider's action the click asks for
     */
    private boolean acting(@NotNull Player reviewer, @NotNull Predicate<VoidReviewActions> allowed,
            @NotNull VoidRules.ReviewAction action) {
        if (allowed.test(VoidReview.actions(voider, reviewer, recordVoid.voidUuid()))) {
            return true;
        }
        // No refusal to show means a node this one button needs was lost: close, as the gate does.
        if (!VoidReview.reportStale(voider, reviewer, recordVoid.voidUuid(), action)) {
            reviewer.closeDialog();
        }
        return false;
    }

    /** {@link #acting(Player, Predicate, VoidRules.ReviewAction)} for opening the case, which needs only the void to exist. */
    private boolean acting(@NotNull Player reviewer, @NotNull Predicate<VoidReviewActions> allowed) {
        if (allowed.test(VoidReview.actions(voider, reviewer, recordVoid.voidUuid()))) {
            return true;
        }
        if (!VoidReview.reportStale(voider, reviewer, recordVoid.voidUuid())) {
            reviewer.closeDialog();
        }
        return false;
    }
}
