package com.minecraftcitiesnetwork.homelandsecurity.fine;

import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import org.assertj.core.api.Assertions;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;


class DebtPlaceholdersTest {

    @Test
    @DisplayName("a debt gives what is left, the fine, what was paid and when it was levied")
    void aDebtGivesItsMoneyAndDate() {
        PayoutService payouts = Mockito.mock(PayoutService.class);
        Mockito.when(payouts.format(ArgumentMatchers.anyDouble())).thenAnswer(call -> "$" + call.<Double>getArgument(0));
        FineDebt debt = new FineDebt(UUID.fromString("00000000-0000-0000-0000-0000000000d1"),
                UUID.fromString("00000000-0000-0000-0000-0000000000a1"), "city", Optional.empty(),
                Optional.of("Murder"), 80_000L, 10_000L, 5_000L, 1_700_000_000_000L, OptionalLong.empty(), 1, OptionalLong.empty());

        Assertions.assertThat(DebtPlaceholders.of(debt, payouts)).containsOnly(
                Map.entry("%left%", "$700.0"),
                Map.entry("%fine%", "$800.0"),
                Map.entry("%paid%", "$100.0"),
                Map.entry("%date%", DisplayValues.dateTime(1_700_000_000_000L)));
    }
}
