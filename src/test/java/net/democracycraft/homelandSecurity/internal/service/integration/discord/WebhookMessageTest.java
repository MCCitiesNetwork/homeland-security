package net.democracycraft.homelandSecurity.internal.service.integration.discord;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.democracycraft.homelandSecurity.internal.data.config.notification.DiscordWebhookConfig;
import net.democracycraft.homelandSecurity.internal.data.config.notification.DiscordWebhookSettings;
import net.democracycraft.homelandSecurity.internal.data.config.yaml.ConfigMapping;
import net.democracycraft.homelandSecurity.internal.data.config.yaml.ConfigYaml;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.CommentedConfigurationNode;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * The request body is the whole contract with Discord: an embed, and a mention policy that lets
 * nothing a player typed ping anyone.
 */
class WebhookMessageTest {

    private static final String SHIPPED = "game-config/notification-config/discord-webhooks-config.yml";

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

    @Test
    @DisplayName("a case void posts its reason escaped and pings nobody")
    void caseVoidedEscapesTheReason() throws Exception {
        JsonObject payload = renderShipped(WebhookEvent.CASE_VOIDED, Map.of(
                "%case_reference%", "HS-4F2A",
                "%voided_by%", "Alex",
                "%reason%", "**bold** @everyone",
                "%charges%", "3"));

        assertEscapedAndSilent(payload);
        assertThat(description(payload)).contains("HS-4F2A").contains("Alex").contains("3");
    }

    @Test
    @DisplayName("a charge void posts its reason escaped and pings nobody")
    void chargeVoidedEscapesTheReason() throws Exception {
        JsonObject payload = renderShipped(WebhookEvent.CHARGE_VOIDED, Map.of(
                "%player_name%", "Steve",
                "%points%", "2",
                "%case_reference%", "",
                "%voided_by%", "Alex",
                "%reason%", "**bold** @everyone"));

        assertEscapedAndSilent(payload);
        assertThat(description(payload)).contains("Steve").contains("Alex").doesNotContain("%case_reference%");
    }

    private static JsonObject renderShipped(WebhookEvent event, Map<String, String> placeholders) throws Exception {
        String text = Files.readString(Path.of("src/main/resources", SHIPPED), StandardCharsets.UTF_8);
        CommentedConfigurationNode node = ConfigYaml.parse(text);
        DiscordWebhookSettings settings = ConfigMapping.read(node, node.copy(), DiscordWebhookSettings.class, SHIPPED,
                refusal -> fail("the shipped file should read without a refusal: " + refusal));
        DiscordWebhookConfig config = new DiscordWebhookConfig(settings, ComponentLogger.logger("WebhookMessageTest"));
        WebhookMessage message = config.render(event, placeholders).orElseThrow();
        return JsonParser.parseString(message.toJson()).getAsJsonObject();
    }

    private static String description(JsonObject payload) {
        return payload.getAsJsonArray("embeds").get(0).getAsJsonObject().get("description").getAsString();
    }

    private static void assertEscapedAndSilent(JsonObject payload) {
        assertThat(description(payload)).contains("\\*\\*bold\\*\\* @everyone").doesNotContain(" **bold**");
        assertThat(payload.getAsJsonObject("allowed_mentions").getAsJsonArray("parse")).isEmpty();
    }
}
