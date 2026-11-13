package net.democracycraft.homelandSecurity.internal.service;

import io.paradaux.treasury.api.TreasuryApi;
import io.paradaux.treasury.model.economy.Account;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.bukkit.Server;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicesManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * What a government's name lookup answers: a name; null for a government with no name, or with no
 * Treasury to ask; and a failed future, warned about once, when Treasury fails to read it, so an
 * outage is never kept as a nameless government.
 */
class TreasuryFineCollectionTest {

    private static final String GOVERNMENT = "4127";

    private final Plugin plugin = mock(Plugin.class);
    private final PluginManager plugins = mock(PluginManager.class);
    private final TreasuryApi treasury = mock(TreasuryApi.class);

    TreasuryFineCollectionTest() {
        Server server = mock(Server.class);
        ServicesManager services = mock(ServicesManager.class);
        @SuppressWarnings("unchecked")
        RegisteredServiceProvider<TreasuryApi> registration = mock(RegisteredServiceProvider.class);
        when(registration.getProvider()).thenReturn(treasury);
        when(services.getRegistration(TreasuryApi.class)).thenReturn(registration);
        when(server.getPluginManager()).thenReturn(plugins);
        when(server.getServicesManager()).thenReturn(services);
        when(plugin.getServer()).thenReturn(server);
        when(plugin.getComponentLogger()).thenReturn(mock(ComponentLogger.class));
        when(plugins.isPluginEnabled("Treasury")).thenReturn(true);
    }

    private CompletableFuture<String> displayName() {
        return new TreasuryFineCollection(plugin, Runnable::run).displayName(GOVERNMENT);
    }

    @Test
    @DisplayName("a government's account gives its name, trimmed")
    void named() {
        Account account = mock(Account.class);
        when(account.getDisplayName()).thenReturn("  Republic of Example  ");
        when(treasury.getAccountById(4127)).thenReturn(account);

        assertThat(displayName()).isCompletedWithValue("Republic of Example");
    }

    @Test
    @DisplayName("a government with no account, or one with no name, is null")
    void noName() {
        assertThat(displayName()).isCompletedWithValue(null);

        Account account = mock(Account.class);
        when(account.getDisplayName()).thenReturn(" ");
        when(treasury.getAccountById(4127)).thenReturn(account);

        assertThat(displayName()).isCompletedWithValue(null);
    }

    @Test
    @DisplayName("Treasury absent or not registered yet is no name, not an outage")
    void absentIsNoName() {
        when(plugins.isPluginEnabled("Treasury")).thenReturn(false);

        assertThat(displayName()).isCompletedWithValue(null);
    }

    @Test
    @DisplayName("Treasury failing to read the account fails the lookup, and warns once")
    void unreadableFails() {
        when(treasury.getAccountById(4127)).thenThrow(new IllegalStateException("database down"));
        TreasuryFineCollection collection = new TreasuryFineCollection(plugin, Runnable::run);

        assertThat(collection.displayName(GOVERNMENT)).isCompletedExceptionally();
        assertThat(collection.displayName(GOVERNMENT)).isCompletedExceptionally();

        verify(plugin.getComponentLogger(), times(1)).warn(any(Component.class));
    }

    @Test
    @DisplayName("without Treasury installed every lookup is no name")
    void unavailableIsNoName() {
        assertThat(new UnavailableFineCollection().displayName(GOVERNMENT)).isCompletedWithValue(null);
    }
}
