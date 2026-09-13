package net.democracycraft.homelandSecurity.internal.data.config.notification;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The settings in {@code game-config/notification-config/discord-webhooks-config.yml}, as
 * Configurate reads them. {@link DiscordWebhookConfig} is built from this and is what the plugin
 * uses; what each setting does is written above it in the file.
 *
 * @param webhooks the webhooks by the name the operator gave each one, in file order
 * @param events   how each event reads, by event name
 */
@ConfigSerializable
public record DiscordWebhookSettings(
        @Setting("webhooks") Map<String, WebhookSettings> webhooks,
        @Setting("events") Map<String, EventSettings> events
) {

    public DiscordWebhookSettings {
        webhooks = ordered(webhooks);
        events = ordered(events);
    }

    private static <V> Map<String, V> ordered(@Nullable Map<String, V> map) {
        return map == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(map));
    }

    /**
     * One webhook: where it posts and what it hears about.
     *
     * @param url    the webhook URL from Discord, or blank to switch this webhook off
     * @param events the event names this webhook receives
     */
    @ConfigSerializable
    public record WebhookSettings(
            @Setting("url") @Nullable String url,
            @Setting("events") List<String> events
    ) {
        public WebhookSettings {
            events = events == null ? List.of() : List.copyOf(events);
        }
    }

    /**
     * How one event reads, whichever webhooks it goes to.
     *
     * @param title the embed title, or blank for none
     * @param body  the embed body, or blank for none
     * @param color the embed's edge colour as a hex colour, or blank for none
     */
    @ConfigSerializable
    public record EventSettings(
            @Setting("title") @Nullable String title,
            @Setting("body") @Nullable String body,
            @Setting("color") @Nullable String color
    ) {
    }
}
