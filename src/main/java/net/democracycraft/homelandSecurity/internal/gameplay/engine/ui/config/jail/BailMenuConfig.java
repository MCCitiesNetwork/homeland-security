package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Configuration for the bail dialog and every message the bail command can answer with.
 * <p>
 * Placeholders available to all templates:
 * <ul>
 *   <li>{@code %player_name%} - the prisoner the bail is for</li>
 *   <li>{@code %payer_name%} - whoever is paying</li>
 *   <li>{@code %remaining_time%} - sentence still to serve</li>
 *   <li>{@code %amount%} - the price, already rendered with the currency symbol</li>
 *   <li>{@code %symbol%} - the currency symbol on its own</li>
 *   <li>{@code %jail_name%} - the jail region holding the prisoner</li>
 *   <li>{@code %reason%} - the reason recorded when they were jailed</li>
 * </ul>
 * Chat templates left empty are skipped, the same convention the notification configs use.
 */
public class BailMenuConfig implements DialogConfig {

    private static final int DEFAULT_WIDTH = 200;

    private final String menuTitleMiniMessage;

    private final String prisonerLineMiniMessage;

    private final String remainingLineMiniMessage;

    private final String amountLineMiniMessage;

    private final int bodyWidth;

    private final String payButtonMiniMessage;

    private final int payButtonWidth;

    private final String cancelButtonMiniMessage;

    private final int cancelButtonWidth;

    private final String notJailedMiniMessage;

    private final String bailsDisabledMiniMessage;

    private final String paymentSuccessMiniMessage;

    private final String insufficientFundsMiniMessage;

    private final String paymentFailedMiniMessage;

    private final String paymentUnavailableMiniMessage;

    private final @NotNull Map<String, String> placeholders;

    public BailMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String prisonerLineMiniMessage,
            @NotNull String remainingLineMiniMessage,
            @NotNull String amountLineMiniMessage,
            int bodyWidth,
            @NotNull String payButtonMiniMessage,
            int payButtonWidth,
            @NotNull String cancelButtonMiniMessage,
            int cancelButtonWidth,
            @NotNull String notJailedMiniMessage,
            @NotNull String bailsDisabledMiniMessage,
            @NotNull String paymentSuccessMiniMessage,
            @NotNull String insufficientFundsMiniMessage,
            @NotNull String paymentFailedMiniMessage,
            @NotNull String paymentUnavailableMiniMessage,
            @NotNull Map<String, String> placeholders
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.prisonerLineMiniMessage = prisonerLineMiniMessage;
        this.remainingLineMiniMessage = remainingLineMiniMessage;
        this.amountLineMiniMessage = amountLineMiniMessage;
        this.bodyWidth = bodyWidth;
        this.payButtonMiniMessage = payButtonMiniMessage;
        this.payButtonWidth = payButtonWidth;
        this.cancelButtonMiniMessage = cancelButtonMiniMessage;
        this.cancelButtonWidth = cancelButtonWidth;
        this.notJailedMiniMessage = notJailedMiniMessage;
        this.bailsDisabledMiniMessage = bailsDisabledMiniMessage;
        this.paymentSuccessMiniMessage = paymentSuccessMiniMessage;
        this.insufficientFundsMiniMessage = insufficientFundsMiniMessage;
        this.paymentFailedMiniMessage = paymentFailedMiniMessage;
        this.paymentUnavailableMiniMessage = paymentUnavailableMiniMessage;
        this.placeholders = Map.copyOf(placeholders);
    }

    /**
     * Adapter constructor pre-binding the placeholders for one screen.
     */
    public BailMenuConfig(@NotNull BailMenuSettings settings, @NotNull Map<String, String> placeholders) {
        this(
                settings.menuTitleMiniMessage(),
                settings.prisonerLineMiniMessage(),
                settings.remainingLineMiniMessage(),
                settings.amountLineMiniMessage(),
                settings.bodyWidth(),
                settings.payButtonMiniMessage(),
                settings.payButtonWidth(),
                settings.cancelButtonMiniMessage(),
                settings.cancelButtonWidth(),
                settings.notJailedMiniMessage(),
                settings.bailsDisabledMiniMessage(),
                settings.paymentSuccessMiniMessage(),
                settings.insufficientFundsMiniMessage(),
                settings.paymentFailedMiniMessage(),
                settings.paymentUnavailableMiniMessage(),
                placeholders
        );
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @NotNull Component getPrisonerLine() {
        return MiniMessageUtil.parseOrPlain(prisonerLineMiniMessage, placeholders);
    }

    public @NotNull Component getRemainingLine() {
        return MiniMessageUtil.parseOrPlain(remainingLineMiniMessage, placeholders);
    }

    public @NotNull Component getAmountLine() {
        return MiniMessageUtil.parseOrPlain(amountLineMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getBodyWidth() {
        return bodyWidth >= 1 && bodyWidth <= 1024 ? bodyWidth : DEFAULT_WIDTH;
    }

    public @NotNull Component getPayButton() {
        return MiniMessageUtil.parseOrPlain(payButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getPayButtonWidth() {
        return payButtonWidth >= 1 && payButtonWidth <= 1024 ? payButtonWidth : DEFAULT_WIDTH;
    }

    public @NotNull Component getCancelButton() {
        return MiniMessageUtil.parseOrPlain(cancelButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getCancelButtonWidth() {
        return cancelButtonWidth >= 1 && cancelButtonWidth <= 1024 ? cancelButtonWidth : DEFAULT_WIDTH;
    }

    public @Nullable Component getNotJailedMessage() {
        return parseOrNull(notJailedMiniMessage);
    }

    public @Nullable Component getBailsDisabledMessage() {
        return parseOrNull(bailsDisabledMiniMessage);
    }

    public @Nullable Component getPaymentSuccessMessage() {
        return parseOrNull(paymentSuccessMiniMessage);
    }

    public @Nullable Component getInsufficientFundsMessage() {
        return parseOrNull(insufficientFundsMiniMessage);
    }

    public @Nullable Component getPaymentFailedMessage() {
        return parseOrNull(paymentFailedMiniMessage);
    }

    public @Nullable Component getPaymentUnavailableMessage() {
        return parseOrNull(paymentUnavailableMiniMessage);
    }

    /**
     * Parses a chat template, treating a blank one as disabled so callers can fall back to a plain
     * default instead of answering with an empty line.
     */
    private @Nullable Component parseOrNull(@Nullable String template) {
        if (template == null || template.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(template, placeholders);
    }
}
