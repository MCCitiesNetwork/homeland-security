package com.minecraftcitiesnetwork.homelandsecurity.integration;

import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.function.Predicate;

/**
 * Decides which optional plugin backs each service.
 * <p>
 * Only the decision lives here, not the construction: every implementation takes the plugin, so
 * building one still belongs to the plugin. What was untestable was the choosing - two ordered
 * fallback chains, six outcomes, and no way to reach any of them without installing or uninstalling
 * real plugins.
 * <p>
 * Takes a predicate over class names rather than probing itself, so a test answers for any
 * combination of plugins without one being present. Nothing here names an optional type: naming one
 * is enough to make the JVM load it, which is the thing every guard in this area exists to avoid.
 */
public final class IntegrationResolver {

    public static final @NotNull String TREASURY_API = "io.paradaux.treasury.api.TreasuryApi";
    public static final @NotNull String VAULT_ECONOMY = "net.milkbowl.vault.economy.Economy";
    public static final @NotNull String PLAYER_NOTIFICATIONS =
            "io.github.md5sha256.playernotifications.api.NotificationService";
    public static final @NotNull String ESSENTIALS_MAIL = "net.essentialsx.api.v2.services.mail.MailService";
    public static final @NotNull String PLACEHOLDER_API = "me.clip.placeholderapi.expansion.PlaceholderExpansion";
    public static final @NotNull String WEAPON_MECHANICS_API = "me.deecaad.weaponmechanics.WeaponMechanicsAPI";
    public static final @NotNull String NAMEBOOK = "com.minecraftcitiesnetwork.namebook.api.Namebook";

    /** Who pays officers and detectives. */
    public enum PayoutBacking {
        /** Draws on a government account and records why in its ledger. */
        TREASURY,
        /** Moves the money; no record of why. */
        VAULT,
        /** Payouts are off. */
        NONE
    }

    /** Who charges bail. */
    public enum EconomyBacking {
        VAULT,
        /** Bails are refused. */
        NONE
    }

    /** Who reaches a player who is not online. */
    public enum OfflineMessageBacking {
        /** A dismissible inbox, delivered over whichever medium the recipient prefers. */
        PLAYER_NOTIFICATIONS,
        /** Older and lossier - Essentials stores plain strings. */
        ESSENTIALS,
        /** Messages to offline players are dropped. */
        NONE
    }

    private final @NotNull Predicate<String> apiAvailable;

    /**
     * @param apiAvailable answers whether a class is on the classpath. Probing the API class rather
     *                     than a plugin name is deliberate: a fork shipping the same API works.
     */
    public IntegrationResolver(@NotNull Predicate<String> apiAvailable) {
        this.apiAvailable = Objects.requireNonNull(apiAvailable, "apiAvailable");
    }

    /**
     * Treasury, then Vault, then nothing.
     * <p>
     * Treasury is preferred because it is the only one with a government account to draw down and a
     * ledger to write the reason into. Vault still moves the money; what is lost is the record of
     * why, not the payout.
     */
    public @NotNull PayoutBacking payoutBacking() {
        if (apiAvailable.test(TREASURY_API)) {
            return PayoutBacking.TREASURY;
        }
        if (apiAvailable.test(VAULT_ECONOMY)) {
            return PayoutBacking.VAULT;
        }
        return PayoutBacking.NONE;
    }

    /** Who collects fines. */
    public enum FineCollectionBacking {
        /** Takes the money from the player's personal account into the government's. */
        TREASURY,
        /** Fines are recorded as owed and nothing is collected. */
        NONE
    }

    /**
     * Treasury or nothing. A fine is owed to a particular government, and only Treasury has a
     * government account to pay it into.
     */
    public @NotNull FineCollectionBacking fineCollectionBacking() {
        return apiAvailable.test(TREASURY_API) ? FineCollectionBacking.TREASURY : FineCollectionBacking.NONE;
    }

    /** Vault or nothing. Without it a bail cannot be charged and is refused. */
    public @NotNull EconomyBacking economyBacking() {
        return apiAvailable.test(VAULT_ECONOMY) ? EconomyBacking.VAULT : EconomyBacking.NONE;
    }

    /**
     * PlayerNotifications, then EssentialsX, then nothing.
     * <p>
     * The preference only. Registering with PlayerNotifications can still fail at runtime even when
     * its API is present, and the caller falls through to EssentialsX when it does - a fact about a
     * live services manager, which cannot be decided from a classpath.
     */
    public @NotNull OfflineMessageBacking preferredOfflineMessageBacking() {
        if (apiAvailable.test(PLAYER_NOTIFICATIONS)) {
            return OfflineMessageBacking.PLAYER_NOTIFICATIONS;
        }
        return fallbackOfflineMessageBacking();
    }

    /** What to use when PlayerNotifications is absent, or present but would not register. */
    public @NotNull OfflineMessageBacking fallbackOfflineMessageBacking() {
        return apiAvailable.test(ESSENTIALS_MAIL)
                ? OfflineMessageBacking.ESSENTIALS
                : OfflineMessageBacking.NONE;
    }

    /** Whether wanted level can be published as a placeholder. */
    public boolean shouldRegisterPlaceholders() {
        return apiAvailable.test(PLACEHOLDER_API);
    }

    /** Who reports gun shots, hits and misses. */
    public enum FirearmBacking {
        /** WeaponMechanics: every shot, hit and projectile end is an event. */
        WEAPON_MECHANICS,
        /** No firearms plugin. A gun hit records as a melee hit with the item in hand. */
        NONE
    }

    /** WeaponMechanics or nothing. */
    public @NotNull FirearmBacking firearmBacking() {
        return apiAvailable.test(WEAPON_MECHANICS_API) ? FirearmBacking.WEAPON_MECHANICS : FirearmBacking.NONE;
    }

    /** Who names a Java player this server has never seen. */
    public enum NameBacking {
        /** Namebook: its own cache and database, then the server, then the network. */
        NAMEBOOK,
        /** Paper's profile lookup: the server's profile cache, then Mojang. */
        PAPER
    }

    /**
     * Namebook, then Paper. The preference only: Namebook can be present without having registered
     * its service, and the caller falls back to Paper when it has not.
     */
    public @NotNull NameBacking preferredNameBacking() {
        return apiAvailable.test(NAMEBOOK) ? NameBacking.NAMEBOOK : NameBacking.PAPER;
    }
}
