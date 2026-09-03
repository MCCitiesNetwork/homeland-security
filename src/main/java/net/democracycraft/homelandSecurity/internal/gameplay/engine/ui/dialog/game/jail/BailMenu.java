package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.jail.BailService;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.BailMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Dialog offering to pay the rest of a prisoner's sentence.
 * <p>
 * The amount rendered here is the amount at the moment the dialog was built - dialogs have no
 * in-place refresh, and the sentence keeps running while it is on screen. Paying re-prices the bail
 * in {@link BailService#payBail}, so nobody is charged a stale price.
 */
@Dialog
public class BailMenu extends HomelandSecurityMenu<BailMenuConfig> {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull UUID prisonerUniqueIdentifier;
    private final @NotNull String prisonerName;

    public BailMenu(
            @NotNull BailMenuConfig config,
            @NotNull HomelandSecurity plugin,
            @NotNull UUID prisonerUniqueIdentifier,
            @NotNull String prisonerName
    ) {
        super(config);
        this.plugin = plugin;
        this.prisonerUniqueIdentifier = prisonerUniqueIdentifier;
        this.prisonerName = prisonerName;
    }

    @DialogBody(id = "prisoner_line", order = 1)
    public PlainMessageDialogBody getPrisonerLine() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getPrisonerLine(), config.getBodyWidth());
    }

    @DialogBody(id = "remaining_line", order = 2)
    public PlainMessageDialogBody getRemainingLine() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getRemainingLine(), config.getBodyWidth());
    }

    @DialogBody(id = "amount_line", order = 3)
    public PlainMessageDialogBody getAmountLine() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getAmountLine(), config.getBodyWidth());
    }

    @DialogButton(id = "pay", order = 1)
    public ActionButton.Builder getPayButton() {
        return ActionButton.builder(config.getPayButton())
                .width(config.getPayButtonWidth());
    }

    @DialogButtonHandler(buttonId = "pay")
    public void handlePay(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player payer)) return;

        plugin.getBailService().payBail(payer, prisonerUniqueIdentifier)
                .thenAccept(result -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!payer.isOnline()) {
                        return;
                    }
                    payer.sendMessage(resolveResultMessage(result));
                }))
                .exceptionally(throwable -> {
                    plugin.getServer().getScheduler().runTask(plugin, () -> Messages.send(
                            payer, MessageKeys.BAIL_PAY_FAILED,
                            Messages.value("error", String.valueOf(throwable.getMessage()))));
                    return null;
                });
    }

    @DialogButton(id = "cancel", order = 2)
    public ActionButton.Builder getCancelButton() {
        return ActionButton.builder(config.getCancelButton())
                .width(config.getCancelButtonWidth());
    }

    /**
     * Picks the configured reply for an outcome, falling back to plain text when the template is
     * blank so a payment never answers with silence.
     */
    private @NotNull Component resolveResultMessage(@NotNull BailService.BailResult result) {
        Component configured = switch (result.status()) {
            case SUCCESS -> config.getPaymentSuccessMessage();
            case NOT_JAILED -> config.getNotJailedMessage();
            case DISABLED -> config.getBailsDisabledMessage();
            case INSUFFICIENT_FUNDS -> config.getInsufficientFundsMessage();
            case PAYMENT_FAILED -> config.getPaymentFailedMessage();
            case PAYMENT_UNAVAILABLE -> config.getPaymentUnavailableMessage();
        };

        if (configured != null) {
            return configured;
        }

        return switch (result.status()) {
            case SUCCESS -> Component.text("Bail paid. " + prisonerName + " is free to go.", NamedTextColor.GREEN);
            case NOT_JAILED -> Component.text(prisonerName + " has no sentence to pay off.", NamedTextColor.YELLOW);
            case DISABLED -> Component.text("Bails are not available right now.", NamedTextColor.YELLOW);
            case INSUFFICIENT_FUNDS -> Component.text("You cannot afford this bail.", NamedTextColor.RED);
            case PAYMENT_FAILED -> Component.text("The payment was refused.", NamedTextColor.RED);
            case PAYMENT_UNAVAILABLE -> Component.text("No economy is connected to take the payment.", NamedTextColor.RED);
        };
    }
}
