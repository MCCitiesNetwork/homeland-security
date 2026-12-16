package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailResult;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.ConfigYaml;
import com.minecraftcitiesnetwork.homelandsecurity.notification.JailNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.spongepowered.configurate.CommentedConfigurationNode;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** What a refused jailing shows on the form: the screen's line, then the jail's own words, without the chat prefix. */
class JailRefusalsTest {

    private static final String NOTIFICATIONS = "game-config/notification-config/jail-notifications-config.yml";

    private static JailNotificationSettings notifications;
    private static Region jail;

    @BeforeAll
    static void load() throws IOException {
        Messages.apply(ConfigYaml.parse(resource("messages.yml")));
        CommentedConfigurationNode shipped = ConfigYaml.parse(resource(NOTIFICATIONS));
        notifications = notifications(shipped.node("already-jailed-minimessage").getString(""));
        jail = Mockito.mock(Region.class);
        Mockito.when(jail.identifier()).thenReturn("cell-block");
    }

    private static String resource(String name) throws IOException {
        try (InputStream in = JailRefusalsTest.class.getClassLoader().getResourceAsStream(name)) {
            Assertions.assertThat(in).as(name).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static JailNotificationSettings notifications(String alreadyJailed) {
        return new JailNotificationSettings("a", "b", "c", "d", alreadyJailed, "e", "f", "g", "h", "i", "j", "k", "l", "m");
    }

    private static String plain(JailResult.Refused refusal, JailNotificationSettings settings) {
        return PlainTextComponentSerializer.plainText()
                .serialize(JailRefusals.line(refusal, jail, "Steve", settings, Component.text("Could not jail Steve.")));
    }

    @Test
    @DisplayName("an already-jailed refusal says what the jail says in chat, from the same template, without the prefix")
    void alreadyJailedSaysWhyToo() {
        Assertions.assertThat(plain(new JailResult.AlreadyJailed(), notifications))
                .isEqualTo("Could not jail Steve. Steve is already serving a sentence and is not a fugitive.");
    }

    @Test
    @DisplayName("an already-jailed refusal the jail's template switches off is the screen's line alone")
    void alreadyJailedBlankTemplate() {
        Assertions.assertThat(plain(new JailResult.AlreadyJailed(), notifications(""))).isEqualTo("Could not jail Steve.");
    }

    @Test
    @DisplayName("no solitary says which jail and who, then to ask staff")
    void noRegions() {
        Assertions.assertThat(plain(new JailResult.NoRegionsAvailable(), notifications))
                .startsWith("Could not jail Steve. Jail cell-block has no solitary confinement free, so Steve can't be jailed there.")
                .endsWith("Ask staff for help.");
    }

    @Test
    @DisplayName("no teleport location says which jail, then to ask staff")
    void noTeleportLocation() {
        Assertions.assertThat(plain(new JailResult.NoTeleportLocation(), notifications))
                .isEqualTo("Could not jail Steve. Jail cell-block has no teleport location configured. Ask staff for help.");
    }

    @Test
    @DisplayName("a sentence of no length says it has to be longer")
    void invalidSentence() {
        Assertions.assertThat(plain(new JailResult.InvalidSentence(), notifications))
                .isEqualTo("Could not jail Steve. The sentence has to be longer than zero.");
    }

    @Test
    @DisplayName("a failure reads its own message key")
    void failed() {
        Assertions.assertThat(plain(new JailResult.Failed("jail.sentence-too-short"), notifications))
                .isEqualTo("Could not jail Steve. The sentence has to be longer than zero.");
    }

    @Test
    @DisplayName("an offline player adds nothing: no jailing answers it, so the jail says nothing")
    void playerOffline() {
        Assertions.assertThat(plain(new JailResult.PlayerOffline(), notifications)).isEqualTo("Could not jail Steve.");
    }
}
