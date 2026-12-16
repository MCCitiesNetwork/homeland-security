package com.minecraftcitiesnetwork.homelandsecurity.notification.discord;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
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
        @Setting("webhooks") @Required @NotNull Map<String, WebhookSettings> webhooks,
        @Setting("events") @Required @NotNull Map<String, EventSettings> events
) {

    public DiscordWebhookSettings {
        webhooks = ordered(webhooks);
        events = ordered(events);
    }

    private static <V> @NotNull Map<String, V> ordered(@NotNull Map<String, V> map) {
        return Collections.unmodifiableMap(new LinkedHashMap<>(map));
    }

    /**
     * One webhook: where it posts and what it hears about.
     *
     * @param url    the webhook URL from Discord, or blank to switch this webhook off
     * @param events the event names this webhook receives
     */
    @ConfigSerializable
    public record WebhookSettings(
            @Setting("url") @Required @NotNull String url,
            @Setting("events") @Required @NotNull List<String> events
    ) {
        public WebhookSettings {
            // Blank switches the webhook off.
            url = url.strip();
            events = List.copyOf(events);
        }

        /** Whether this webhook is on: a blank url switches it off. */
        public boolean hasUrl() {
            return !url.isEmpty();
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
            @Setting("title") @Required @NotNull String title,
            @Setting("body") @Required @NotNull String body,
            @Setting("color") @Required @NotNull String color
    ) {
        public EventSettings {
            color = color.strip();
        }

        /** Whether the event posts anything: it needs a title or a body. */
        public boolean posts() {
            return !title.isBlank() || !body.isBlank();
        }

        /** Whether the embed has an edge colour; blank means none. */
        public boolean hasColor() {
            return !color.isEmpty();
        }
    }
}
