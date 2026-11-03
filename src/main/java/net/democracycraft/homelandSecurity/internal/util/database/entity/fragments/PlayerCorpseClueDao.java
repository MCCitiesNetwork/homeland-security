package net.democracycraft.homelandSecurity.internal.util.database.entity.fragments;

import net.democracycraft.democracyLib.api.database.annotations.Column;
import net.democracycraft.democracyLib.api.database.annotations.SqlType;
import net.democracycraft.democracyLib.api.database.annotations.Table;

@Table("player_corpse_clues")
public interface PlayerCorpseClueDao extends CorpseClueDao {

    /**
     * The signed skin texture the player wore when they died, so the body keeps its skin across a
     * restart without asking the network. Null for a corpse saved before skins were, and for a
     * player whose profile carried none (a Bedrock player before Geyser's lookup lands).
     */
    @Column(name = "skin_value", nullable = true, type = SqlType.TEXT)
    String getSkinValue();

    /** The signature of {@link #getSkinValue()}; null when there is no skin or it was unsigned. */
    @Column(name = "skin_signature", nullable = true, type = SqlType.TEXT)
    String getSkinSignature();
}
