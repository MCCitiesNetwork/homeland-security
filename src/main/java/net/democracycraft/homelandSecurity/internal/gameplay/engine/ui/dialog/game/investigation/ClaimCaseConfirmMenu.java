package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.ClaimCaseConfirmMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CaseClaim;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

    private final @NotNull ScreenText<ClaimCaseConfirmMenuSettings> text;
    private final @NotNull Map<String, String> placeholders;
    private final @NotNull UUID caseId;
    private final @Nullable Consumer<Player> afterClaim;

    /**
     * @param placeholders the case's placeholders, with {@code %victim_name%}
     * @param afterClaim   what to do for the detective once the case is theirs, or {@code null} to
     *                     open the case
     */
    public ClaimCaseConfirmMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Map<String, String> placeholders,
            @NotNull UUID caseId,
            @Nullable Consumer<Player> afterClaim
    ) {
        super(plugin);
        this.placeholders = Map.copyOf(placeholders);
        this.text = new ScreenText<>(plugin.getClaimCaseConfirmMenuConfig(), this.placeholders);
        this.caseId = caseId;
        this.afterClaim = afterClaim;
    }

    /** The confirmation for one case, naming its victim. A claim opens the case. */
    public static @NotNull ClaimCaseConfirmMenu forCase(
            @NotNull HomelandSecurity plugin,
            @NotNull Investigation<?, ?> investigation) {
        return forCase(plugin, investigation, null);
    }

    /** The confirmation for one case, naming its victim. A claim runs {@code afterClaim} instead of opening the case. */
    public static @NotNull ClaimCaseConfirmMenu forCase(
            @NotNull HomelandSecurity plugin,
            @NotNull Investigation<?, ?> investigation,
            @Nullable Consumer<Player> afterClaim) {
        Map<String, String> placeholders = new HashMap<>(investigation.getPlaceholders());
        if (investigation instanceof MurderInvestigation murder) {
            placeholders.put("%victim_name%", PlainTextComponentSerializer.plainText()
                    .serialize(murder.getCorpse().getKeyedDescribable().getName()));
        }
        return new ClaimCaseConfirmMenu(plugin, placeholders, investigation.getUniqueIdentifier(), afterClaim);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new ClaimCaseConfirmMenu(plugin, placeholders, caseId, afterClaim);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style) {
        return List.of(MenuDialogs.text(style, text.text(text.settings().infoTextMiniMessage())));
    }

    /**
     * No Claim for a click that could only be refused: the case gone from play or claimed by anybody
     * since, a viewer who is not a detective, or one at their case limit - whatever
     * {@link CaseClaim#refusal} answers.
     */
    @Override
    protected boolean canAct(@NotNull Player viewer) {
        return CaseClaim.refusal(viewer, plugin, caseId).isEmpty();
    }

    /** The line the refused claim would give, in place of Claim. */
    @Override
    protected @Nullable Component whyNot(@NotNull Player viewer) {
        return CaseClaim.refusal(viewer, plugin, caseId).map(refusal -> Messages.withoutPrefix(refusal)).orElse(null);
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
    protected @NotNull CompletableFuture<@Nullable Outcome> act(
            @NotNull Player player, @NotNull DialogResponseView response) {
        return CaseClaim.attempt(player, plugin, caseId).thenApplyAsync(result -> switch (result) {
            // No refusal can change by clicking again, so it lands under the confirmation, where the
            // list it was opened from already shows the case where it is now. With nothing under it -
            // a body's claim, or /hs investigation open - the confirmation shows again under the line,
            // without Claim, since canAct asks the same checks.
            case CaseClaim.Result.Refused(String messageKey) ->
                    Outcome.done(StatusLine.error(Messages.withoutPrefix(messageKey)));
            case CaseClaim.Result.Claimed(Investigation<?, ?> claimed) -> claimed(player, claimed);
        }, mainThread(player));
    }

    /** What lands once the case is the detective's: the case on top, or whatever the caller asked for. */
    private @Nullable Outcome claimed(@NotNull Player player, @NotNull Investigation<?, ?> claimed) {
        if (afterClaim != null) {
            afterClaim.accept(player);
            return null;
        }
        ClaimCaseConfirmMenuSettings settings = plugin.getClaimCaseConfirmMenuConfig();
        StatusLine status = StatusLine.ok(
                new ScreenText<>(settings, claimed.getPlaceholders()).text(settings.claimedStatusMiniMessage()));
        return claimed instanceof MurderInvestigation murder
                ? Outcome.next(status, () -> InvestigationScreens.load(player, plugin, murder))
                : Outcome.done(status);
    }
}
