package com.minecraftcitiesnetwork.homelandsecurity.fixtures;

import com.minecraftcitiesnetwork.homelandsecurity.config.ConfigManager;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.BundledResources;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.BundledYaml;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.nio.file.Path;

/** The config files the plugin ships, read the way the plugin reads them. */
public final class ShippedConfigs {

    private ShippedConfigs() {
    }

    /** The shipped files as the jar holds them, with {@code dataFolder} as the operator's folder. */
    public static @NotNull BundledYaml files(@NotNull Path dataFolder) {
        return new BundledYaml(dataFolder, BundledResources.directory(Modules.plugin().resolve("src/main/resources")));
    }

    /**
     * One file read into its type through the plugin's loader: the operator's copy in
     * {@code dataFolder} when there is one, else the shipped file, copied there first.
     */
    public static <T> @NotNull T read(@NotNull Path dataFolder, @NotNull String resourcePath, @NotNull Class<T> type)
            throws IOException {
        return ConfigManager.readNow(files(dataFolder), Loggers.quiet("ShippedConfigs"), resourcePath, type);
    }
}
