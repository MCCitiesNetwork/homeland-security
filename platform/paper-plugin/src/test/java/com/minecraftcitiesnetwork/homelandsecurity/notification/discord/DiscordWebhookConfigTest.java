package com.minecraftcitiesnetwork.homelandsecurity.notification.discord;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import org.assertj.core.api.Assertions;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.notification.discord.DiscordWebhookSettings.EventSettings;
import com.minecraftcitiesnetwork.homelandsecurity.notification.discord.DiscordWebhookSettings.WebhookSettings;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.ConfigMapping;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.ConfigYaml;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.CommentedConfigurationNode;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Modules;

/**
 * The webhook config decides which channels are told about an arrest, so a bad entry has to cost
 * exactly that entry and nothing more, and a URL that is not Discord's must never be posted to.
 */
class DiscordWebhookConfigTest {

    private static final Logger LOGGER = Loggers.quiet("DiscordWebhookConfigTest");
    private static final String SHIPPED = "game-config/notification-config/discord-webhooks-config.yml";

    private static final String PUBLIC_URL = "https://discord.com/api/webhooks/123456789012345678/AbC-dEf_123";
    private static final String STAFF_URL = "https://discord.com/api/webhooks/234567890123456789/GhI-jKl_456";

    private static EventSettings template(String title) {
        return new EventSettings(title, "body %player_name%", "#c0392b");
    }

    private static Map<String, EventSettings> everyEvent() {
        Map<String, EventSettings> events = new LinkedHashMap<>();
        for (WebhookEvent event : WebhookEvent.values()) {
            events.put(event.key(), template(event.key()));
        }
        return events;
    }

    private static DiscordWebhookConfig config(Map<String, WebhookSettings> webhooks) {
        return new DiscordWebhookConfig(new DiscordWebhookSettings(webhooks, everyEvent()), LOGGER);
    }

    private static Map<String, WebhookSettings> webhooks(Object... namesAndSettings) {
        Map<String, WebhookSettings> webhooks = new LinkedHashMap<>();
        for (int index = 0; index < namesAndSettings.length; index += 2) {
            webhooks.put((String) namesAndSettings[index], (WebhookSettings) namesAndSettings[index + 1]);
        }
        return webhooks;
    }

    @Test
    @DisplayName("the shipped file reads, has a template for every event, and lists no webhooks")
    void shippedFileReadsAndCoversEveryEvent() throws Exception {
        String text = Files.readString(Modules.plugin().resolve("src/main/resources").resolve(SHIPPED), StandardCharsets.UTF_8);
        CommentedConfigurationNode node = ConfigYaml.parse(text);
        DiscordWebhookSettings settings = ConfigMapping.read(node, node.copy(), DiscordWebhookSettings.class, SHIPPED,
                refusal -> Assertions.fail("the shipped file should read without a refusal: " + refusal));

        // Missing keys are copied in from the shipped file on every load, sections included. A
        // webhook shipped here would come back every time an operator renamed or deleted it, so
        // the example lives in the comment and this stays empty.
        Assertions.assertThat(settings.webhooks()).isEmpty();

        // The events section is the other way round: every event's template has to ship, or a
        // server is never given one and the event is silently off everywhere.
        for (WebhookEvent event : WebhookEvent.values()) {
            Assertions.assertThat(settings.events()).as("events.%s ships", event.key()).containsKey(event.key());
        }
        DiscordWebhookConfig config = new DiscordWebhookConfig(settings, LOGGER);
        for (WebhookEvent event : WebhookEvent.values()) {
            Assertions.assertThat(config.render(event, Map.of())).as("events.%s renders", event.key()).isPresent();
        }
    }

