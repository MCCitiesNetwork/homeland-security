package com.minecraftcitiesnetwork.homelandsecurity.config.yaml;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.ConfigurationNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Which keys the shipped file has and the operator's file does not.
 * <p>
 * Only an <em>absent</em> key is missing. A key that is present but blank or empty is the
 * operator's setting, and a blank template is how a sound, a particle or a message is switched off
 * throughout {@code game-config/}. Configurate's own {@code mergeFrom} fills any node it considers
 * empty - an empty string or an empty list included - so merging with it would put every switched-off
 * setting back on at the next boot. Realty documents the same trap in its {@code taxes.yml}; this
 * class exists so that it cannot happen here.
 */
public final class MissingKeys {

    private MissingKeys() {
    }

    /**
     * The shallowest absent paths: when a whole section is missing its path is reported once, not
     * one path per key inside it, so the section is copied over as a unit with its comments.
     */
    public static @NotNull List<List<String>> find(@NotNull ConfigurationNode live, @NotNull ConfigurationNode shipped) {
        List<List<String>> missing = new ArrayList<>();
        walk(live, shipped, new ArrayList<>(), missing);
        return missing;
    }

    private static void walk(
            @NotNull ConfigurationNode live,
            @NotNull ConfigurationNode shipped,
            @NotNull List<String> path,
            @NotNull List<List<String>> missing
    ) {
        if (!shipped.isMap()) {
            return;
        }
        for (Map.Entry<Object, ? extends ConfigurationNode> entry : shipped.childrenMap().entrySet()) {
            String key = String.valueOf(entry.getKey());
            ConfigurationNode liveChild = live.node(entry.getKey());
            List<String> childPath = new ArrayList<>(path);
            childPath.add(key);
            if (liveChild.virtual()) {
                missing.add(List.copyOf(childPath));
            } else if (entry.getValue().isMap() && liveChild.isMap()) {
                walk(liveChild, entry.getValue(), childPath, missing);
            }
        }
    }
}
