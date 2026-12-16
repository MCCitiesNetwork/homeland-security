package com.minecraftcitiesnetwork.homelandsecurity.text;

import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.ConfigYaml;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MessagesBackstopTest {

    /**
     * The default MiniMessage is lenient, so no text of a line makes it throw: the catch in
     * {@code withoutPrefix} is a backstop this test cannot reach. It holds what can be shown.
     */
    @Test
    @DisplayName("withoutPrefix renders an odd or absent line as text and does not throw")
    void oddLinesDoNotThrow() throws Exception {
        Messages.apply(ConfigYaml.parse("odd: '<prefix> <red<unclosed </nothing> <nosuchtag>'\nfine: '<prefix> <green>ok'\n"));

        Assertions.assertThat(Messages.withoutPrefix("odd")).isNotNull();
        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(Messages.withoutPrefix("fine"))).isEqualTo("ok");
        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(Messages.withoutPrefix("absent"))).isEqualTo("absent");
    }
}
