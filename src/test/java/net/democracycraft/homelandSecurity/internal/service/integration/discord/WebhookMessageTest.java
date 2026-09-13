package net.democracycraft.homelandSecurity.internal.service.integration.discord;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The request body is the whole contract with Discord: an embed, and a mention policy that lets
 * nothing a player typed ping anyone.
 */
class WebhookMessageTest {

    @Test
    @DisplayName("the body is one embed and pings nobody")
    void oneEmbedAndNoMentions() {
        JsonObject payload = JsonParser.parseString(
                new WebhookMessage("Arrest", "@everyone was jailed", 0xc0392b).toJson()).getAsJsonObject();

        assertThat(payload.getAsJsonArray("embeds")).hasSize(1);
        JsonObject embed = payload.getAsJsonArray("embeds").get(0).getAsJsonObject();
        assertThat(embed.get("title").getAsString()).isEqualTo("Arrest");
        assertThat(embed.get("description").getAsString()).isEqualTo("@everyone was jailed");
        assertThat(embed.get("color").getAsInt()).isEqualTo(0xc0392b);
        assertThat(payload.getAsJsonObject("allowed_mentions").getAsJsonArray("parse")).isEmpty();
    }

    @Test
    @DisplayName("a blank title, body or colour is left out rather than sent empty")
    void blankFieldsAreLeftOut() {
        JsonObject embed = JsonParser.parseString(new WebhookMessage("", "Body", null).toJson())
                .getAsJsonObject().getAsJsonArray("embeds").get(0).getAsJsonObject();

        assertThat(embed.has("title")).isFalse();
        assertThat(embed.has("color")).isFalse();
        assertThat(embed.get("description").getAsString()).isEqualTo("Body");
        assertThat(new WebhookMessage(" ", "", null).isEmpty()).isTrue();
    }

    @Test
    @DisplayName("a field longer than Discord allows is cut, not refused")
    void longFieldsAreCut() {
        String longBody = "x".repeat(WebhookMessage.BODY_LIMIT + 50);
        JsonObject embed = JsonParser.parseString(new WebhookMessage("t", longBody, null).toJson())
                .getAsJsonObject().getAsJsonArray("embeds").get(0).getAsJsonObject();

        assertThat(embed.get("description").getAsString()).hasSize(WebhookMessage.BODY_LIMIT).endsWith("…");
    }

    @Test
    @DisplayName("every formatting character is escaped and plain text is untouched")
    void markdownIsEscaped() {
        assertThat(DiscordMarkdown.escape("Jail_Block *now* `x` ~y~ |z| >q #h [l](u) \\")).isEqualTo(
                "Jail\\_Block \\*now\\* \\`x\\` \\~y\\~ \\|z\\| \\>q \\#h \\[l\\]\\(u\\) \\\\");
        assertThat(DiscordMarkdown.escape("Steve, 30 minutes")).isEqualTo("Steve, 30 minutes");
        assertThat(DiscordMarkdown.escape(null)).isEmpty();
    }
}
