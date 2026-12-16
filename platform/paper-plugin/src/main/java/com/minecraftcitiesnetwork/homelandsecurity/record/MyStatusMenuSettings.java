package com.minecraftcitiesnetwork.homelandsecurity.record;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/my-status-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in
 * the file.
 */
@ConfigSerializable
public record MyStatusMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("back-subject") @Required @NotNull String backSubject,
        @Setting("wanted-level-minimessage") @Required @NotNull String wantedLevelMiniMessage,
        @Setting("outstanding-points-minimessage") @Required @NotNull String outstandingPointsMiniMessage,
        @Setting("next-sentence-minimessage") @Required @NotNull String nextSentenceMiniMessage,
        @Setting("jailing-fines-minimessage") @Required @NotNull String jailingFinesMiniMessage,
        @Setting("unpaid-debt-minimessage") @Required @NotNull String unpaidDebtMiniMessage,
        @Setting("kills-total-minimessage") @Required @NotNull String killsTotalMiniMessage,
        @Setting("kills-victim-minimessage") @Required @NotNull String killsVictimMiniMessage,
        @Setting("none-text") @Required @NotNull String noneText,
        @Setting("wanted-points-label") @Required @NotNull String wantedPointsLabel,
        @Setting("my-debts-label") @Required @NotNull String myDebtsLabel,
        @Setting("duel-label") @Required @NotNull String duelLabel,
        @Setting("surrender-label") @Required @NotNull String surrenderLabel,
        @Setting("consent-on-label") @Required @NotNull String consentOnLabel,
        @Setting("consent-off-label") @Required @NotNull String consentOffLabel,
        @Setting("consent-on-status") @Required @NotNull String consentOnStatus,
        @Setting("consent-off-status") @Required @NotNull String consentOffStatus,
        @Setting("consent-in-combat-status") @Required @NotNull String consentInCombatStatus,
        @Setting("surrender-unavailable-status") @Required @NotNull String surrenderUnavailableStatus
) implements ScreenSettings {
}
