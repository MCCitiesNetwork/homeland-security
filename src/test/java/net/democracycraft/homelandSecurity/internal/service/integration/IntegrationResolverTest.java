package net.democracycraft.homelandSecurity.internal.service.integration;

import static net.democracycraft.homelandSecurity.internal.service.integration.IntegrationResolver.ESSENTIALS_MAIL;
import static net.democracycraft.homelandSecurity.internal.service.integration.IntegrationResolver.NAMEBOOK;
import static net.democracycraft.homelandSecurity.internal.service.integration.IntegrationResolver.PLACEHOLDER_API;
import static net.democracycraft.homelandSecurity.internal.service.integration.IntegrationResolver.PLAYER_NOTIFICATIONS;
import static net.democracycraft.homelandSecurity.internal.service.integration.IntegrationResolver.TREASURY_API;
import static net.democracycraft.homelandSecurity.internal.service.integration.IntegrationResolver.VAULT_ECONOMY;
import static net.democracycraft.homelandSecurity.internal.service.integration.IntegrationResolver.WEAPON_MECHANICS_API;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import net.democracycraft.homelandSecurity.internal.service.integration.IntegrationResolver.EconomyBacking;
import net.democracycraft.homelandSecurity.internal.service.integration.IntegrationResolver.FirearmBacking;
import net.democracycraft.homelandSecurity.internal.service.integration.IntegrationResolver.NameBacking;
import net.democracycraft.homelandSecurity.internal.service.integration.IntegrationResolver.OfflineMessageBacking;
import net.democracycraft.homelandSecurity.internal.service.integration.IntegrationResolver.PayoutBacking;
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
        assertThat(with(TREASURY_API, VAULT_ECONOMY).payoutBacking()).isEqualTo(PayoutBacking.TREASURY);
    }

    @Test
    void vaultPaysWhenTreasuryIsAbsent() {
        assertThat(with(VAULT_ECONOMY).payoutBacking()).isEqualTo(PayoutBacking.VAULT);
    }

    @Test
    void withNeitherThePayoutsAreOff() {
        assertThat(with().payoutBacking()).isEqualTo(PayoutBacking.NONE);
    }

    @Test
    @DisplayName("Treasury alone still pays")
    void treasuryAloneStillPays() {
        // Treasury does not need Vault, and a server with one and not the other is ordinary.
        assertThat(with(TREASURY_API).payoutBacking()).isEqualTo(PayoutBacking.TREASURY);
    }

    @Test
    void bailNeedsVault() {
        assertThat(with(VAULT_ECONOMY).economyBacking()).isEqualTo(EconomyBacking.VAULT);
        assertThat(with(TREASURY_API).economyBacking())
                .as("Treasury pays officers but does not charge bail; that is Vault's job alone")
                .isEqualTo(EconomyBacking.NONE);
        assertThat(with().economyBacking()).isEqualTo(EconomyBacking.NONE);
    }

    @Test
    @DisplayName("the inbox is preferred over Essentials mail")
    void theInboxWins() {
        assertThat(with(PLAYER_NOTIFICATIONS, ESSENTIALS_MAIL).preferredOfflineMessageBacking())
                .isEqualTo(OfflineMessageBacking.PLAYER_NOTIFICATIONS);
    }

    @Test
    void essentialsCarriesTheMessageWhenTheInboxIsAbsent() {
        assertThat(with(ESSENTIALS_MAIL).preferredOfflineMessageBacking())
                .isEqualTo(OfflineMessageBacking.ESSENTIALS);
    }

    @Test
    void withNeitherOfflineMessagesAreDropped() {
        assertThat(with().preferredOfflineMessageBacking()).isEqualTo(OfflineMessageBacking.NONE);
    }

    @Test
    @DisplayName("a failed inbox registration falls through to Essentials")
    void aFailedRegistrationFallsThroughToEssentials() {
        // Registering can fail even with the API present, so the caller asks separately what to use
        // instead. Answering PLAYER_NOTIFICATIONS here would leave it with no usable backing at all.
        IntegrationResolver resolver = with(PLAYER_NOTIFICATIONS, ESSENTIALS_MAIL);

        assertThat(resolver.fallbackOfflineMessageBacking()).isEqualTo(OfflineMessageBacking.ESSENTIALS);
    }

    @Test
    void placeholdersNeedPlaceholderApi() {
        assertThat(with(PLACEHOLDER_API).shouldRegisterPlaceholders()).isTrue();
        assertThat(with().shouldRegisterPlaceholders()).isFalse();
    }

    @Test
    void firearmsNeedWeaponMechanics() {
        assertThat(with(WEAPON_MECHANICS_API).firearmBacking()).isEqualTo(FirearmBacking.WEAPON_MECHANICS);
        assertThat(with().firearmBacking()).isEqualTo(FirearmBacking.NONE);
    }

    @Test
    void namesPreferNamebookAndFallBackToPaper() {
        assertThat(with(NAMEBOOK).preferredNameBacking()).isEqualTo(NameBacking.NAMEBOOK);
        assertThat(with().preferredNameBacking()).isEqualTo(NameBacking.PAPER);
    }

    @Test
    @DisplayName("resolving asks only about API classes, never plugin names")
    void resolvingProbesApiClassesOnly() {
        // Probing the API class rather than the plugin name is what lets a fork shipping the same
        // API work. Each constant is a type name, not "Vault" or "Treasury".
        assertThat(Set.of(TREASURY_API, VAULT_ECONOMY, PLAYER_NOTIFICATIONS, ESSENTIALS_MAIL, PLACEHOLDER_API, WEAPON_MECHANICS_API, NAMEBOOK))
                .allSatisfy(name -> assertThat(name).contains("."));
    }
}
