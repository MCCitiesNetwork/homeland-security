package net.democracycraft.homelandSecurity.internal.data.config.yaml;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.ComponentSerializer;
import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.SimpleDateFormatSerializer;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.CommentedConfigurationNode;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.yaml.NodeStyle;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

import java.io.BufferedReader;
import java.io.StringReader;
import java.text.SimpleDateFormat;

/**
 * The one place a YAML loader is built, so every config file - and every test that reads one -
 * parses with the same serializers and the same style.
 * <p>
 * Realty builds its loaders the same way, from one method, for the same reason: a serializer
 * registered in one loader and forgotten in another reads a value one way at boot and another way
 * in a test, and nothing says so.
 */
public final class ConfigYaml {

    private ConfigYaml() {
    }

    /** A loader builder with the plugin's serializers and block style; add a source or a path. */
    public static @NotNull YamlConfigurationLoader.Builder loader() {
        return YamlConfigurationLoader.builder()
                .defaultOptions(options -> options.serializers(builder -> builder
                        .register(Component.class, ComponentSerializer.MINI_MESSAGE)
                        .register(SimpleDateFormat.class, SimpleDateFormatSerializer.INSTANCE)))
                .nodeStyle(NodeStyle.BLOCK)
                .indent(2);
    }

    /**
     * Parses YAML text into a node.
     *
     * @throws ConfigurateException when the text is not valid YAML; the message carries the line
     */
    public static @NotNull CommentedConfigurationNode parse(@NotNull String text) throws ConfigurateException {
        return loader().source(() -> new BufferedReader(new StringReader(text))).build().load();
    }
}
