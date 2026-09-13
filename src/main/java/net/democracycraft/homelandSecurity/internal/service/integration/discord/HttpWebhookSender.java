package net.democracycraft.homelandSecurity.internal.service.integration.discord;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Posts to Discord from one worker thread, so nothing about a webhook touches the thread a game
 * event fired on: {@link #send} puts the post on a bounded queue and returns.
 * <p>
 * Discord limits each webhook to a handful of requests every couple of seconds and says so in the
 * response headers. The worker remembers, per URL, the moment the limit lifts and waits for it
 * before the next post there; a {@code 429} that arrives anyway is retried after the
 * {@code retry_after} it carries. A refusal for any other reason is reported with what to do about
 * it, and the post is dropped: the game has moved on, and a queue that blocks on a dead webhook
 * would eventually fill and take every other channel with it.
 */
public final class HttpWebhookSender implements WebhookSender, AutoCloseable {

    private static final String LOG_PREFIX = "DiscordWebhooks";

    /** Posts waiting to go out. A burst larger than this loses its newest, with a warning. */
    static final int QUEUE_CAPACITY = 256;

    private static final Duration HTTP_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration DRAIN_ON_CLOSE = Duration.ofSeconds(3);
    private static final int MAX_ATTEMPTS = 3;
    private static final long POLL_MILLIS = 500;

    private record Post(@NotNull URI url, @NotNull String body) {
    }

    private final ComponentLogger logger;
    private final HttpClient client;
    private final BlockingQueue<Post> queue = new LinkedBlockingQueue<>(QUEUE_CAPACITY);
    private final Thread worker;

    /** When each webhook may next be posted to. Worker-thread state; nothing else reads it. */
    private final Map<URI, Long> notBeforeMillis = new HashMap<>();

    private volatile boolean closed;

    public HttpWebhookSender(@NotNull ComponentLogger logger) {
        this.logger = logger;
        this.client = HttpClient.newBuilder().connectTimeout(HTTP_TIMEOUT).build();
        this.worker = new Thread(this::drain, "HomelandSecurity-discord-webhooks");
        this.worker.setDaemon(true);
        this.worker.start();
    }

    @Override
    public void send(@NotNull URI url, @NotNull String body) {
        if (closed) {
            return;
        }
        if (!queue.offer(new Post(url, body))) {
            StyledLog.warn(logger, LOG_PREFIX, "More than " + QUEUE_CAPACITY + " posts are waiting for Discord, so a post to "
                    + redacted(url) + " was dropped. Discord is slow or the webhook is rate limited; if this keeps "
                    + "happening, give fewer events to that webhook.");
        }
    }

    /**
     * Stops taking posts, gives the worker a few seconds to send what is queued, and then stops it.
     * Called from {@code onDisable}, where a post about the last arrest before a restart is worth
     * a short wait and nothing more.
     */
    @Override
    public void close() {
        closed = true;
        try {
            worker.join(DRAIN_ON_CLOSE.toMillis());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
        worker.interrupt();
    }

    private void drain() {
        while (!closed || !queue.isEmpty()) {
            Post post;
            try {
                post = queue.poll(POLL_MILLIS, TimeUnit.MILLISECONDS);
            } catch (InterruptedException interrupted) {
                return;
            }
            if (post != null) {
                deliver(post);
            }
        }
    }

    private void deliver(@NotNull Post post) {
        HttpRequest request = HttpRequest.newBuilder(post.url())
                .timeout(HTTP_TIMEOUT)
                .header("Content-Type", "application/json")
                .header("User-Agent", "HomelandSecurity (Paper plugin)")
                .POST(HttpRequest.BodyPublishers.ofString(post.body()))
                .build();

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            if (!waitForLimit(post.url())) {
                return;
            }
            HttpResponse<String> response;
            try {
                response = client.send(request, HttpResponse.BodyHandlers.ofString());
            } catch (IOException unreachable) {
                StyledLog.warn(logger, LOG_PREFIX, "Could not reach Discord for " + redacted(post.url()) + ": "
                        + unreachable.getMessage() + ". The post was dropped.");
                return;
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            }

            rememberLimit(post.url(), response);
            int status = response.statusCode();
            if (status == 429) {
                // Discord says how long, in seconds, in the body; the header is a whole-second copy.
                double retryAfterSeconds = retryAfterSeconds(response).orElse(1.0d);
                notBeforeMillis.put(post.url(), System.currentTimeMillis() + (long) Math.ceil(retryAfterSeconds * 1000));
                continue;
            }
            if (status / 100 == 2) {
                return;
            }
            StyledLog.warn(logger, LOG_PREFIX, "Discord refused a post to " + redacted(post.url()) + " with " + status
                    + ". " + hint(status, response.body()) + " The post was dropped.");
            return;
        }
        StyledLog.warn(logger, LOG_PREFIX, redacted(post.url()) + " is still rate limited after " + MAX_ATTEMPTS
                + " attempts, so the post was dropped. Give fewer events to that webhook.");
    }

    /** Sleeps until the webhook's limit lifts. False when interrupted, which means the plugin is disabling. */
    private boolean waitForLimit(@NotNull URI url) {
        long notBefore = notBeforeMillis.getOrDefault(url, 0L);
        long wait = notBefore - System.currentTimeMillis();
        if (wait <= 0) {
            return true;
        }
        try {
            Thread.sleep(wait);
            return true;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** Reads the bucket headers Discord sends with every answer, so the next post waits instead of being refused. */
    private void rememberLimit(@NotNull URI url, @NotNull HttpResponse<String> response) {
        boolean exhausted = response.headers().firstValue("X-RateLimit-Remaining")
                .map(String::trim).filter("0"::equals).isPresent();
        if (!exhausted) {
            return;
        }
        response.headers().firstValue("X-RateLimit-Reset-After").ifPresent(seconds -> {
            try {
                long millis = (long) Math.ceil(Double.parseDouble(seconds.trim()) * 1000);
                notBeforeMillis.put(url, System.currentTimeMillis() + millis);
            } catch (NumberFormatException ignored) {
                // A header this plugin cannot read is a header it cannot honour; the 429 path still works.
            }
        });
    }

    private static @NotNull OptionalDouble retryAfterSeconds(@NotNull HttpResponse<String> response) {
        try {
            JsonElement body = JsonParser.parseString(response.body());
            if (body.isJsonObject() && body.getAsJsonObject().has("retry_after")) {
                return OptionalDouble.of(body.getAsJsonObject().get("retry_after").getAsDouble());
            }
        } catch (JsonSyntaxException | IllegalStateException | NumberFormatException notJson) {
            // fall through to the header
        }
        return response.headers().firstValue("Retry-After").map(value -> {
            try {
                return OptionalDouble.of(Double.parseDouble(value.trim()));
            } catch (NumberFormatException unreadable) {
                return OptionalDouble.empty();
            }
        }).orElse(OptionalDouble.empty());
    }

    private static @NotNull String hint(int status, @NotNull String body) {
        return switch (status) {
            case 401, 403, 404 -> "The webhook was deleted in Discord or its URL changed. Copy the current URL from "
                    + "Channel Settings > Integrations > Webhooks into discord-webhooks-config.yml.";
            case 400 -> "Discord did not accept the message: " + body.strip() + ".";
            default -> status >= 500 ? "Discord is having trouble; nothing to fix here." : "Discord's answer: " + body.strip() + ".";
        };
    }

    /** The URL with its token cut off: enough to tell webhooks apart in the console, not enough to post as one. */
    static @NotNull String redacted(@NotNull URI url) {
        String path = url.getPath() == null ? "" : url.getPath();
        int token = path.lastIndexOf('/');
        String kept = token > 0 ? path.substring(0, token) : path;
        return url.getHost() + kept + "/…";
    }
}
