package com.minecraftcitiesnetwork.homelandsecurity.config;

import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What a failed reload tells the person who asked for it, shared by {@code /hs reload} and the
 * Reload button on Admin Tools. A config file that could not be read means nothing was stored, so
 * the answer says the settings in force before still are, and names each file and why. Any other
 * failure came after the configs were stored.
 */
public final class ReloadFailure {

    /** One line of the answer: a message key and the values bound into it. */
    public record Reply(@NotNull String key, @NotNull Map<String, String> values) {
    }

    private ReloadFailure() {
    }

    /** The lines for chat: the general line, then one for each failed file. */
    public static @NotNull List<Reply> replies(@NotNull Throwable throwable) {
        if (!(Failures.unwrap(throwable) instanceof ConfigManager.ConfigLoadException unloadable)) {
            return List.of(new Reply(MessageKeys.RELOAD_FAILED, Map.of()));
        }
        List<Reply> replies = new ArrayList<>();
        replies.add(new Reply(MessageKeys.RELOAD_FAILED_KEPT, Map.of()));
        for (String failure : unloadable.failures()) {
            replies.add(new Reply(MessageKeys.RELOAD_FAILED_FILE, Map.of("error", failure)));
        }
        return replies;
    }

    /**
     * The one line for a screen, when the failure is a config file that could not be read: the first
     * failed file, and how many more the console has. Empty for any other failure.
     */
    public static @NotNull Optional<Reply> statusLine(@NotNull Throwable throwable) {
        if (!(Failures.unwrap(throwable) instanceof ConfigManager.ConfigLoadException unloadable)
                || unloadable.failures().isEmpty()) {
            return Optional.empty();
        }
        List<String> failures = unloadable.failures();
        if (failures.size() == 1) {
            return Optional.of(new Reply(MessageKeys.RELOAD_FAILED_STATUS, Map.of("error", failures.getFirst())));
        }
        return Optional.of(new Reply(MessageKeys.RELOAD_FAILED_STATUS_MORE,
                Map.of("error", failures.getFirst(), "count", String.valueOf(failures.size() - 1))));
    }

    /** Whether the failure is a config file that could not be read, so nothing was stored. */
    public static boolean isConfigFailure(@NotNull Throwable throwable) {
        return Failures.unwrap(throwable) instanceof ConfigManager.ConfigLoadException;
    }
}
