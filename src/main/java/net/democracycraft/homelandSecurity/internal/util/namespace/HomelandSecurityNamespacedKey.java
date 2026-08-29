package net.democracycraft.homelandSecurity.internal.util.namespace;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import org.bukkit.NamespacedKey;

public enum HomelandSecurityNamespacedKey {

    CLUE("clue"),
    CORPSE("corpse"),
    ATTACK_TYPE("attacktype"),
    ENTITY_NPC("entitynpc"), // used for entity npc cleanup
    INVESTIGATION("investigation"),

    /** Marks a firework this plugin launched for show, so its explosion is stripped of damage. */
    CELEBRATION_FIREWORK("celebrationfirework"),

    CLUE_UNIQUE_IDENTIFIER("clue_unique_identifier");

    private final String key;



    HomelandSecurityNamespacedKey(String key) {
        this.key = key;
    }

    public NamespacedKey getKey() {
        return  new NamespacedKey(HomelandSecurity.getInstance(), key);
    }


}
