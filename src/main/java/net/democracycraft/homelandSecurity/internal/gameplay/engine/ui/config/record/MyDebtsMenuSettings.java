package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/my-debts-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in
 * the file.
 */
@ConfigSerializable
public record MyDebtsMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("owed-minimessage") String owedMiniMessage,
        @Setting("row-minimessage") String rowMiniMessage,
        @Setting("none-minimessage") String noneMiniMessage,
        @Setting("unavailable-minimessage") String unavailableMiniMessage,
        @Setting("pay-all-label") String payAllLabel
) implements ScreenSettings {
}
