package com.minecraftcitiesnetwork.homelandsecurity.duel;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/incoming-duel-menu.yml}, as Configurate reads
 * them. {@link IncomingDuelMenuConfig} is the screen's text, read from this; what each setting does is
 * written above it in the file.
 */
@ConfigSerializable
public record IncomingDuelMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("challenged-minimessage") @Required @NotNull String challengedMiniMessage,
        @Setting("info-minimessage") @Required @NotNull String infoMiniMessage,
        @Setting("expiry-minimessage") @Required @NotNull String expiryMiniMessage,
        @Setting("accept-label") @Required @NotNull String acceptLabel,
        @Setting("decline-label") @Required @NotNull String declineLabel,
        @Setting("offline-status") @Required @NotNull String offlineStatus,
        @Setting("no-challenge-status") @Required @NotNull String noChallengeStatus,
        @Setting("already-duelling-status") @Required @NotNull String alreadyDuellingStatus,
        @Setting("in-combat-status") @Required @NotNull String inCombatStatus,
        @Setting("challenger-duelling-status") @Required @NotNull String challengerDuellingStatus,
        @Setting("challenger-in-combat-status") @Required @NotNull String challengerInCombatStatus
) implements ScreenSettings {
}
