package com.minecraftcitiesnetwork.homelandsecurity.notification.discord;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.jetbrains.annotations.NotNull;

import java.util.OptionalInt;

/**
 * One post, rendered and ready to send: an embed with a title, a body and an edge colour.
 * <p>
 * The same body goes to every webhook that takes the event, so the message is rendered once and the
 * JSON built once. {@code allowed_mentions} is always empty: a jail reason containing
 * {@code @everyone} is displayed as typed and pings nobody.
 *
 * @param title the embed title, or empty for none
 * @param body  the embed description, or empty for none
 * @param color the edge colour as {@code 0xRRGGBB}, or empty for none
 */
public record WebhookMessage(@NotNull String title, @NotNull String body, @NotNull OptionalInt color) {

    /** Discord's own limits; a longer field is refused with a 400 and the post is lost. */
    static final int TITLE_LIMIT = 256;
    static final int BODY_LIMIT = 4096;

    private static final @NotNull String CUT = "…";

    public WebhookMessage {
        title = title == null ? "" : title;
        body = body == null ? "" : body;
    }

    /** A post with an edge colour, as {@code 0xRRGGBB}. */
    public WebhookMessage(@NotNull String title, @NotNull String body, int color) {
        this(title, body, OptionalInt.of(color));
    }

    /** A post with no edge colour. */
    public WebhookMessage(@NotNull String title, @NotNull String body) {
        this(title, body, OptionalInt.empty());
    }

    /** Whether there is anything to post: a message with neither title nor body is the off switch. */
    public boolean isEmpty() {
        return title.isBlank() && body.isBlank();
    }

    /** The request body Discord's webhook endpoint takes. */
    public @NotNull String toJson() {
        JsonObject embed = new JsonObject();
        if (!title.isBlank()) {
            embed.addProperty("title", clip(title, TITLE_LIMIT));
        }
        if (!body.isBlank()) {
            embed.addProperty("description", clip(body, BODY_LIMIT));
        }
        color.ifPresent(edge -> embed.addProperty("color", edge));
        JsonArray embeds = new JsonArray();
        embeds.add(embed);

        JsonObject allowedMentions = new JsonObject();
        allowedMentions.add("parse", new JsonArray());

        JsonObject payload = new JsonObject();
        payload.add("embeds", embeds);
        payload.add("allowed_mentions", allowedMentions);
        return payload.toString();
    }

    private static @NotNull String clip(@NotNull String text, int limit) {
        if (text.length() <= limit) {
            return text;
        }
        return text.substring(0, limit - CUT.length()) + CUT;
    }
}
