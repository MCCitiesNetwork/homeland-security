package com.minecraftcitiesnetwork.homelandsecurity.economy;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import io.paradaux.treasury.api.TreasuryApi;
import io.paradaux.treasury.model.economy.Account;
import org.bukkit.Server;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicesManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;
import com.minecraftcitiesnetwork.homelandsecurity.fine.UnavailableFineCollection;


/**
 * What a government's name lookup answers: a name; null for a government with no name, or with no
 * Treasury to ask; and a failed future, warned about once, when Treasury fails to read it, so an
 * outage is never kept as a nameless government.
 */
class TreasuryFineCollectionTest {

    private static final String GOVERNMENT = "4127";

    private final Loggers.Recorded recorded = Loggers.recording();
    private final Plugin plugin = Mockito.mock(Plugin.class);
    private final PluginManager plugins = Mockito.mock(PluginManager.class);
    private final TreasuryApi treasury = Mockito.mock(TreasuryApi.class);

    TreasuryFineCollectionTest() {
        Server server = Mockito.mock(Server.class);
        ServicesManager services = Mockito.mock(ServicesManager.class);
        @SuppressWarnings("unchecked")
        RegisteredServiceProvider<TreasuryApi> registration = Mockito.mock(RegisteredServiceProvider.class);
        Mockito.when(registration.getProvider()).thenReturn(treasury);
        Mockito.when(services.getRegistration(TreasuryApi.class)).thenReturn(registration);
        Mockito.when(server.getPluginManager()).thenReturn(plugins);
        Mockito.when(server.getServicesManager()).thenReturn(services);
        Mockito.when(plugin.getServer()).thenReturn(server);
        Mockito.when(plugin.getLogger()).thenReturn(recorded.logger());
        Mockito.when(plugins.isPluginEnabled("Treasury")).thenReturn(true);
    }

    private CompletableFuture<Optional<String>> displayName() {
        return new TreasuryFineCollection(plugin, plugin.getLogger(), Runnable::run).displayName(GOVERNMENT);
    }

    @Test
    @DisplayName("a government's account gives its name, trimmed")
    void named() {
        Account account = Mockito.mock(Account.class);
        Mockito.when(account.getDisplayName()).thenReturn("  Republic of Example  ");
        Mockito.when(treasury.getAccountById(4127)).thenReturn(account);

        Assertions.assertThat(displayName()).isCompletedWithValue(Optional.of("Republic of Example"));
    }

    @Test
    @DisplayName("a government with no account, or one with no name, is empty")
    void noName() {
        Assertions.assertThat(displayName()).isCompletedWithValue(Optional.empty());

        Account account = Mockito.mock(Account.class);
        Mockito.when(account.getDisplayName()).thenReturn(" ");
        Mockito.when(treasury.getAccountById(4127)).thenReturn(account);

        Assertions.assertThat(displayName()).isCompletedWithValue(Optional.empty());
    }

    @Test
    @DisplayName("Treasury absent or not registered yet is no name, not an outage")
    void absentIsNoName() {
        Mockito.when(plugins.isPluginEnabled("Treasury")).thenReturn(false);

        Assertions.assertThat(displayName()).isCompletedWithValue(Optional.empty());
    }

    @Test
    @DisplayName("Treasury failing to read the account fails the lookup, and warns once")
    void unreadableFails() {
        Mockito.when(treasury.getAccountById(4127)).thenThrow(new IllegalStateException("database down"));
        TreasuryFineCollection collection = new TreasuryFineCollection(plugin, plugin.getLogger(), Runnable::run);

        Assertions.assertThat(collection.displayName(GOVERNMENT)).isCompletedExceptionally();
        Assertions.assertThat(collection.displayName(GOVERNMENT)).isCompletedExceptionally();

        Assertions.assertThat(recorded.records()).filteredOn(record -> record.getLevel().equals(Level.WARNING))
                .singleElement().satisfies(record -> Assertions.assertThat(record.getThrown()).isNotNull());
    }

    @Test
    @DisplayName("without Treasury installed every lookup is no name")
    void unavailableIsNoName() {
        Assertions.assertThat(new UnavailableFineCollection().displayName(GOVERNMENT)).isCompletedWithValue(Optional.empty());
    }
}
