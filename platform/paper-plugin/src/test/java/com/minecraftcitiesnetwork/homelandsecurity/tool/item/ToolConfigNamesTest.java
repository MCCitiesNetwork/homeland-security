package com.minecraftcitiesnetwork.homelandsecurity.tool.item;

import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.ConfigYaml;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Modules;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.spongepowered.configurate.ConfigurateException;

import java.io.IOException;
import java.nio.file.Files;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Every tool's file reaches its config with each of the four names in its own place: the namespace,
 * the key, the name and the description. They are four strings in a row, so two swapped would compile.
 */
class ToolConfigNamesTest {

    /** Reads a tool's file into the config the plugin builds from it. */
    @FunctionalInterface
    private interface Reader {
        ItemToolConfig read(String yaml) throws ConfigurateException;
    }

    private static <S> Reader reader(Class<S> type, Function<S, ItemToolConfig> build) {
        return yaml -> build.apply(ConfigYaml.parse(yaml).get(type));
    }

    static Stream<Arguments> tools() {
        return Stream.of(
                Arguments.of("baton-config.yml", reader(BatonToolSettings.class, BatonToolConfig::new)),
                Arguments.of("handcuffs-config.yml", reader(HandCuffsSettings.class, HandCuffsConfig::new)),
                Arguments.of("magnified-glass-config.yml", reader(MagnifiedGlassSettings.class, MagnifiedGlassConfig::new)),
                Arguments.of("pepperspray-config.yml", reader(PepperSprayToolSettings.class, PepperSprayToolConfig::new)),
                Arguments.of("taser-config.yml", reader(TaserToolSettings.class, TaserToolConfig::new)));
    }

    /** The shipped file, with each of the four names written as a value of its own. */
    private static String withDistinctNames(String shipped) {
        return shipped
                .replaceFirst("(?m)^namespace: .*$", "namespace: 'the-namespace'")
                .replaceFirst("(?m)^key: .*$", "key: 'the-key'")
                .replaceFirst("(?m)^name-mini-message: .*$", "name-mini-message: 'The Name'")
                .replaceFirst("(?m)^description-mini-message: .*$", "description-mini-message: 'The description'");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("tools")
    @DisplayName("a tool's namespace, key, name and description each reach their own place")
    void eachNameReachesItsPlace(String file, Reader reader) throws IOException {
        String shipped = Files.readString(Modules.plugin().resolve("src/main/resources/game-config/tool-configs").resolve(file));

        ItemToolConfig config = reader.read(withDistinctNames(shipped));

        Assertions.assertThat(config.namespace()).isEqualTo("the-namespace");
        Assertions.assertThat(config.key()).isEqualTo("the-key");
        Assertions.assertThat(config.nameMiniMessage()).isEqualTo("The Name");
        Assertions.assertThat(config.descriptionMiniMessage()).isEqualTo("The description");
        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(config.keyedDescribable().name())).isEqualTo("The Name");
        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(config.keyedDescribable().description()))
                .isEqualTo("The description");
    }
}
