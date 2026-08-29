package net.democracycraft.homelandSecurity.internal.data.config.game;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.jetbrains.annotations.NotNull;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Configuration for jail bails: what a prisoner has to pay to buy the rest of their sentence.
 * <p>
 * The price is a fixed rate per minute of sentence still to serve, so it always tracks the current
 * punishment; a sentence with less than a minute left pays the proportional fraction of the rate.
 * Nothing is stored per prisoner: amounts are computed on demand from this config and the live
 * remaining time, so editing the rate and reloading changes every outstanding bail at once.
 */
@Configurable(name = "GeneratedBailConfig")
public class BailConfig {

    /** Bounds for the decimals shown in a price, so a bad value cannot produce absurd formatting. */
    private static final int MINIMUM_DECIMALS = 0;
    private static final int MAXIMUM_DECIMALS = 4;
    private static final int DEFAULT_DECIMALS = 2;

    @ConfigValue(fieldName = "enabled", comment = "Whether prisoners may buy their way out of jail. A missing key reads as false, which disables bails.")
    private final boolean enabled;

    @ConfigValue(fieldName = "rate-per-minute", comment = "Price charged for each minute of sentence still to serve. A sentence under a minute pays the proportional fraction. Zero or less disables bails, since it would release prisoners for free.")
    private final double ratePerMinute;

    @ConfigValue(fieldName = "minimum-bail", comment = "Lowest price a bail may cost, so an almost finished sentence is not bought for pocket change. Zero or less means no minimum.")
    private final double minimumBail;

    @ConfigValue(fieldName = "currency-symbol", comment = "Symbol placed before the amount, e.g. a dollar sign. Leave empty for none.")
    private final String currencySymbol;

    @ConfigValue(fieldName = "amount-decimals", comment = "Decimal places shown in a price (0 to 4).")
    private final int amountDecimals;

    public BailConfig(
            boolean enabled,
            double ratePerMinute,
            double minimumBail,
            @NotNull String currencySymbol,
            int amountDecimals
    ) {
        this.enabled = enabled;
        this.ratePerMinute = ratePerMinute;
        this.minimumBail = minimumBail;
        this.currencySymbol = currencySymbol;
        this.amountDecimals = amountDecimals;
    }

    /**
     * Adapter constructor. Warns when bails are switched on with a rate that would give sentences
     * away, because that combination reads as working while silently releasing for free.
     */
    public BailConfig(@NotNull GeneratedBailConfig generated, @NotNull ComponentLogger logger) {
        this(
                generated.isEnabled(),
                generated.getRatePerMinute(),
                generated.getMinimumBail(),
                generated.getCurrencySymbol() == null ? "" : generated.getCurrencySymbol(),
                generated.getAmountDecimals()
        );

        if (enabled && ratePerMinute <= 0) {
            StyledLog.warn(logger, "Bail",
                    "bail-config.yml has bails enabled with rate-per-minute=" + ratePerMinute
                            + ", which would release prisoners for free. Bails stay disabled until a positive rate is set.");
        }
    }

    /**
     * Whether bails can actually be paid: switched on and priced.
     */
    public boolean isOperational() {
        return enabled && ratePerMinute > 0;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public double getRatePerMinute() {
        return ratePerMinute;
    }

    public double getMinimumBail() {
        return Math.max(0.0, minimumBail);
    }

    public @NotNull String getCurrencySymbol() {
        return currencySymbol == null ? "" : currencySymbol;
    }

    /**
     * Gets the decimals used when rendering a price, clamped so a stray config value cannot break
     * the formatting.
     */
    public int getAmountDecimals() {
        if (amountDecimals < MINIMUM_DECIMALS || amountDecimals > MAXIMUM_DECIMALS) {
            return DEFAULT_DECIMALS;
        }
        return amountDecimals;
    }

    /**
     * Renders a price the way players see it: symbol first, rounded to the configured decimals.
     * Rounds half up so a price is never shown lower than what is charged.
     *
     * @param amount the raw amount
     * @return the formatted price, e.g. {@code $125.00}
     */
    public @NotNull String formatAmount(double amount) {
        BigDecimal rounded = BigDecimal.valueOf(Math.max(0.0, amount))
                .setScale(getAmountDecimals(), RoundingMode.HALF_UP);
        return getCurrencySymbol() + rounded.toPlainString();
    }
}
