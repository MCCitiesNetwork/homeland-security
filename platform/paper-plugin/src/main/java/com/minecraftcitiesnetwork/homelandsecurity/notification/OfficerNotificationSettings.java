package com.minecraftcitiesnetwork.homelandsecurity.notification;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;

/**
 * What every officer on duty is told about who is wanted.
 * <p>
 * Broadcasts, so each line is read by everyone holding the officer permission. That makes them
 * costly in a way a message to one person is not - a line per event, per officer, however many are
 * online - which is why each can be blanked on its own.
 */
@ConfigSerializable
public record OfficerNotificationSettings(
        @Setting("player-wanted-minimessage") @Required @NotNull String playerWantedMiniMessage,
        @Setting("wanted-player-joined-minimessage") @Required @NotNull String wantedPlayerJoinedMiniMessage,
        @Setting("player-surrendered-minimessage") @Required @NotNull String playerSurrenderedMiniMessage
) {

    public @NotNull Optional<Component> getPlayerWantedNotification(@NotNull Map<String, String> placeholders) {
        return parse(playerWantedMiniMessage, placeholders);
    }

    public @NotNull Optional<Component> getWantedPlayerJoinedNotification(@NotNull Map<String, String> placeholders) {
        return parse(wantedPlayerJoinedMiniMessage, placeholders);
    }

    public @NotNull Optional<Component> getPlayerSurrenderedNotification(@NotNull Map<String, String> placeholders) {
        return parse(playerSurrenderedMiniMessage, placeholders);
    }

    private static @NotNull Optional<Component> parse(@NotNull String template, @NotNull Map<String, String> placeholders) {
        if (template.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(MiniMessageUtil.parseOrPlain(template, placeholders));
    }
}
