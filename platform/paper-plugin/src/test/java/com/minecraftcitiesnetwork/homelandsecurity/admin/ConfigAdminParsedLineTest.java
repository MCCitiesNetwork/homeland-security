package com.minecraftcitiesnetwork.homelandsecurity.admin;

import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.ConfigYaml;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ConfigAdminParsedLineTest {

    @Test
    @DisplayName("the parsed preview is dark grey where the value sets no colour, and keeps its own where it does")
    void previewKeepsTheLabelColour() throws Exception {
        Messages.apply(ConfigYaml.parse("admin:\n  config:\n    parsed-label: '<dark_gray>    parsed: '\n"));

        Component line = ConfigAdminCommand.parsedLine("plain <green>coloured");

        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(line)).isEqualTo("    parsed: plain coloured");
        Component preview = line.children().getLast();
        Assertions.assertThat(preview.color()).isEqualTo(NamedTextColor.DARK_GRAY);
        Assertions.assertThat(preview.children()).anyMatch(child -> NamedTextColor.GREEN.equals(child.color()));
    }
}
