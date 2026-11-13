package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.jail.BailService;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.BailMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.BailMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen.Outcome;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.util.permission.SelfOrOther;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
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
    public static final SelfOrOther MAY_PAY = new SelfOrOther(
            List.of(HomelandSecurityPermission.JAIL_BAIL_SELF, HomelandSecurityPermission.JAIL_BAIL),
            HomelandSecurityPermission.JAIL_BAIL);

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull BailMenuConfig config;
    private final @NotNull Player viewer;
    private final @NotNull UUID prisonerUniqueIdentifier;

    private BailMenu(
            @NotNull HomelandSecurity plugin,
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
            @NotNull HomelandSecurity plugin,
            @NotNull BailMenuConfig config,
            @NotNull Player viewer,
            @NotNull UUID prisonerUniqueIdentifier
    ) {
        MenuNavigator.openRoot(viewer, new BailMenu(plugin, config, viewer, prisonerUniqueIdentifier));
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle current = plugin.getDialogStyle();
        BailMenuSettings settings = config.settings();
        boolean paid = nothingToPay();
        MenuButton pay = paid
                ? null
                : MenuDialogs.button(current, ButtonRole.ACTION, config.text(settings.payButtonLabel()), null,
                        (player, _) -> pay(player));
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, config.area(), config.title()),
                status,
                Arrays.asList(
                        MenuDialogs.text(current, config.text(settings.prisonerLineMiniMessage())),
                        paid ? null : MenuDialogs.text(current, config.text(settings.remainingLineMiniMessage())),
                        paid ? null : MenuDialogs.text(current, config.text(settings.amountLineMiniMessage()))),
                List.of(),
                Arrays.asList(pay),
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
        MenuNavigator.act(plugin, payer, this, () -> plugin.getBailService().payBail(payer, prisonerUniqueIdentifier)
                .thenApply(result -> result.status() == BailService.BailResult.Status.SUCCESS
                        ? Outcome.done(StatusLine.ok(resultText(result)))
                        : Outcome.refused(StatusLine.error(resultText(result)))));
    }

    /** What a payment says. */
    private @NotNull Component resultText(@NotNull BailService.BailResult result) {
        BailMenuSettings settings = config.settings();
        return config.text(switch (result.status()) {
            case SUCCESS -> settings.paidText();
            case NOT_JAILED -> settings.notJailedText();
            case DISABLED -> settings.bailsDisabledText();
            case INSUFFICIENT_FUNDS -> settings.insufficientFundsText();
            case PAYMENT_FAILED -> settings.paymentFailedText();
            case PAYMENT_UNAVAILABLE -> settings.paymentUnavailableText();
        });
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
