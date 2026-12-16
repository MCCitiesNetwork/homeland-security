package com.minecraftcitiesnetwork.homelandsecurity.config;

import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A config type that names sounds. The loader checks each one as the file is read, so a value that
 * is not a sound key is reported once and not every time it would play.
 */
public interface SoundSettings {

    /** Each sound the file names, by its key in the file, in file order. */
    @NotNull Map<String, String> soundKeys();

    /** Keys and values, alternately, as a map in the order given, so the warnings come in file order. */
    static @NotNull Map<String, String> ordered(@NotNull String @NotNull ... keysAndValues) {
        Map<String, String> sounds = new LinkedHashMap<>();
        for (int index = 0; index + 1 < keysAndValues.length; index += 2) {
            sounds.put(keysAndValues[index], keysAndValues[index + 1]);
        }
        return sounds;
    }
}
