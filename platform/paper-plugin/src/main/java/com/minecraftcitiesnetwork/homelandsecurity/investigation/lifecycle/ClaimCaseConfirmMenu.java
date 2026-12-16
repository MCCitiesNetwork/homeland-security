package com.minecraftcitiesnetwork.homelandsecurity.investigation.lifecycle;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationScreens;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Confirms claiming a case.
 * <p>
 * Reached from an unclaimed row on the case board, from {@code /hs investigation}, from sneaking and
 * right-clicking a body whose case nobody has claimed, and from a new-case notification. Claiming
 * puts the case against this detective's workload limit, so they are asked first.
 * <p>
 * The eligibility checks stay with {@link CaseClaim}, which answers again on the click, because the
 * case can be taken by somebody else while this sits on screen. A refusal is a red line on this
 * screen. A claim drops the confirmation and opens the case on top of the screen under it, with a
 * line saying it is now the detective's. A caller that goes somewhere else after a claim gives
 * {@code afterClaim}, which then has the player to itself.
 */
public class ClaimCaseConfirmMenu extends ConfirmScreen {

    /** This feature's view of the plugin, beside the base class's, which keeps only what every confirmation needs. */
    private final @NotNull InvestigationHost investigationHost;

    private final @NotNull ScreenText<ClaimCaseConfirmMenuSettings> text;
    private final @NotNull Map<String, String> placeholders;
    private final @NotNull UUID caseId;
    private final @Nullable Consumer<Player> afterClaim;

    /**
     * A claim that opens the case.
     *
     * @param placeholders the case's placeholders, with {@code %victim_name%}
     */
    public ClaimCaseConfirmMenu(
            @NotNull InvestigationHost plugin,
            @NotNull Map<String, String> placeholders,
            @NotNull UUID caseId
    ) {
        super(plugin);
        this.investigationHost = plugin;
        this.placeholders = Map.copyOf(placeholders);
        this.text = new ScreenText<>(plugin.claimCaseConfirmMenuConfig(), this.placeholders);
        this.caseId = caseId;
        this.afterClaim = null;
    }

    /**
     * @param placeholders the case's placeholders, with {@code %victim_name%}
     * @param afterClaim   what to do for the detective once the case is theirs, in place of opening it
     */
    public ClaimCaseConfirmMenu(
            @NotNull InvestigationHost plugin,
            @NotNull Map<String, String> placeholders,
            @NotNull UUID caseId,
            @NotNull Consumer<Player> afterClaim
    ) {
        super(plugin);
        this.investigationHost = plugin;
        this.placeholders = Map.copyOf(placeholders);
        this.text = new ScreenText<>(plugin.claimCaseConfirmMenuConfig(), this.placeholders);
        this.caseId = caseId;
        this.afterClaim = afterClaim;
    }

    /** The confirmation for one case, naming its victim. A claim opens the case. */
    public static @NotNull ClaimCaseConfirmMenu forCase(
            @NotNull InvestigationHost plugin,
            @NotNull Investigation<?, ?> investigation) {
        return new ClaimCaseConfirmMenu(plugin, placeholdersOf(investigation), investigation.uniqueIdentifier());
    }

    /** The confirmation for one case, naming its victim. A claim runs {@code afterClaim} instead of opening the case. */
    public static @NotNull ClaimCaseConfirmMenu forCase(
            @NotNull InvestigationHost plugin,
            @NotNull Investigation<?, ?> investigation,
            @NotNull Consumer<Player> afterClaim) {
        return new ClaimCaseConfirmMenu(plugin, placeholdersOf(investigation), investigation.uniqueIdentifier(),
                afterClaim);
    }

    private static @NotNull Map<String, String> placeholdersOf(@NotNull Investigation<?, ?> investigation) {
        Map<String, String> placeholders = new HashMap<>(investigation.placeholders());
        if (investigation instanceof MurderInvestigation murder) {
            placeholders.put("%victim_name%", PlainTextComponentSerializer.plainText()
                    .serialize(murder.corpse().keyedDescribable().name()));
        }
        return placeholders;
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return afterClaim == null
                ? new ClaimCaseConfirmMenu(investigationHost, placeholders, caseId)
                : new ClaimCaseConfirmMenu(investigationHost, placeholders, caseId, afterClaim);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull List<? extends DialogBody> details(@NotNull DialogStyle style) {
        return List.of(MenuDialogs.text(style, text.text(text.settings().infoTextMiniMessage())));
    }

    /**
     * No Claim for a click that could only be refused: the case gone from play or claimed by anybody
     * since, a viewer who is not a detective, or one at their case limit - whatever
     * {@link CaseClaim#refusal} answers.
     */
    @Override
    protected boolean canAct(@NotNull Player viewer) {
        return CaseClaim.refusal(viewer, investigationHost::investigationManager, investigationHost::investigationLifecycleConfig, caseId).isEmpty();
    }

    /** The line the refused claim would give, in place of Claim. */
    @Override
    protected @NotNull Optional<Component> whyNot(@NotNull Player viewer) {
        return CaseClaim.refusal(viewer, investigationHost::investigationManager, investigationHost::investigationLifecycleConfig,
                caseId).map(refusal -> Messages.withoutPrefix(refusal));
    }

    @Override
    protected @NotNull ButtonRole role() {
        return ButtonRole.ACTION;
    }

    @Override
    protected @NotNull Component confirmLabel() {
        return text.text(text.settings().confirmLabel());
    }

    @Override
    protected @NotNull CompletableFuture<Outcome> act(
            @NotNull Player player, @NotNull DialogResponseView response) {
        return CaseClaim.attempt(player, investigationHost.plugin(), investigationHost.plugin().getLogger(),
                investigationHost::investigationManager, investigationHost::investigationLifecycleConfig,
                investigationHost::investigationLifecycleService, caseId).thenApplyAsync(result -> switch (result) {
            // No refusal can change by clicking again, so it lands under the confirmation, where the
            // list it was opened from already shows the case where it is now. With nothing under it -
            // a body's claim, or /hs investigation open - the confirmation shows again under the line,
            // without Claim, since canAct asks the same checks.
            case CaseClaim.Result.Refused(String messageKey) ->
                    Outcome.done(StatusLine.error(Messages.withoutPrefix(messageKey)));
            case CaseClaim.Result.Claimed(Investigation<?, ?> claimed) -> claimed(player, claimed);
        }, mainThread(player));
    }

    /**
     * What lands once the case is the detective's: the case on top, or, when the caller gave
     * {@code afterClaim}, nothing: the callback has the player, and the dialog closes.
     */
    private @NotNull Outcome claimed(@NotNull Player player, @NotNull Investigation<?, ?> claimed) {
        if (afterClaim != null) {
            afterClaim.accept(player);
            return Outcome.inWorld();
        }
        ClaimCaseConfirmMenuSettings settings = investigationHost.claimCaseConfirmMenuConfig();
        StatusLine status = StatusLine.ok(
                new ScreenText<>(settings, claimed.placeholders()).text(settings.claimedStatusMiniMessage()));
        return claimed instanceof MurderInvestigation murder
                ? Outcome.next(status, () -> InvestigationScreens.load(player, investigationHost, murder))
                : Outcome.done(status);
    }
}
