package net.democracycraft.homelandSecurity.internal.data.config.notification;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Message templates for what a victim is told about their own case.
 * <p>
 * Separate from the detective templates because the audience is: a detective is told about work,
 * a victim about something that happened to them. A blank template disables that notification, so
 * a server that would rather not name a culprit to the person they killed can turn it off without
 * touching code.
 */
@ConfigSerializable
public record VictimNotificationConfig(
        @Setting("case-solved-minimessage") String caseSolvedMiniMessage,
        @Setting("case-solved-no-perpetrator-minimessage") String caseSolvedNoPerpetratorMiniMessage
) {

    /**
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getCaseSolvedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(caseSolvedMiniMessage, placeholders);
    }

    /**
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getCaseSolvedNoPerpetratorNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(caseSolvedNoPerpetratorMiniMessage, placeholders);
    }

    private static @Nullable Component parseOrNull(@Nullable String template, @NotNull Map<String, String> placeholders) {
        if (template == null || template.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(
                NotificationTemplates.withCaseReference(template, placeholders), placeholders);
    }
}
