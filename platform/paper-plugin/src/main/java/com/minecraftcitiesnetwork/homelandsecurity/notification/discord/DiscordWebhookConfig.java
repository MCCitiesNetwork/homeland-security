package com.minecraftcitiesnetwork.homelandsecurity.notification.discord;

import com.minecraftcitiesnetwork.homelandsecurity.notification.discord.DiscordWebhookSettings.EventSettings;
import com.minecraftcitiesnetwork.homelandsecurity.notification.discord.DiscordWebhookSettings.WebhookSettings;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.jetbrains.annotations.NotNull;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Which Discord webhooks hear about which events, and how each event reads.
 * <p>
 * Built once per load from {@link DiscordWebhookSettings}, and indexed the way the listener asks:
 * event to webhooks, so an event nobody listens for costs one map lookup and no rendering. A webhook
 * with a bad entry loses that entry and keeps the rest: an unknown event name is skipped and the
 * warning names the valid ones, a URL that is not Discord's is skipped and the warning says where
 * to copy one from. A blank URL, and blank title and body together, are the documented switches
 * and warn about nothing.
 * <p>
 * The URL is checked against Discord's own shape rather than parsed as any URL, because the sender
 * posts whatever it is given: a typo pointing somewhere else would send arrest reports there.
 */
public final class DiscordWebhookConfig {

    private static final @NotNull String LOG_PREFIX = "DiscordWebhooks";

    /** What Discord hands out under Channel Settings > Integrations > Webhooks, on any of its hosts. */
    static final @NotNull Pattern WEBHOOK_URL = Pattern.compile(
            "^https://(?:canary\\.|ptb\\.)?discord(?:app)?\\.com/api/webhooks/\\d+/[A-Za-z0-9_-]+$");

    /**
     * The JVM flag that lets a webhook post to a receiver on this machine's own loopback, which the
     * live-server tests start. Only whoever launches the server can set it; no file can.
     */
    static final @NotNull String ALLOW_LOOPBACK_PROPERTY = "homelandsecurity.webhooks.allowLoopback";

    /** A Discord-shaped path on 127.0.0.1, accepted only under {@link #ALLOW_LOOPBACK_PROPERTY}. */
    private static final @NotNull Pattern LOOPBACK_URL = Pattern.compile(
            "^http://127\\.0\\.0\\.1:\\d{1,5}/api/webhooks/\\d+/[A-Za-z0-9_-]+$");

    private static final @NotNull Pattern HEX_COLOR = Pattern.compile("^#?([0-9a-fA-F]{6})$");

    /** An event's template, colour already parsed. */
    private record Template(@NotNull String title, @NotNull String body, @NotNull OptionalInt color) {
    }

    private final @NotNull Map<WebhookEvent, List<URI>> urlsByEvent = new EnumMap<>(WebhookEvent.class);
    private final @NotNull Map<WebhookEvent, Template> templates = new EnumMap<>(WebhookEvent.class);

    public DiscordWebhookConfig(@NotNull DiscordWebhookSettings settings, @NotNull Logger logger) {
        indexWebhooks(settings.webhooks(), logger);
        readTemplates(settings.events(), logger);
    }

    /** Whether anything is posted for this event: at least one webhook lists it and it has a template. */
    public boolean posts(@NotNull WebhookEvent event) {
        return templates.containsKey(event) && urlsByEvent.containsKey(event);
    }

    /** The webhooks that list this event, in file order, each once. */
    public @NotNull List<URI> webhooksFor(@NotNull WebhookEvent event) {
        return urlsByEvent.getOrDefault(event, List.of());
    }

    /**
     * The event's template with the placeholders bound. A value is escaped as it goes in, so what a
     * player typed is displayed as typed; the template itself may use formatting.
     *
     * @param placeholders keys with their percent signs, {@code "%player_name%"}
     * @return the message, or empty when the event is switched off
     */
    public @NotNull Optional<WebhookMessage> render(@NotNull WebhookEvent event, @NotNull Map<String, String> placeholders) {
        Template template = templates.get(event);
        if (template == null) {
            return Optional.empty();
        }
        String title = bind(template.title(), placeholders);
        String body = bind(template.body(), placeholders);
        OptionalInt color = template.color();
        return Optional.of(color.isEmpty() ? new WebhookMessage(title, body) : new WebhookMessage(title, body, color.getAsInt()));
    }

    private static @NotNull String bind(@NotNull String template, @NotNull Map<String, String> placeholders) {
        String bound = template;
        for (Map.Entry<String, String> placeholder : placeholders.entrySet()) {
            bound = bound.replace(placeholder.getKey(), DiscordMarkdown.escape(Objects.requireNonNullElse(placeholder.getValue(), "")));
        }
        return bound;
    }