    @Test
    @DisplayName("an event goes to every webhook that lists it, and only those")
    void anEventGoesToEveryWebhookThatListsIt() {
        DiscordWebhookConfig config = config(webhooks(
                "public", new WebhookSettings(PUBLIC_URL, List.of("player-jailed", "case-solved")),
                "staff", new WebhookSettings(STAFF_URL, List.of("case-solved", "wanted-level-changed"))));

        Assertions.assertThat(config.webhooksFor(WebhookEvent.CASE_SOLVED))
                .containsExactly(URI.create(PUBLIC_URL), URI.create(STAFF_URL));
        Assertions.assertThat(config.webhooksFor(WebhookEvent.PLAYER_JAILED)).containsExactly(URI.create(PUBLIC_URL));
        Assertions.assertThat(config.webhooksFor(WebhookEvent.PLAYER_RELEASED)).isEmpty();
        Assertions.assertThat(config.posts(WebhookEvent.PLAYER_RELEASED)).isFalse();
        Assertions.assertThat(config.listenedEvents())
                .containsExactlyInAnyOrder(WebhookEvent.PLAYER_JAILED, WebhookEvent.CASE_SOLVED, WebhookEvent.WANTED_LEVEL_CHANGED);
    }

    @Test
    @DisplayName("an unknown event name costs that entry, not the webhook")
    void anUnknownEventCostsOnlyThatEntry() {
        DiscordWebhookConfig config = config(webhooks(
                "public", new WebhookSettings(PUBLIC_URL, List.of("player-jailed", "player-jaild", "Case-Solved "))));

        Assertions.assertThat(config.webhooksFor(WebhookEvent.PLAYER_JAILED)).containsExactly(URI.create(PUBLIC_URL));
        Assertions.assertThat(config.webhooksFor(WebhookEvent.CASE_SOLVED)).containsExactly(URI.create(PUBLIC_URL));
        Assertions.assertThat(config.listenedEvents()).hasSize(2);
    }

    @Test
    @DisplayName("a URL that is not Discord's is never posted to")
    void aForeignUrlIsSkipped() {
        DiscordWebhookConfig config = config(webhooks(
                "typo", new WebhookSettings("https://discord.com/api/webhook/1/abc", List.of("player-jailed")),
                "elsewhere", new WebhookSettings("https://example.com/api/webhooks/1/abc", List.of("player-jailed")),
                "plain", new WebhookSettings("http://discord.com/api/webhooks/1/abc", List.of("player-jailed")),
                "words", new WebhookSettings("paste the url here", List.of("player-jailed"))));

        Assertions.assertThat(config.posts(WebhookEvent.PLAYER_JAILED)).isFalse();
    }

    @Test
    @DisplayName("Discord's other hosts are accepted")
    void discordsOtherHostsAreAccepted() {
        DiscordWebhookConfig config = config(webhooks(
                "old", new WebhookSettings("https://discordapp.com/api/webhooks/1/abc", List.of("player-jailed")),
                "canary", new WebhookSettings("https://canary.discord.com/api/webhooks/1/abc", List.of("player-jailed")),
                "ptb", new WebhookSettings("https://ptb.discord.com/api/webhooks/1/abc", List.of("player-jailed"))));

        Assertions.assertThat(config.webhooksFor(WebhookEvent.PLAYER_JAILED)).hasSize(3);
    }

    @Test
    @DisplayName("a blank URL is the off switch")
    void aBlankUrlIsOff() {
        DiscordWebhookConfig config = config(webhooks(
                "off", new WebhookSettings("", List.of("player-jailed")),
                "spaces", new WebhookSettings("   ", List.of("player-jailed"))));

        Assertions.assertThat(config.posts(WebhookEvent.PLAYER_JAILED)).isFalse();
    }

    @Test
    @DisplayName("one URL under two names posts once per event, not twice")
    void oneUrlUnderTwoNamesPostsOnce() {
        DiscordWebhookConfig config = config(webhooks(
                "a", new WebhookSettings(PUBLIC_URL, List.of("player-jailed")),
                "b", new WebhookSettings(PUBLIC_URL, List.of("player-jailed"))));

        Assertions.assertThat(config.webhooksFor(WebhookEvent.PLAYER_JAILED)).containsExactly(URI.create(PUBLIC_URL));
    }

