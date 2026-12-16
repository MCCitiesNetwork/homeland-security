package com.minecraftcitiesnetwork.homelandsecurity.jail.bail;

import com.minecraftcitiesnetwork.homelandsecurity.jail.JailHost;
import io.papermc.paper.dialog.Dialog;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.BailService;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.EconomyService;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen.Outcome;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.permission.SelfOrOther;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Offers to pay the rest of a prisoner's sentence.
 * <p>
 * The amount shown is the amount when the screen was opened. Paying prices the bail again in
 * {@link BailService#payBail}, so nobody is charged a stale price. The result shows at the top of
 * this screen; once the prisoner is no longer jailed the Pay button is gone.
 */
public class BailMenu implements NavigableMenu {

    /**
     * Who may pay a bail, the rule {@code /hs bail} checks: your own with {@code jail.bail.self} or
     * {@code jail.bail}, anybody else's with {@code jail.bail}.
     */
    public static final @NotNull SelfOrOther MAY_PAY = new SelfOrOther(
            List.of(HomelandSecurityPermission.JAIL_BAIL_SELF, HomelandSecurityPermission.JAIL_BAIL),
            HomelandSecurityPermission.JAIL_BAIL);

    private final @NotNull JailHost plugin;
    private final @NotNull BailMenuConfig config;
    private final @NotNull Player viewer;
    private final @NotNull UUID prisonerUniqueIdentifier;

    private BailMenu(
            @NotNull JailHost plugin,
            @NotNull BailMenuConfig config,
            @NotNull Player viewer,
            @NotNull UUID prisonerUniqueIdentifier
    ) {
        this.plugin = plugin;
        this.config = config;
        this.viewer = viewer;
        this.prisonerUniqueIdentifier = prisonerUniqueIdentifier;
    }

    /**
     * Opens the bail screen as the start of a new trail.
     *
     * @param config                   the screen's text, with the prisoner and the price bound
     * @param viewer                   who is paying
     * @param prisonerUniqueIdentifier the prisoner the bail is for
     */
    public static void open(
            @NotNull JailHost plugin,
            @NotNull BailMenuConfig config,
            @NotNull Player viewer,
            @NotNull UUID prisonerUniqueIdentifier
    ) {
        MenuNavigator.openRoot(viewer, new BailMenu(plugin, config, viewer, prisonerUniqueIdentifier));
    }

    @Override
    public @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle current = plugin.dialogStyle();
        BailMenuSettings settings = config.settings();
        boolean paid = nothingToPay();
        MenuButton pay = paid
                ? MenuButton.none()
                : MenuDialogs.button(current, ButtonRole.ACTION, config.text(settings.payButtonLabel()),
                        (player, _) -> pay(player));
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, config.area(), config.title()),
                status,
                List.of(
                        MenuDialogs.text(current, config.text(settings.prisonerLineMiniMessage())),
                        paid ? MenuDialogs.noLine()
                                : MenuDialogs.text(current, config.text(settings.remainingLineMiniMessage())),
                        paid ? MenuDialogs.noLine()
                                : MenuDialogs.text(current, config.text(settings.amountLineMiniMessage()))),
                List.of(),
                List.of(pay),
                MenuDialogs.backExit(current, viewer));
    }

    /** Whether the prisoner is no longer jailed, as when this payer has just bought them out. */
    private boolean nothingToPay() {
        return plugin.findJailingManager().map(manager -> !manager.isJailed(prisonerUniqueIdentifier)).orElse(true);
    }

    /**
     * Pays. A prisoner released or bought out while this sat open is answered by the bail service
     * itself, as {@code NOT_JAILED}, which shows as a red line.
     */
    private void pay(@NotNull Player payer) {
        MenuNavigator.act(plugin, payer, this, () -> plugin.bailService().payBail(payer, prisonerUniqueIdentifier)
                .thenApply(result -> result.status() == BailService.BailResult.Status.SUCCESS
                        ? Outcome.done(StatusLine.ok(resultText(result)))
                        : Outcome.refused(StatusLine.error(resultText(result)))));
    }

    /** What a payment says. */
    private @NotNull Component resultText(@NotNull BailService.BailResult result) {
        return resultText(config, plugin.economyService(), result);
    }

    /**
     * What a payment says. A line that names a price names the one at the click, written by the economy
     * that charged it, not the one the screen opened with: the sentence kept running.
     */
    static @NotNull Component resultText(
            @NotNull BailMenuConfig config,
            @NotNull EconomyService economy,
            @NotNull BailService.BailResult result
    ) {
        BailMenuSettings settings = config.settings();
        return switch (result.status()) {
            case SUCCESS -> priced(config, economy, settings.paidText(), result);
            case INSUFFICIENT_FUNDS -> priced(config, economy, settings.insufficientFundsText(), result);
            case PAYMENT_FAILED -> priced(config, economy, settings.paymentFailedText(), result);
            case NOT_JAILED -> config.text(settings.notJailedText());
            case DISABLED -> config.text(settings.bailsDisabledText());
            case PAYMENT_UNAVAILABLE -> priced(config, economy, settings.paymentUnavailableText(), result);
        };
    }

    private static @NotNull Component priced(
            @NotNull BailMenuConfig config,
            @NotNull EconomyService economy,
            @NotNull String template,
            @NotNull BailService.BailResult result
    ) {
        return config.text(template, Map.of("%amount%", economy.format(result.amount())));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new BailMenu(plugin, config, viewer, prisonerUniqueIdentifier);
    }

    /** {@link #MAY_PAY}. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return MAY_PAY.allows(player, prisonerUniqueIdentifier);
    }

    @Override
    public @NotNull Component subject() {
        return config.title();
    }
}
