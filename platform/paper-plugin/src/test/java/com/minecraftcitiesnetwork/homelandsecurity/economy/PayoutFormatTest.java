package com.minecraftcitiesnetwork.homelandsecurity.economy;

import io.paradaux.treasury.api.TreasuryApi;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import net.milkbowl.vault.economy.Economy;
import org.assertj.core.api.Assertions;
import org.bukkit.Server;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicesManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/** Every payout service writes an amount rounded the way it is charged: 6.8518635 reads as 6.85. */
class PayoutFormatTest {

    private static final double RAW = 6.8518635;

    private final Plugin plugin = Mockito.mock(Plugin.class);
    private final Server server = Mockito.mock(Server.class);
    private final ServicesManager services = Mockito.mock(ServicesManager.class);
    private final PluginManager plugins = Mockito.mock(PluginManager.class);

    PayoutFormatTest() {
        Mockito.when(server.getServicesManager()).thenReturn(services);
        Mockito.when(server.getPluginManager()).thenReturn(plugins);
        Mockito.when(plugin.getServer()).thenReturn(server);
    }

    private <T> void registered(Class<T> type, T provider) {
        @SuppressWarnings("unchecked")
        RegisteredServiceProvider<T> registration = Mockito.mock(RegisteredServiceProvider.class);
        Mockito.when(registration.getProvider()).thenReturn(provider);
        Mockito.when(services.getRegistration(type)).thenReturn(registration);
    }

    @Test
    @DisplayName("Vault's economy is handed the rounded amount")
    void vault() {
        Economy economy = Mockito.mock(Economy.class);
        Mockito.when(economy.isEnabled()).thenReturn(true);
        Mockito.when(economy.format(Mockito.anyDouble())).thenAnswer(call -> "<" + call.getArgument(0) + ">");
        registered(Economy.class, economy);

        Assertions.assertThat(new VaultPayoutServiceImp(plugin, Loggers.quiet("PayoutFormatTest")).format(RAW)).isEqualTo("<6.85>");
    }

    @Test
    @DisplayName("Treasury is handed the rounded amount")
    void treasury() {
        TreasuryApi treasury = Mockito.mock(TreasuryApi.class);
        Mockito.when(treasury.formatAmount(Mockito.any(BigDecimal.class))).thenAnswer(call -> "<" + call.getArgument(0) + ">");
        Mockito.when(plugins.isPluginEnabled("Treasury")).thenReturn(true);
        registered(TreasuryApi.class, treasury);

        Assertions.assertThat(new TreasuryPayoutServiceImp(plugin, Loggers.quiet("PayoutFormatTest"), Runnable::run).format(RAW))
                .isEqualTo("<6.85>");
    }

    @Test
    @DisplayName("with no economy the amount is rounded and written plainly")
    void unavailable() {
        Assertions.assertThat(new UnavailablePayoutServiceImp().format(RAW)).isEqualTo("6.85");
    }

    @Test
    @DisplayName("Vault with no economy registered falls back to the plain form")
    void vaultWithNoEconomy() {
        Assertions.assertThat(new VaultPayoutServiceImp(plugin, Loggers.quiet("PayoutFormatTest")).format(RAW)).isEqualTo("6.85");
    }

    private static Logger countingLogger(List<String> warnings) {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                warnings.add(record.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        return logger;
    }

    @Test
    @DisplayName("a payout too large to hold is refused with one warning, by Vault and by Treasury, and pays nothing")
    void anAbsurdPayoutIsRefused() {
        List<String> warnings = new ArrayList<>();
        Logger logger = countingLogger(warnings);
        UUID recipient = UUID.fromString("0a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c4d");

        Assertions.assertThat(new VaultPayoutServiceImp(plugin, logger).pay("gov", recipient, 1e300, "x").join())
                .isEqualTo(PayoutService.PayoutResult.REFUSED);
        Assertions.assertThat(warnings).hasSize(1);

        Assertions.assertThat(new TreasuryPayoutServiceImp(plugin, logger, Runnable::run).pay("gov", recipient, 1e300, "x").join())
                .isEqualTo(PayoutService.PayoutResult.REFUSED);
        Assertions.assertThat(warnings).hasSize(2);
    }

    @Test
    @DisplayName("an economy writes a price rounded as it is charged, and the plain form is two places")
    void economyServiceFormat() {
        Economy economy = Mockito.mock(Economy.class);
        Mockito.when(economy.isEnabled()).thenReturn(true);
        Mockito.when(economy.format(Mockito.anyDouble())).thenAnswer(call -> "<" + call.getArgument(0) + ">");
        registered(Economy.class, economy);

        Assertions.assertThat(new VaultEconomyServiceImp(plugin, Loggers.quiet("PayoutFormatTest")).format(RAW)).isEqualTo("<6.85>");
        Assertions.assertThat(new UnavailableEconomyServiceImp().format(RAW)).isEqualTo("6.85");
        Assertions.assertThat(new UnavailableEconomyServiceImp().format(1234.5)).isEqualTo("1,234.50");
    }

    @Test
    @DisplayName("a payout that rounds to nothing owes nothing, by Vault and by Treasury, and moves nothing")
    void aPayoutThatRoundsToNothingOwesNothing() {
        TreasuryApi treasury = Mockito.mock(TreasuryApi.class);
        Mockito.when(plugins.isPluginEnabled("Treasury")).thenReturn(true);
        registered(TreasuryApi.class, treasury);
        UUID recipient = UUID.fromString("0a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c4d");

        Assertions.assertThat(new VaultPayoutServiceImp(plugin, Loggers.quiet("PayoutFormatTest")).pay("gov", recipient, 0.001, "x").join())
                .isEqualTo(PayoutService.PayoutResult.NOTHING_OWED);
        Assertions.assertThat(new TreasuryPayoutServiceImp(plugin, Loggers.quiet("PayoutFormatTest"), Runnable::run)
                .pay("gov", recipient, 0.001, "x").join())
                .isEqualTo(PayoutService.PayoutResult.NOTHING_OWED);
        Mockito.verifyNoInteractions(treasury);
    }
}
