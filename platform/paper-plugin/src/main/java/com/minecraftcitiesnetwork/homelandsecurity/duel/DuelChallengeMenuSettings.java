package com.minecraftcitiesnetwork.homelandsecurity.duel;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/duel-challenge-menu.yml}, as Configurate reads
 * them. {@link DuelChallengeMenuConfig} is the screen's text, read from this; what each setting does is
 * written above it in the file.
 */
@ConfigSerializable
public record DuelChallengeMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("info-minimessage") @Required @NotNull String infoMiniMessage,
        @Setting("rule-minimessage") @Required @NotNull String ruleMiniMessage,
        @Setting("current-duel-minimessage") @Required @NotNull String currentDuelMiniMessage,
        @Setting("name-label") @Required @NotNull String nameLabel,
        @Setting("send-label") @Required @NotNull String sendLabel,
        @Setting("sent-status") @Required @NotNull String sentStatus,
        @Setting("missing-name-result") @Required @NotNull String missingNameResult,
        @Setting("offline-result") @Required @NotNull String offlineResult,
        @Setting("self-result") @Required @NotNull String selfResult,
        @Setting("already-duelling-status") @Required @NotNull String alreadyDuellingStatus,
        @Setting("in-combat-status") @Required @NotNull String inCombatStatus,
        @Setting("target-duelling-status") @Required @NotNull String targetDuellingStatus,
        @Setting("target-in-combat-status") @Required @NotNull String targetInCombatStatus
) implements ScreenSettings {
}
