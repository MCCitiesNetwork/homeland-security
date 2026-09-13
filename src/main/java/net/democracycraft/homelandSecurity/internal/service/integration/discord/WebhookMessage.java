package net.democracycraft.homelandSecurity.internal.service.integration.discord;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * One post, rendered and ready to send: an embed with a title, a body and an edge colour.
 * <p>
 * The same body goes to every webhook that takes the event, so the message is rendered once and the
 * JSON built once. {@code allowed_mentions} is always empty: a jail reason containing
 * {@code @everyone} is displayed as typed and pings nobody.
 *
 * @param title the embed title, or empty for none
 * @param body  the embed description, or empty for none
 * @param color the edge colour as {@code 0xRRGGBB}, or null for none
 */
public record WebhookMessage(@NotNull String title, @NotNull String body, @Nullable Integer color) {

    /** Discord's own limits; a longer field is refused with a 400 and the post is lost. */
    static final int TITLE_LIMIT = 256;
    static final int BODY_LIMIT = 4096;

    private static final String CUT = "…";

    public WebhookMessage {
        title = title == null ? "" : title;
        body = body == null ? "" : body;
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
        if (color != null) {
            embed.addProperty("color", color);
        }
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
