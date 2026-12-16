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
 * Message templates for what a victim is told about their own case.
 * <p>
 * Separate from the detective templates because the audience is: a detective is told about work,
 * a victim about something that happened to them. A blank template disables that notification, so
 * a server that would rather not name a culprit to the person they killed can turn it off without
 * touching code.
 */
@ConfigSerializable
public record VictimNotificationSettings(
        @Setting("case-solved-minimessage") @Required @NotNull String caseSolvedMiniMessage,
        @Setting("case-solved-no-perpetrator-minimessage") @Required @NotNull String caseSolvedNoPerpetratorMiniMessage
) {

    /**
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getCaseSolvedNotification(@NotNull Map<String, String> placeholders) {
        return parse(caseSolvedMiniMessage, placeholders);
    }

    /**
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getCaseSolvedNoPerpetratorNotification(@NotNull Map<String, String> placeholders) {
        return parse(caseSolvedNoPerpetratorMiniMessage, placeholders);
    }

    private static @NotNull Optional<Component> parse(@NotNull String template, @NotNull Map<String, String> placeholders) {
        if (template.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(MiniMessageUtil.parseOrPlain(
                NotificationTemplates.withCaseReference(template, placeholders), placeholders));
    }
}
