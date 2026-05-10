package net.democracycraft.homelandSecurity.internal.util.namespace;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import org.bukkit.NamespacedKey;

public enum HomelandSecurityNamespacedKey {

    CLUE("clue"),
    CORPSE("corpse"),
    ATTACK_TYPE("attackType"),
    INVESTIGATION("investigation"),;

    private final String key;



    HomelandSecurityNamespacedKey(String key) {
        this.key = key;
    }

    public NamespacedKey getKey() {
        return  new NamespacedKey(HomelandSecurity.getInstance(), key);
    }


}
