package com.minecraftcitiesnetwork.homelandsecurity.config;

import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Reads a particle a config file names, the way {@link SoundKeys} reads a sound. A blank value is
 * off. A value that is not a particle is refused once, when the file is loaded, and then draws nothing.
 */
public final class ParticleNames {

    /** A config type that names particles, each by its key in the file. */
    public interface Settings {

        @NotNull Map<String, String> particleNames();
    }

    private ParticleNames() {
    }

    /** The particle a config value names, or empty when it is blank or not a particle. */
    public static @NotNull Optional<Particle> of(@NotNull String value) {
        String written = value.strip();
        if (written.isEmpty()) {
            return Optional.empty();
        }
        NamespacedKey key;
        try {
            key = NamespacedKey.fromString(written.toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException malformed) {
            return Optional.empty();
        }
        if (key == null) {
            return Optional.empty();
        }
        NamespacedKey named = key;
        return Arrays.stream(Particle.values()).filter(particle -> particle.getKey().equals(named)).findFirst();
    }

    /** Refuses each particle that is written and is not one, one line each. */
    public static void refuseInvalid(@NotNull String resourcePath, @NotNull Settings settings, @NotNull Consumer<String> refusal) {
        for (Map.Entry<String, String> particle : settings.particleNames().entrySet()) {
            String value = particle.getValue();
            if (!value.isBlank() && of(value).isEmpty()) {
                refusal.accept(resourcePath + ": '" + particle.getKey() + "' is '" + value + "', which is not a particle, so"
                        + " nothing is drawn. Write a particle such as 'minecraft:crit', or leave it blank for none.");
            }
        }
    }
}