    @Test
    @DisplayName("what a player typed is escaped; the template's own formatting is not")
    void valuesAreEscapedAndTheTemplateIsNot() {
        DiscordWebhookConfig config = config(webhooks("public", new WebhookSettings(PUBLIC_URL, List.of("player-jailed"))));

        Optional<WebhookMessage> message = config.render(WebhookEvent.PLAYER_JAILED, Map.of(
                "%player_name%", "**[evil](https://example.com)**"));

        Assertions.assertThat(message).isPresent();
        Assertions.assertThat(message.get().body())
                .isEqualTo("body \\*\\*\\[evil\\]\\(https://example.com\\)\\*\\*");
        Assertions.assertThat(message.get().color()).hasValue(0xc0392b);
    }

    @Test
    @DisplayName("a placeholder with no value is bound as nothing, as it was before the escape took only text")
    void aPlaceholderWithNoValueIsBoundAsNothing() {
        DiscordWebhookConfig config = config(webhooks("public", new WebhookSettings(PUBLIC_URL, List.of("player-jailed"))));
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", null);

        Optional<WebhookMessage> message = config.render(WebhookEvent.PLAYER_JAILED, placeholders);

        Assertions.assertThat(message).isPresent();
        Assertions.assertThat(message.get().body()).isEqualTo("body ");
    }

    @Test
    @DisplayName("blank title and body together switch the event off; a bad colour costs only the colour")
    void blankTemplateIsOffAndBadColourCostsOnlyTheColour() {
        Map<String, EventSettings> events = everyEvent();
        events.put(WebhookEvent.PLAYER_JAILED.key(), new EventSettings("", " ", "#c0392b"));
        events.put(WebhookEvent.PLAYER_RELEASED.key(), new EventSettings("Release", "", "red"));
        events.put(WebhookEvent.CASE_SOLVED.key(), new EventSettings("Solved", "", "27ae60"));
        DiscordWebhookConfig config = new DiscordWebhookConfig(new DiscordWebhookSettings(
                webhooks("public", new WebhookSettings(PUBLIC_URL, List.of("player-jailed", "player-released", "case-solved"))),
                events), LOGGER);

        Assertions.assertThat(config.posts(WebhookEvent.PLAYER_JAILED)).isFalse();
        Assertions.assertThat(config.render(WebhookEvent.PLAYER_JAILED, Map.of())).isEmpty();

        Optional<WebhookMessage> released = config.render(WebhookEvent.PLAYER_RELEASED, Map.of());
        Assertions.assertThat(released).isPresent();
        Assertions.assertThat(released.get().title()).isEqualTo("Release");
        Assertions.assertThat(released.get().color()).isEmpty();

        Assertions.assertThat(config.render(WebhookEvent.CASE_SOLVED, Map.of())).get()
                .extracting(WebhookMessage::color).isEqualTo(OptionalInt.of(0x27ae60));
    }

    @Test
    @DisplayName("every case status has an event, so no status change is silently unpostable")
    void everyStatusHasAnEvent() {
        for (InvestigationStatus status : InvestigationStatus.values()) {
            Assertions.assertThat(WebhookEvent.forStatus(status)).isNotNull();
        }
    }

    @Test
    @DisplayName("a loopback receiver is accepted only under the JVM flag, and never another host or localhost")
    void loopbackOnlyUnderTheFlag() {
        String loopback = "http://127.0.0.1:41234/api/webhooks/123456789012345678/AbCdEf";
        Assertions.assertThat(DiscordWebhookConfig.isAccepted(loopback, false)).isFalse();
        Assertions.assertThat(DiscordWebhookConfig.isAccepted(loopback, true)).isTrue();
        Assertions.assertThat(DiscordWebhookConfig.isAccepted("http://localhost:41234/api/webhooks/1/AbCdEf", true)).isFalse();
        Assertions.assertThat(DiscordWebhookConfig.isAccepted("http://127.0.0.1.evil.com:80/api/webhooks/1/AbCdEf", true)).isFalse();
        Assertions.assertThat(DiscordWebhookConfig.isAccepted("http://10.0.0.1:80/api/webhooks/1/AbCdEf", true)).isFalse();
        Assertions.assertThat(DiscordWebhookConfig.isAccepted("https://discord.com/api/webhooks/1/AbCdEf", false)).isTrue();
    }
}
