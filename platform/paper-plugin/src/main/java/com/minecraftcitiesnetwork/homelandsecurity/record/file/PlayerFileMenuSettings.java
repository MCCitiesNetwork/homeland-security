package com.minecraftcitiesnetwork.homelandsecurity.record.file;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/player-file-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in
 * the file.
 */
@ConfigSerializable
public record PlayerFileMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("wanted-minimessage") @Required @NotNull String wantedMiniMessage,
        @Setting("jail-serving-minimessage") @Required @NotNull String jailServingMiniMessage,
        @Setting("jail-fugitive-minimessage") @Required @NotNull String jailFugitiveMiniMessage,
        @Setting("jail-free-minimessage") @Required @NotNull String jailFreeMiniMessage,
        @Setting("unpaid-debt-minimessage") @Required @NotNull String unpaidDebtMiniMessage,
        @Setting("cases-minimessage") @Required @NotNull String casesMiniMessage,
        @Setting("kills-total-minimessage") @Required @NotNull String killsTotalMiniMessage,
        @Setting("kills-victim-minimessage") @Required @NotNull String killsVictimMiniMessage,
        @Setting("cases-label") @Required @NotNull String casesLabel,
        @Setting("wanted-points-label") @Required @NotNull String wantedPointsLabel,
        @Setting("jail-history-label") @Required @NotNull String jailHistoryLabel,
        @Setting("debts-label") @Required @NotNull String debtsLabel,
        @Setting("file-charges-label") @Required @NotNull String fileChargesLabel,
        @Setting("send-to-jail-label") @Required @NotNull String sendToJailLabel,
        @Setting("track-label") @Required @NotNull String trackLabel,
        @Setting("stop-track-label") @Required @NotNull String stopTrackLabel,
        @Setting("clear-wanted-label") @Required @NotNull String clearWantedLabel,
        @Setting("forgive-label") @Required @NotNull String forgiveLabel,
        @Setting("adjust-sentence-label") @Required @NotNull String adjustSentenceLabel,
        @Setting("release-label") @Required @NotNull String releaseLabel,
        @Setting("no-longer-applies-status") @Required @NotNull String noLongerAppliesStatus,
        @Setting("no-jails-status") @Required @NotNull String noJailsStatus
) implements ScreenSettings {
}