    private void indexWebhooks(@NotNull Map<String, WebhookSettings> webhooks, @NotNull Logger logger) {
        Map<WebhookEvent, Set<URI>> collected = new EnumMap<>(WebhookEvent.class);
        // Two names holding one URL are one channel: an event both list posts there twice.
        Map<URI, String> firstNameByUrl = new HashMap<>();
        Map<URI, Set<WebhookEvent>> eventsByUrl = new HashMap<>();

        for (Map.Entry<String, WebhookSettings> entry : webhooks.entrySet()) {
            String name = entry.getKey();
            WebhookSettings webhook = entry.getValue();
            Optional<URI> readable = readUrl(name, webhook, logger);
            if (readable.isEmpty()) {
                continue;
            }
            URI url = readable.orElseThrow();
            Set<WebhookEvent> events = readEvents(name, webhook.events(), logger);

            String earlier = firstNameByUrl.putIfAbsent(url, name);
            Set<WebhookEvent> alreadyThere = eventsByUrl.computeIfAbsent(url, _ -> EnumSet.noneOf(WebhookEvent.class));
            if (earlier != null) {
                Set<WebhookEvent> twice = EnumSet.copyOf(alreadyThere);
                twice.retainAll(events);
                if (!twice.isEmpty()) {
                    warn(logger, "webhooks '" + earlier + "' and '" + name + "' have the same url and both list "
                            + keys(twice) + ", so each of those posts twice to that channel. List an event under one of them.");
                }
            }
            alreadyThere.addAll(events);

            collectUrl(collected, events, url);
        }

        for (Map.Entry<WebhookEvent, Set<URI>> entry : collected.entrySet()) {
            urlsByEvent.put(entry.getKey(), List.copyOf(entry.getValue()));
        }
    }

    private static void collectUrl(@NotNull Map<WebhookEvent, Set<URI>> collected, @NotNull Set<WebhookEvent> events, @NotNull URI url) {
        events.forEach(event -> collected.computeIfAbsent(event, _ -> new LinkedHashSet<>()).add(url));
    }

    private static @NotNull Optional<URI> readUrl(@NotNull String name, @NotNull WebhookSettings webhook, @NotNull Logger logger) {
        if (!webhook.hasUrl()) {
            StyledLog.debug(logger, LOG_PREFIX, "webhook '" + name + "' has no url, so it is off.");
            return Optional.empty();
        }
        String trimmed = webhook.url();
        if (!isAccepted(trimmed, Boolean.getBoolean(ALLOW_LOOPBACK_PROPERTY))) {
            // The value stays out of the log on purpose: a webhook URL is a secret, and console
            // output ends up in support tickets.
            warn(logger, "webhook '" + name + "' has a url that is not a Discord webhook URL, so it is skipped. "
                    + "Copy the URL from Channel Settings > Integrations > Webhooks in Discord; it starts with "
                    + "https://discord.com/api/webhooks/.");
            return Optional.empty();
        }
        return Optional.of(URI.create(trimmed));
    }

    /**
     * Whether a webhook may post to this URL: a Discord webhook, or with {@code allowLoopback} a
     * receiver on 127.0.0.1.
     */
    static boolean isAccepted(@NotNull String url, boolean allowLoopback) {
        return WEBHOOK_URL.matcher(url).matches() || (allowLoopback && LOOPBACK_URL.matcher(url).matches());
    }

    private static @NotNull Set<WebhookEvent> readEvents(@NotNull String name, @NotNull List<String> names, @NotNull Logger logger) {
        Set<WebhookEvent> events = EnumSet.noneOf(WebhookEvent.class);
        for (String eventName : names) {
            Optional<WebhookEvent> found = eventName == null ? Optional.empty() : WebhookEvent.byKey(eventName);
            if (found.isEmpty()) {
                warn(logger, "webhook '" + name + "' lists '" + eventName + "', which is not an event, so that entry is "
                        + "skipped. The events: " + WebhookEvent.allKeys() + ".");
                continue;
            }
            found.ifPresent(events::add);
        }
        if (events.isEmpty()) {
            warn(logger, "webhook '" + name + "' has a url but lists no events, so it posts nothing. List the events "
                    + "it should receive under 'events', for example [player-jailed, case-solved].");
        }
        return events;
    }

    private void readTemplates(@NotNull Map<String, EventSettings> events, @NotNull Logger logger) {
        for (String key : events.keySet()) {
            if (key == null || WebhookEvent.byKey(key).isEmpty()) {
                warn(logger, "'events." + key + "' is not an event, so nothing reads it. The events: "
                        + WebhookEvent.allKeys() + ".");
            }
        }
        for (WebhookEvent event : WebhookEvent.values()) {
            EventSettings settings = events.get(event.key());
            if (settings == null) {
                warn(logger, "'events' has no '" + event.key() + "' section, so that event posts nothing. Copy it from "
                        + "the shipped file.");
                continue;
            }
            if (!settings.posts()) {
                continue;
            }
            templates.put(event, new Template(settings.title(), settings.body(), readColor(event, settings, logger)));
        }
    }

    private static @NotNull OptionalInt readColor(@NotNull WebhookEvent event, @NotNull EventSettings settings, @NotNull Logger logger) {
        if (!settings.hasColor()) {
            return OptionalInt.empty();
        }
        String color = settings.color();
        Matcher matcher = HEX_COLOR.matcher(color);
        if (!matcher.matches()) {
            warn(logger, "'events." + event.key() + ".color' is '" + color + "', which is not a hex colour, so that "
                    + "embed has no colour. Write it as '#RRGGBB', for example '#c0392b'.");
            return OptionalInt.empty();
        }
        return OptionalInt.of(Integer.parseInt(matcher.group(1), 16));
    }

    private static @NotNull String keys(@NotNull Set<WebhookEvent> events) {
        List<String> names = new ArrayList<>(events.size());
        for (WebhookEvent event : events) {
            names.add(event.key());
        }
        return String.join(", ", names);
    }

    private static void warn(@NotNull Logger logger, @NotNull String message) {
        StyledLog.warn(logger, LOG_PREFIX, "discord-webhooks-config.yml: " + message);
    }

    /** Every event at least one webhook listens for, for the admin inspector and tests. */
    public @NotNull Set<WebhookEvent> listenedEvents() {
        return Collections.unmodifiableSet(urlsByEvent.keySet());
    }
}
