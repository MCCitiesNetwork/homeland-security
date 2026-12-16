package com.minecraftcitiesnetwork.homelandsecurity.paper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class PluginDescriptorTest {

    @Test
    void theDescriptorNamesTheMainClassAndHasItsVersionExpanded() throws IOException {
        String descriptor;
        try (InputStream stream = HomelandSecurity.class.getResourceAsStream("/paper-plugin.yml")) {
            Assertions.assertThat(stream).as("paper-plugin.yml on the classpath").isNotNull();
            descriptor = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        Assertions.assertThat(descriptor)
                .contains("main: " + HomelandSecurity.class.getName())
                .doesNotContain("${");
    }
}
