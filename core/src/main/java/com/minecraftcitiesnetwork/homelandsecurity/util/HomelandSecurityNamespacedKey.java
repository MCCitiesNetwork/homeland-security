package com.minecraftcitiesnetwork.homelandsecurity.util;

import java.util.Locale;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

public enum HomelandSecurityNamespacedKey {

    CLUE("clue"),
    CORPSE("corpse"),
    ATTACK_TYPE("attacktype"),
    ENTITY_NPC("entitynpc"), // used for entity npc cleanup
    INVESTIGATION("investigation"),

    /** Marks a firework this plugin launched for show, so its explosion is stripped of damage. */
    CELEBRATION_FIREWORK("celebrationfirework"),

    CLUE_UNIQUE_IDENTIFIER("clue_unique_identifier"),

    /** The detective a clue item came out of the ground for, so its loss is charged to them. */
    BRUSHED_BY("brushed_by");

    /** The plugin's name in lower case, which is the namespace the server gives its keys. */
    public static final @NotNull String NAMESPACE = "homelandsecurity";

    private final @NotNull NamespacedKey built;

    HomelandSecurityNamespacedKey(@NotNull String key) {
        this.built = of(key);
    }

    public @NotNull NamespacedKey key() {
        return built;
    }

    /**
     * A key of this plugin's, folded to lower case as the server folds one built from the plugin.
     * These keys are stored on entities and items, so the two must stay the same key.
     */
    public static @NotNull NamespacedKey of(@NotNull String key) {
        return new NamespacedKey(NAMESPACE, key.toLowerCase(Locale.ROOT));
    }
}
