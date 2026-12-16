package com.minecraftcitiesnetwork.homelandsecurity.config;

import net.kyori.adventure.key.InvalidKeyException;
import net.kyori.adventure.key.Key;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Reads a sound a config file names. A blank value is off. A value that is not a sound key is
 * refused once, when the file is loaded, with a warning that names the key, the value and the fix,
 * and then reads as off wherever it is played.
 */
public final class SoundKeys {

    private SoundKeys() {
    }

    /** The sound a config value names, or empty when it is blank or not a sound key. */
    public static @NotNull Optional<Key> of(@NotNull String value) {
        String written = value.strip();
        if (written.isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Key.key(written));
        } catch (InvalidKeyException malformed) {
            return Optional.empty();
        }
    }

    /** Refuses each sound that is written and is not a sound key, one line each. */
    public static void refuseInvalid(@NotNull String resourcePath, @NotNull SoundSettings settings, @NotNull Consumer<String> refusal) {
        for (Map.Entry<String, String> sound : settings.soundKeys().entrySet()) {
            String value = sound.getValue();
            if (!value.isBlank() && of(value).isEmpty()) {
                refusal.accept(resourcePath + ": '" + sound.getKey() + "' is '" + value + "', which is not a sound key, so no"
                        + " sound plays. Write a key such as 'minecraft:block.note_block.pling', or leave it blank for none.");
            }
        }
    }
}
