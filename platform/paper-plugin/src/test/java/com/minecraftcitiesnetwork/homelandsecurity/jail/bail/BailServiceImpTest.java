package com.minecraftcitiesnetwork.homelandsecurity.jail.bail;

import java.util.Locale;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.BailService;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.EconomyService;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.economy.UnavailableEconomyServiceImp;
import org.assertj.core.api.Assertions;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class BailServiceImpTest {

    private static final UUID PRISONER = UUID.fromString("0a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c4d");

    private final JailingManager jailing = Mockito.mock(JailingManager.class);
    private final EconomyService economy = Mockito.mock(EconomyService.class);

    private BailServiceImp bail(long remainingMs, double ratePerMinute, double minimum) {
        Mockito.when(jailing.isJailed(PRISONER)).thenReturn(true);
        Mockito.when(jailing.getRemainingSentenceMs(PRISONER)).thenReturn(OptionalLong.of(remainingMs));
        BailConfig config = new BailConfig(true, ratePerMinute, minimum);
        return new BailServiceImp(Mockito.mock(Plugin.class), Loggers.quiet("BailServiceImpTest"), () -> jailing,
                () -> null, () -> economy, () -> config, event -> { });
    }

    @Test
    @DisplayName("the price of bail is an amount an economy can take: two decimal places")
    void thePriceIsWholeCents() {
        // 123,457 ms at 3.33 a minute is 6.8518635. Charged raw, an economy mangles or refuses
        // it, and the price on screen, 6.85, is not what was taken.
        Assertions.assertThat(bail(123_457L, 3.33, 0).calculateBail(PRISONER)).hasValue(6.85);
    }

    @Test
    @DisplayName("a normal price is charged as it is priced, and a refusal carries that price")
    void aNormalPriceIsCharged() {
        Player payer = Mockito.mock(Player.class);
        Mockito.when(economy.charge(payer, 6.85))
                .thenReturn(CompletableFuture.completedFuture(EconomyService.ChargeResult.INSUFFICIENT_FUNDS));

        BailService.BailResult result = bail(123_457L, 3.33, 0).payBail(payer, PRISONER).join();

        Assertions.assertThat(result).isEqualTo(new BailService.BailResult(BailService.BailResult.Status.INSUFFICIENT_FUNDS, 6.85));
        Mockito.verify(economy).charge(payer, 6.85);
    }

    @Test
    @DisplayName("the price is shown through the economy that charges it, or as two plain places with none")
    void shownThroughTheChargingEconomy() {
        Mockito.when(economy.format(Mockito.anyDouble())).thenAnswer(call -> String.format(Locale.ROOT, "$%,.2f", call.<Double>getArgument(0)));
        Assertions.assertThat(economy.format(bail(123_457L, 3.33, 0).calculateBail(PRISONER).orElseThrow())).isEqualTo("$6.85");
        Assertions.assertThat(economy.format(bail(60_000L, 125.0, 0).calculateBail(PRISONER).orElseThrow())).isEqualTo("$125.00");
        Assertions.assertThat(economy.format(bail(60_000L, 1234.5, 0).calculateBail(PRISONER).orElseThrow())).isEqualTo("$1,234.50");

        EconomyService none = new UnavailableEconomyServiceImp();
        Assertions.assertThat(none.format(bail(123_457L, 3.33, 0).calculateBail(PRISONER).orElseThrow())).isEqualTo("6.85");
        Assertions.assertThat(none.format(bail(60_000L, 125.0, 0).calculateBail(PRISONER).orElseThrow())).isEqualTo("125.00");
        Assertions.assertThat(none.format(bail(60_000L, 1234.5, 0).calculateBail(PRISONER).orElseThrow())).isEqualTo("1,234.50");
    }

    @Test
    @DisplayName("a minimum with more than two places is rounded with the rest")
    void theMinimumIsRoundedToo() {
        Assertions.assertThat(bail(1_000L, 3.33, 5.005).calculateBail(PRISONER)).hasValue(5.01);
    }

    private void assertNotOffered(BailServiceImp service) {
        Player payer = Mockito.mock(Player.class);
        Assertions.assertThat(service.calculateBail(PRISONER)).isEmpty();
        Assertions.assertThat(service.payBail(payer, PRISONER).join().status()).isEqualTo(BailService.BailResult.Status.DISABLED);
        Mockito.verify(economy, Mockito.never()).charge(Mockito.any(), Mockito.anyDouble());
        Mockito.verify(jailing, Mockito.never()).releaseSentence(Mockito.any(), Mockito.any(), Mockito.any());
    }

    @Test
    @DisplayName("a rate too large to hold is not offered, and nobody is charged or released")
    void aHugeRateIsNotOffered() {
        assertNotOffered(bail(60_000L, 1e300, 0));
    }

    @Test
    @DisplayName("a minimum too large to hold is not offered, and nobody is charged or released")
    void aHugeMinimumIsNotOffered() {
        assertNotOffered(bail(60_000L, 3.33, 1e300));
    }

    @Test
    @DisplayName("an infinite price is not offered, and nobody is charged or released")
    void anInfinitePriceIsNotOffered() {
        assertNotOffered(bail(60_000L, Double.POSITIVE_INFINITY, 0));
    }

    @Test
    @DisplayName("a price that is positive but rounds to nothing is not offered, and nobody is charged or released")
    void aPriceThatRoundsToNothingIsNotOffered() {
        assertNotOffered(bail(60_000L, 0.001, 0.001));
    }

    @Test
    @DisplayName("a minimum that is not a number is not offered, and nobody is charged or released")
    void aMinimumThatIsNotANumberIsNotOffered() {
        assertNotOffered(bail(60_000L, 3.33, Double.NaN));
    }
}
