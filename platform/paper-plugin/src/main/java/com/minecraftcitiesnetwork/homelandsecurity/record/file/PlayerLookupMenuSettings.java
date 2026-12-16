package com.minecraftcitiesnetwork.homelandsecurity.record.file;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/player-lookup-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in
 * the file.
 */
@ConfigSerializable
public record PlayerLookupMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("name-input-label") @Required @NotNull String nameInputLabel,
        @Setting("name-input-max-length") int nameInputMaxLength,
        @Setting("open-label") @Required @NotNull String openLabel,
        @Setting("blank-status") @Required @NotNull String blankStatus,
        @Setting("unknown-status") @Required @NotNull String unknownStatus
) implements ScreenSettings {

    /** The shortest a text box may be: long enough for a full Java name. */
    public static final int MIN_INPUT_MAX_LENGTH = 16;

    public PlayerLookupMenuSettings {
        nameInputMaxLength = Math.max(MIN_INPUT_MAX_LENGTH, nameInputMaxLength);
    }
}
