package com.minecraftcitiesnetwork.homelandsecurity.economy;

import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import org.assertj.core.api.Assertions;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Who pays for an arrest, and what happens when nobody is named to. */
class PolicePayoutsTest {

    private static final UUID OFFICER = UUID.fromString("0f3a1c2e-0000-4000-8000-0000000000d1");
    private static final UUID PRISONER = UUID.fromString("0f3a1c2e-0000-4000-8000-0000000000d2");

    private final MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class);

    @BeforeEach
    void prisonerIsOnline() {
        Player prisoner = Mockito.mock(Player.class);
        Mockito.when(prisoner.getName()).thenReturn("Prisoner");
        bukkit.when(() -> Bukkit.getPlayer(PRISONER)).thenReturn(prisoner);
    }

    @AfterEach
    void closeStatics() {
        bukkit.close();
    }

    @Test
    @DisplayName("with no government from the jail, and a blank default, nobody is paid and the no-government outcome is reported")
    void noGovernmentPaysNobodyAndReportsIt() {
        HomelandSecurity plugin = Mockito.mock(HomelandSecurity.class);
        PayoutService payouts = Mockito.mock(PayoutService.class);
        Mockito.when(payouts.format(12.5D)).thenReturn("$12.50");
        PayingGovernment government = Mockito.mock(PayingGovernment.class);
        Region jail = Mockito.mock(Region.class);
        Mockito.when(government.of(jail)).thenReturn(Optional.empty());
        Server server = Mockito.mock(Server.class);
        BukkitScheduler scheduler = Mockito.mock(BukkitScheduler.class);
        Mockito.when(server.getScheduler()).thenReturn(scheduler);
        Mockito.when(plugin.getServer()).thenReturn(server);
        Mockito.when(plugin.payoutService()).thenReturn(payouts);
        Mockito.when(plugin.payingGovernment()).thenReturn(government);
        Mockito.when(plugin.payoutsConfig()).thenReturn(new PayoutsSettings(true, 12.5D, 0.0D, 0.0D, 1.0D, 0.0D, 0.0D, 0.0D, "   ", ""));
        Mockito.when(plugin.payoutNotificationConfig()).thenThrow(new IllegalStateException("not initialized yet"));
        List<Event> published = new ArrayList<>();

        new PolicePayouts(plugin, Loggers.quiet("PolicePayoutsTest"), plugin::payingGovernment, plugin::payoutService, plugin::payoutNotificationService,
                plugin::payoutNotificationConfig, plugin::payoutsConfig, published::add).forArrest(OFFICER, PRISONER, jail, 3);

        Mockito.verify(payouts, Mockito.never()).pay(Mockito.anyString(), Mockito.any(UUID.class), Mockito.anyDouble(), Mockito.anyString());
        ArgumentCaptor<Runnable> announce = ArgumentCaptor.forClass(Runnable.class);
        Mockito.verify(scheduler).runTask(Mockito.eq(plugin), announce.capture());
        announce.getValue().run();
        Assertions.assertThat(published).singleElement().isInstanceOfSatisfying(PayoutEvent.class, event -> {
            Assertions.assertThat(event.result()).isEqualTo(PayoutService.PayoutResult.NO_GOVERNMENT);
            Assertions.assertThat(event.recipientUniqueIdentifier()).isEqualTo(OFFICER);
            Assertions.assertThat(event.amount()).isEqualTo(12.5D);
            Assertions.assertThat(event.isArrest()).isTrue();
            Assertions.assertThat(event.isPaid()).isFalse();
        });
    }
}
