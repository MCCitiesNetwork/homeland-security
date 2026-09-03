package net.democracycraft.homelandSecurity.internal.data.config.notification;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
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
@Configurable(name = "GeneratedOfficerNotificationConfig")
public class OfficerNotificationConfig {

    @ConfigValue(fieldName = "player-wanted-minimessage", comment = "Broadcast to officers when somebody becomes wanted who was not before. Placeholders: %player%, %wanted_level% and %reason%. Only the step from not-wanted to wanted: a level rising from 2 to 3 says nothing an officer did not already know, and a line per charge filed teaches them to ignore the rest. Leave empty to disable.")
    private final String playerWantedMiniMessage;

    @ConfigValue(fieldName = "wanted-player-joined-minimessage", comment = "Broadcast to officers when an already-wanted player comes online. Placeholders: %player% and %wanted_level%. Leave empty to disable.")
    private final String wantedPlayerJoinedMiniMessage;

    @ConfigValue(fieldName = "player-surrendered-minimessage", comment = "Broadcast to officers when a wanted player turns themselves in at a processing room. Placeholders: %player%, %wanted_level% and %jail%. Worth telling everyone: the arrest they were working on is over, and whoever was hunting can stop. Leave empty to disable.")
    private final String playerSurrenderedMiniMessage;

    public OfficerNotificationConfig(
            @Nullable String playerWantedMiniMessage,
            @Nullable String wantedPlayerJoinedMiniMessage,
            @Nullable String playerSurrenderedMiniMessage
    ) {
        this.playerWantedMiniMessage = playerWantedMiniMessage;
        this.wantedPlayerJoinedMiniMessage = wantedPlayerJoinedMiniMessage;
        this.playerSurrenderedMiniMessage = playerSurrenderedMiniMessage;
    }

    public OfficerNotificationConfig(@NotNull GeneratedOfficerNotificationConfig generated) {
        this(
                generated.getPlayerWantedMiniMessage(),
                generated.getWantedPlayerJoinedMiniMessage(),
                generated.getPlayerSurrenderedMiniMessage()
        );
    }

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
