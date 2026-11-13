package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/player-lookup-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in
 * the file.
 */
@ConfigSerializable
public record PlayerLookupMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("name-input-label") String nameInputLabel,
        @Setting("name-input-max-length") int nameInputMaxLength,
        @Setting("open-label") String openLabel,
        @Setting("blank-status") String blankStatus,
        @Setting("unknown-status") String unknownStatus
) implements ScreenSettings {

    /** The shortest a text box may be: long enough for a full Java name. */
    public static final int MIN_INPUT_MAX_LENGTH = 16;

    public PlayerLookupMenuSettings {
        nameInputMaxLength = Math.max(MIN_INPUT_MAX_LENGTH, nameInputMaxLength);
    }
}
