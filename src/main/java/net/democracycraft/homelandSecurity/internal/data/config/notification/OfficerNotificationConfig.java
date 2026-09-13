package net.democracycraft.homelandSecurity.internal.data.config.notification;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * What every officer on duty is told about who is wanted.
 * <p>
 * Broadcasts, so each line is read by everyone holding the officer permission. That makes them
 * costly in a way a message to one person is not - a line per event, per officer, however many are
 * online - which is why each can be blanked on its own.
 */
@ConfigSerializable
public record OfficerNotificationConfig(
        @Setting("player-wanted-minimessage") String playerWantedMiniMessage,
        @Setting("wanted-player-joined-minimessage") String wantedPlayerJoinedMiniMessage,
        @Setting("player-surrendered-minimessage") String playerSurrenderedMiniMessage
) {

    public @Nullable Component getPlayerWantedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(playerWantedMiniMessage, placeholders);
    }

    public @Nullable Component getWantedPlayerJoinedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(wantedPlayerJoinedMiniMessage, placeholders);
    }

    public @Nullable Component getPlayerSurrenderedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(playerSurrenderedMiniMessage, placeholders);
    }

    private static @Nullable Component parseOrNull(@Nullable String template, @NotNull Map<String, String> placeholders) {
        if (template == null || template.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(template, placeholders);
    }
}
