package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.discord;

import static org.assertj.core.api.Assertions.assertThat;

import net.democracycraft.homelandSecurity.internal.data.config.notification.DiscordWebhookConfig;
import net.democracycraft.homelandSecurity.internal.data.config.notification.DiscordWebhookSettings;
import net.democracycraft.homelandSecurity.internal.data.config.notification.DiscordWebhookSettings.EventSettings;
import net.democracycraft.homelandSecurity.internal.data.config.notification.DiscordWebhookSettings.WebhookSettings;
import net.democracycraft.homelandSecurity.internal.service.integration.discord.WebhookEvent;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The listener's own job is the fan-out: one rendering, one send per webhook that listed the event,
 * and no work at all for an event nobody listens for.
 */
class DiscordWebhookListenerTest {

    private static final ComponentLogger LOGGER = ComponentLogger.logger("DiscordWebhookListenerTest");
    private static final String PUBLIC_URL = "https://discord.com/api/webhooks/1/public";
    private static final String STAFF_URL = "https://discord.com/api/webhooks/2/staff";

    private record Sent(URI url, String body) {
    }

    private static DiscordWebhookConfig config() {
        return new DiscordWebhookConfig(new DiscordWebhookSettings(
                Map.of(
                        "public", new WebhookSettings(PUBLIC_URL, List.of("player-jailed")),
                        "staff", new WebhookSettings(STAFF_URL, List.of("player-jailed", "case-solved"))),
                Map.of(
                        "player-jailed", new EventSettings("Arrest", "%player_name% jailed", "#c0392b"),
                        "case-solved", new EventSettings("Solved", "%case_reference%", null))),
                LOGGER);
    }

    @Test
    @DisplayName("one event is rendered once and sent to every webhook that lists it")
    void fansOutToEveryListedWebhook() {
        List<Sent> sent = new ArrayList<>();
        DiscordWebhookConfig config = config();
        DiscordWebhookListener listener = new DiscordWebhookListener(() -> config, (url, body) -> sent.add(new Sent(url, body)));

        listener.post(WebhookEvent.PLAYER_JAILED, () -> Map.of("%player_name%", "Steve"));

        // Map.of keeps no order, so neither does the fan-out here; file order is the config test's concern.
        assertThat(sent).extracting(Sent::url).containsExactlyInAnyOrder(URI.create(PUBLIC_URL), URI.create(STAFF_URL));
        assertThat(sent).extracting(Sent::body).allSatisfy(body -> assertThat(body).contains("Steve jailed"));
        assertThat(sent.get(0).body()).isEqualTo(sent.get(1).body());
    }

    @Test
    @DisplayName("an event nobody listens for builds no placeholders and sends nothing")
    void anUnlistenedEventCostsNothing() {
        List<Sent> sent = new ArrayList<>();
        AtomicInteger placeholdersBuilt = new AtomicInteger();
        DiscordWebhookConfig config = config();
        DiscordWebhookListener listener = new DiscordWebhookListener(() -> config, (url, body) -> sent.add(new Sent(url, body)));

        listener.post(WebhookEvent.PLAYER_RELEASED, () -> {
            placeholdersBuilt.incrementAndGet();
            return Map.of();
        });

        assertThat(sent).isEmpty();
        assertThat(placeholdersBuilt).hasValue(0);
    }

    @Test
    @DisplayName("a config that has not loaded yet is skipped, not thrown out of the event")
    void anUnloadedConfigIsSkipped() {
        List<Sent> sent = new ArrayList<>();
        DiscordWebhookListener listener = new DiscordWebhookListener(
                () -> { throw new IllegalStateException("DiscordWebhookConfig is not initialized yet."); },
                (url, body) -> sent.add(new Sent(url, body)));

        listener.post(WebhookEvent.PLAYER_JAILED, Map::of);

        assertThat(sent).isEmpty();
    }

    @Test
    @DisplayName("a reload is seen: the supplier is read on every event")
    void aReloadIsSeen() {
        List<Sent> sent = new ArrayList<>();
        DiscordWebhookConfig[] current = {config()};
        DiscordWebhookListener listener = new DiscordWebhookListener(() -> current[0], (url, body) -> sent.add(new Sent(url, body)));

        current[0] = new DiscordWebhookConfig(new DiscordWebhookSettings(Map.of(), Map.of()), LOGGER);
        listener.post(WebhookEvent.PLAYER_JAILED, () -> Map.of("%player_name%", "Steve"));

        assertThat(sent).isEmpty();
    }
}
