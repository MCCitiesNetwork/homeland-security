package net.democracycraft.homelandSecurity.internal.gameplay.tool.scanner;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.internal.util.namespace.HomelandSecurityNamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Finds the evidence a detective is carrying.
 * <p>
 * A clue item names its case and itself in its persistent data; both are looked back up against
 * the live investigation, so an item whose case has since gone is simply not evidence any more.
 */
public final class InventoryClues {

    /** One carried clue, paired with the case that owns it. */
    public record Carried(@NotNull ItemClue clue, @NotNull UUID investigationId) {}

    private InventoryClues() {
    }

    public static @NotNull List<Carried> carriedBy(
            @NotNull HomelandSecurity plugin, @NotNull Player player) {
        List<Carried> resolved = new ArrayList<>();

        Stream.of(player.getInventory().getContents())
                .filter(Objects::nonNull)
                .filter(item -> item.getPersistentDataContainer().has(HomelandSecurityNamespacedKey.CLUE.getKey()))
                .forEach(item -> {
                    var pdc = item.getPersistentDataContainer();
                    var investigationStr = pdc.get(
                            HomelandSecurityNamespacedKey.INVESTIGATION.getKey(), PersistentDataType.STRING);
                    var clueStr = pdc.get(
                            HomelandSecurityNamespacedKey.CLUE.getKey(), PersistentDataType.STRING);

                    if (investigationStr == null || clueStr == null) {
                        return;
                    }

                    try {
                        UUID investigationId = UUID.fromString(investigationStr);
                        var investigation = plugin.getInvestigationManager().getInvestigation(investigationId);
                        if (investigation == null) {
                            return;
                        }
                        investigation.getClueManager().getCluesByType(ItemClue.class).forEach(clue -> {
                            if (clue.getUniqueIdentifier().toString().equalsIgnoreCase(clueStr)) {
                                resolved.add(new Carried(clue, investigationId));
                            }
                        });
                    } catch (IllegalArgumentException notAnIdentifier) {
                        // An item carrying unreadable data is not evidence.
                    }
                });

        return resolved;
    }
}
