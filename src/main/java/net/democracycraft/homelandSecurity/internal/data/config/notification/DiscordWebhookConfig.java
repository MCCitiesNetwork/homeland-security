package net.democracycraft.homelandSecurity.internal.data.config.notification;

import net.democracycraft.homelandSecurity.internal.data.config.notification.DiscordWebhookSettings.EventSettings;
import net.democracycraft.homelandSecurity.internal.data.config.notification.DiscordWebhookSettings.WebhookSettings;
import net.democracycraft.homelandSecurity.internal.service.integration.discord.DiscordMarkdown;
import net.democracycraft.homelandSecurity.internal.service.integration.discord.WebhookEvent;
import net.democracycraft.homelandSecurity.internal.service.integration.discord.WebhookMessage;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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

    private static final String LOG_PREFIX = "DiscordWebhooks";

    /** What Discord hands out under Channel Settings > Integrations > Webhooks, on any of its hosts. */
    static final Pattern WEBHOOK_URL = Pattern.compile(
            "^https://(?:canary\\.|ptb\\.)?discord(?:app)?\\.com/api/webhooks/\\d+/[A-Za-z0-9_-]+$");

    private static final Pattern HEX_COLOR = Pattern.compile("^#?([0-9a-fA-F]{6})$");

    /** An event's template, colour already parsed. */
    private record Template(@NotNull String title, @NotNull String body, @Nullable Integer color) {
    }

    private final Map<WebhookEvent, List<URI>> urlsByEvent = new EnumMap<>(WebhookEvent.class);
    private final Map<WebhookEvent, Template> templates = new EnumMap<>(WebhookEvent.class);

    public DiscordWebhookConfig(@NotNull DiscordWebhookSettings settings, @NotNull ComponentLogger logger) {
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
        return Optional.of(new WebhookMessage(
                bind(template.title(), placeholders), bind(template.body(), placeholders), template.color()));
    }

    private static @NotNull String bind(@NotNull String template, @NotNull Map<String, String> placeholders) {
        String bound = template;
        for (Map.Entry<String, String> placeholder : placeholders.entrySet()) {
            bound = bound.replace(placeholder.getKey(), DiscordMarkdown.escape(placeholder.getValue()));
        }
        return bound;
    }

    private void indexWebhooks(@NotNull Map<String, WebhookSettings> webhooks, @NotNull ComponentLogger logger) {
        Map<WebhookEvent, Set<URI>> collected = new EnumMap<>(WebhookEvent.class);
        // Two names holding one URL are one channel: an event both list posts there twice.
        Map<URI, String> firstNameByUrl = new HashMap<>();
        Map<URI, Set<WebhookEvent>> eventsByUrl = new HashMap<>();

        for (Map.Entry<String, WebhookSettings> entry : webhooks.entrySet()) {
            String name = entry.getKey();
            WebhookSettings webhook = entry.getValue();
            URI url = readUrl(name, webhook, logger);
            if (url == null) {
                continue;
            }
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

            for (WebhookEvent event : events) {
                collected.computeIfAbsent(event, _ -> new LinkedHashSet<>()).add(url);
            }
        }

        for (Map.Entry<WebhookEvent, Set<URI>> entry : collected.entrySet()) {
            urlsByEvent.put(entry.getKey(), List.copyOf(entry.getValue()));
        }
    }

    private static @Nullable URI readUrl(@NotNull String name, @NotNull WebhookSettings webhook, @NotNull ComponentLogger logger) {
        String url = webhook.url();
        if (url == null || url.isBlank()) {
            StyledLog.debug(logger, LOG_PREFIX, "webhook '" + name + "' has no url, so it is off.");
            return null;
        }
        String trimmed = url.trim();
        if (!WEBHOOK_URL.matcher(trimmed).matches()) {
            // The value stays out of the log on purpose: a webhook URL is a secret, and console
            // output ends up in support tickets.
            warn(logger, "webhook '" + name + "' has a url that is not a Discord webhook URL, so it is skipped. "
                    + "Copy the URL from Channel Settings > Integrations > Webhooks in Discord; it starts with "
                    + "https://discord.com/api/webhooks/.");
            return null;
        }
        return URI.create(trimmed);
    }

    private static @NotNull Set<WebhookEvent> readEvents(@NotNull String name, @NotNull List<String> names, @NotNull ComponentLogger logger) {
        Set<WebhookEvent> events = EnumSet.noneOf(WebhookEvent.class);
        for (String eventName : names) {
            WebhookEvent event = WebhookEvent.byKey(eventName);
            if (event == null) {
                warn(logger, "webhook '" + name + "' lists '" + eventName + "', which is not an event, so that entry is "
                        + "skipped. The events: " + WebhookEvent.allKeys() + ".");
                continue;
            }
            events.add(event);
        }
        if (events.isEmpty()) {
            warn(logger, "webhook '" + name + "' has a url but lists no events, so it posts nothing. List the events "
                    + "it should receive under 'events', for example [player-jailed, case-solved].");
        }
        return events;
    }

    private void readTemplates(@NotNull Map<String, EventSettings> events, @NotNull ComponentLogger logger) {
        for (String key : events.keySet()) {
            if (WebhookEvent.byKey(key) == null) {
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
            String title = settings.title() == null ? "" : settings.title();
            String body = settings.body() == null ? "" : settings.body();
            if (title.isBlank() && body.isBlank()) {
                continue;
            }
            templates.put(event, new Template(title, body, readColor(event, settings.color(), logger)));
        }
    }

    private static @Nullable Integer readColor(@NotNull WebhookEvent event, @Nullable String color, @NotNull ComponentLogger logger) {
        if (color == null || color.isBlank()) {
            return null;
        }
        Matcher matcher = HEX_COLOR.matcher(color.trim());
        if (!matcher.matches()) {
            warn(logger, "'events." + event.key() + ".color' is '" + color + "', which is not a hex colour, so that "
                    + "embed has no colour. Write it as '#RRGGBB', for example '#c0392b'.");
            return null;
        }
        return Integer.parseInt(matcher.group(1), 16);
    }

    private static @NotNull String keys(@NotNull Set<WebhookEvent> events) {
        List<String> names = new ArrayList<>(events.size());
        for (WebhookEvent event : events) {
            names.add(event.key());
        }
        return String.join(", ", names);
    }

    private static void warn(@NotNull ComponentLogger logger, @NotNull String message) {
        StyledLog.warn(logger, LOG_PREFIX, "discord-webhooks-config.yml: " + message);
    }

    /** Every event at least one webhook listens for, for the admin inspector and tests. */
    public @NotNull Set<WebhookEvent> listenedEvents() {
        return Collections.unmodifiableSet(urlsByEvent.keySet());
    }
}
