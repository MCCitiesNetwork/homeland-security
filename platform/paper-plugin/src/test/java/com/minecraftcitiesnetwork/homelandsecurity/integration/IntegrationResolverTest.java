package com.minecraftcitiesnetwork.homelandsecurity.integration;

import org.assertj.core.api.Assertions;

import java.util.Set;
import com.minecraftcitiesnetwork.homelandsecurity.integration.IntegrationResolver.EconomyBacking;
import com.minecraftcitiesnetwork.homelandsecurity.integration.IntegrationResolver.FirearmBacking;
import com.minecraftcitiesnetwork.homelandsecurity.integration.IntegrationResolver.NameBacking;
import com.minecraftcitiesnetwork.homelandsecurity.integration.IntegrationResolver.OfflineMessageBacking;
import com.minecraftcitiesnetwork.homelandsecurity.integration.IntegrationResolver.PayoutBacking;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Ten optional plugins were a combination nobody could try. This covers the branches that decide
 * whether officers get paid, whether a bail can be charged and whether an offline player is ever
 * told anything - by answering the classpath question rather than installing plugins.
 */
class IntegrationResolverTest {

    private static IntegrationResolver with(String... present) {
        Set<String> available = Set.of(present);
        return new IntegrationResolver(available::contains);
    }

    @Test
    @DisplayName("Treasury is preferred, because only it records why")
    void treasuryWins() {
        Assertions.assertThat(with(IntegrationResolver.TREASURY_API, IntegrationResolver.VAULT_ECONOMY).payoutBacking()).isEqualTo(PayoutBacking.TREASURY);
    }

    @Test
    void vaultPaysWhenTreasuryIsAbsent() {
        Assertions.assertThat(with(IntegrationResolver.VAULT_ECONOMY).payoutBacking()).isEqualTo(PayoutBacking.VAULT);
    }

    @Test
    void withNeitherThePayoutsAreOff() {
        Assertions.assertThat(with().payoutBacking()).isEqualTo(PayoutBacking.NONE);
    }

    @Test
    @DisplayName("Treasury alone still pays")
    void treasuryAloneStillPays() {
        // Treasury does not need Vault, and a server with one and not the other is ordinary.
        Assertions.assertThat(with(IntegrationResolver.TREASURY_API).payoutBacking()).isEqualTo(PayoutBacking.TREASURY);
    }

    @Test
    void bailNeedsVault() {
        Assertions.assertThat(with(IntegrationResolver.VAULT_ECONOMY).economyBacking()).isEqualTo(EconomyBacking.VAULT);
        Assertions.assertThat(with(IntegrationResolver.TREASURY_API).economyBacking())
                .as("Treasury pays officers but does not charge bail; that is Vault's job alone")
                .isEqualTo(EconomyBacking.NONE);
        Assertions.assertThat(with().economyBacking()).isEqualTo(EconomyBacking.NONE);
    }

    @Test
    @DisplayName("the inbox is preferred over Essentials mail")
    void theInboxWins() {
        Assertions.assertThat(with(IntegrationResolver.PLAYER_NOTIFICATIONS, IntegrationResolver.ESSENTIALS_MAIL).preferredOfflineMessageBacking())
                .isEqualTo(OfflineMessageBacking.PLAYER_NOTIFICATIONS);
    }

    @Test
    void essentialsCarriesTheMessageWhenTheInboxIsAbsent() {
        Assertions.assertThat(with(IntegrationResolver.ESSENTIALS_MAIL).preferredOfflineMessageBacking())
                .isEqualTo(OfflineMessageBacking.ESSENTIALS);
    }

    @Test
    void withNeitherOfflineMessagesAreDropped() {
        Assertions.assertThat(with().preferredOfflineMessageBacking()).isEqualTo(OfflineMessageBacking.NONE);
    }

    @Test
    @DisplayName("a failed inbox registration falls through to Essentials")
    void aFailedRegistrationFallsThroughToEssentials() {
        // Registering can fail even with the API present, so the caller asks separately what to use
        // instead. Answering PLAYER_NOTIFICATIONS here would leave it with no usable backing at all.
        IntegrationResolver resolver = with(IntegrationResolver.PLAYER_NOTIFICATIONS, IntegrationResolver.ESSENTIALS_MAIL);

        Assertions.assertThat(resolver.fallbackOfflineMessageBacking()).isEqualTo(OfflineMessageBacking.ESSENTIALS);
    }

    @Test
    void placeholdersNeedPlaceholderApi() {
        Assertions.assertThat(with(IntegrationResolver.PLACEHOLDER_API).shouldRegisterPlaceholders()).isTrue();
        Assertions.assertThat(with().shouldRegisterPlaceholders()).isFalse();
    }

    @Test
    void firearmsNeedWeaponMechanics() {
        Assertions.assertThat(with(IntegrationResolver.WEAPON_MECHANICS_API).firearmBacking()).isEqualTo(FirearmBacking.WEAPON_MECHANICS);
        Assertions.assertThat(with().firearmBacking()).isEqualTo(FirearmBacking.NONE);
    }

    @Test
    void namesPreferNamebookAndFallBackToPaper() {
        Assertions.assertThat(with(IntegrationResolver.NAMEBOOK).preferredNameBacking()).isEqualTo(NameBacking.NAMEBOOK);
        Assertions.assertThat(with().preferredNameBacking()).isEqualTo(NameBacking.PAPER);
    }

    @Test
    @DisplayName("resolving asks only about API classes, never plugin names")
    void resolvingProbesApiClassesOnly() {
        // Probing the API class rather than the plugin name is what lets a fork shipping the same
        // API work. Each constant is a type name, not "Vault" or "Treasury".
        Assertions.assertThat(Set.of(IntegrationResolver.TREASURY_API, IntegrationResolver.VAULT_ECONOMY, IntegrationResolver.PLAYER_NOTIFICATIONS,
                IntegrationResolver.ESSENTIALS_MAIL, IntegrationResolver.PLACEHOLDER_API, IntegrationResolver.WEAPON_MECHANICS_API,
                IntegrationResolver.NAMEBOOK))
                .allSatisfy(name -> Assertions.assertThat(name).contains("."));
    }
}
