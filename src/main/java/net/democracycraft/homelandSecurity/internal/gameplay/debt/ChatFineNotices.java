package net.democracycraft.homelandSecurity.internal.gameplay.debt;

import net.democracycraft.homelandSecurity.api.service.NotificationService;
import net.democracycraft.homelandSecurity.api.service.PayoutService;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Tells debtors about their fines in chat, through {@code messages.yml}.
 * <p>
 * A levy goes through the notification service, which reaches an offline player by mail: they were
 * jailed in their absence and would otherwise find their balance lower with no word why. The rest is
 * said only to somebody online.
 */
public final class ChatFineNotices implements FineNotices {

    private final @NotNull Server server;
    private final @NotNull Supplier<NotificationService> offlineCapable;
    private final @NotNull PayoutService payouts;

    public ChatFineNotices(
            @NotNull Server server,
            @NotNull Supplier<NotificationService> offlineCapable,
            @NotNull PayoutService payouts
    ) {
        this.server = Objects.requireNonNull(server, "server");
        this.offlineCapable = Objects.requireNonNull(offlineCapable, "offlineCapable");
        this.payouts = Objects.requireNonNull(payouts, "payouts");
    }

    @Override
    public void levied(@NotNull UUID debtor, @Nullable String reason, long fineCents, long takenCents, long owedCents) {
        offlineCapable.get().notify(debtor, Messages.of(
                owedCents > 0L ? MessageKeys.DEBT_LEVIED_OWING : MessageKeys.DEBT_LEVIED_PAID,
                Messages.value("fine", money(fineCents)),
                Messages.value("reason", readableReason(reason)),
                Messages.value("taken", money(takenCents)),
                Messages.value("owed", money(owedCents))));
    }

    @Override
    public void collected(@NotNull UUID debtor, long takenCents, long owedCents) {
        Player player = server.getPlayer(debtor);
        if (player == null) {
            return;
        }
        Messages.send(player,
                owedCents > 0L ? MessageKeys.DEBT_COLLECTED : MessageKeys.DEBT_COLLECTED_CLEARED,
                Messages.value("taken", money(takenCents)),
                Messages.value("owed", money(owedCents)));
    }

    @Override
    public void refunded(@NotNull UUID debtor, long refundCents) {
        offlineCapable.get().notify(debtor, Messages.of(MessageKeys.DEBT_REFUNDED,
                Messages.value("amount", money(refundCents))));
    }

    /**
     * What a fine was for, as a debtor reads it: the jailing's reason, or a stand-in when it had none.
     *
     * @param reason the stored reason, or null
     * @return text fit to put in a message
     */
    public static @NotNull String readableReason(@Nullable String reason) {
        return reason == null || reason.isBlank() ? Messages.template(MessageKeys.DEBT_NO_REASON) : reason;
    }

    private @NotNull String money(long cents) {
        return Cents.format(payouts, cents);
    }
}
