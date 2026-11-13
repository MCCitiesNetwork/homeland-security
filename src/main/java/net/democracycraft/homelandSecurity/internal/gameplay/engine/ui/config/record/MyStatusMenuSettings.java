package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/my-status-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in
 * the file.
 */
@ConfigSerializable
public record MyStatusMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("back-subject") String backSubject,
        @Setting("wanted-level-minimessage") String wantedLevelMiniMessage,
        @Setting("outstanding-points-minimessage") String outstandingPointsMiniMessage,
        @Setting("next-sentence-minimessage") String nextSentenceMiniMessage,
        @Setting("jailing-fines-minimessage") String jailingFinesMiniMessage,
        @Setting("unpaid-debt-minimessage") String unpaidDebtMiniMessage,
        @Setting("kills-total-minimessage") String killsTotalMiniMessage,
        @Setting("kills-victim-minimessage") String killsVictimMiniMessage,
        @Setting("none-text") String noneText,
        @Setting("wanted-points-label") String wantedPointsLabel,
        @Setting("my-debts-label") String myDebtsLabel,
        @Setting("duel-label") String duelLabel,
        @Setting("surrender-label") String surrenderLabel,
        @Setting("consent-on-label") String consentOnLabel,
        @Setting("consent-off-label") String consentOffLabel,
        @Setting("consent-on-status") String consentOnStatus,
        @Setting("consent-off-status") String consentOffStatus,
        @Setting("consent-in-combat-status") String consentInCombatStatus,
        @Setting("surrender-unavailable-status") String surrenderUnavailableStatus
) implements ScreenSettings {
}
