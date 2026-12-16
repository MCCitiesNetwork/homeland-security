package com.minecraftcitiesnetwork.homelandsecurity.fine;

import com.minecraftcitiesnetwork.homelandsecurity.api.notification.NotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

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
    public void levied(@NotNull UUID debtor, @NotNull String reason, long fineCents, long takenCents, long owedCents) {
        tell(debtor, readableReason(reason), fineCents, takenCents, owedCents);
    }

    @Override
    public void levied(@NotNull UUID debtor, long fineCents, long takenCents, long owedCents) {
        tell(debtor, noReason(), fineCents, takenCents, owedCents);
    }

    private void tell(@NotNull UUID debtor, @NotNull String readableReason, long fineCents, long takenCents,
            long owedCents) {
        offlineCapable.get().notify(debtor, Messages.of(
                owedCents > 0L ? MessageKeys.DEBT_LEVIED_OWING : MessageKeys.DEBT_LEVIED_PAID,
                Messages.value("fine", money(fineCents)),
                Messages.value("reason", readableReason),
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
     * What a fine was for, as a debtor reads it: its charges' reasons, or a stand-in when it is blank.
     *
     * @param reason the stored reason
     * @return text fit to put in a message
     */
    public static @NotNull String readableReason(@NotNull String reason) {
        return reason.isBlank() ? noReason() : reason;
    }

    /** What a debtor reads for a fine that was given no reason. */
    public static @NotNull String noReason() {
        return Messages.template(MessageKeys.DEBT_NO_REASON);
    }

    private @NotNull String money(long cents) {
        return Cents.format(payouts, cents);
    }
}
