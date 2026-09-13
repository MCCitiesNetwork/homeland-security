package net.democracycraft.homelandSecurity.internal.service.integration.discord;

import org.jetbrains.annotations.NotNull;

import java.net.URI;

/**
 * Where a rendered post goes. {@link HttpWebhookSender} is the one production builds; a test passes
 * a lambda that collects what was sent.
 */
@FunctionalInterface
public interface WebhookSender {

    /**
     * Sends, or queues for sending, one post. Must return at once: it is called on the thread the
     * game event fired on.
     *
     * @param url  the webhook to post to
     * @param body the JSON request body, from {@link WebhookMessage#toJson()}
     */
    void send(@NotNull URI url, @NotNull String body);
}
