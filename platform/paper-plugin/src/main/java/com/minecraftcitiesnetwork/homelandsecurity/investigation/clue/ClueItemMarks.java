package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.util.HomelandSecurityNamespacedKey;
import io.papermc.paper.persistence.PersistentDataContainerView;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

/**
 * What a clue item says about itself. Every clue item carries the plugin's mark with its clue's id
 * and the id of its case; one brushed out, handed over by a search or given by staff also names the
 * detective it came out for. Only a clue as it drops, before it is stamped, names nobody.
 *
 * @param clueId    the clue
 * @param caseId    the case it belongs to
 * @param brushedBy the detective it came out of the ground for; empty on a clue as it drops
 */
public record ClueItemMarks(@NotNull UUID clueId, @NotNull UUID caseId, @NotNull Optional<UUID> brushedBy) {

    /**
     * The marks of a clue item, read off it once. Empty for an item that is no clue, which is most
     * items: the clue's own mark is read first, and nothing more when it is not there.
     */
    public static @NotNull Optional<ClueItemMarks> of(@NotNull ItemStack item) {
        PersistentDataContainerView marks = item.getPersistentDataContainer();
        Optional<UUID> clueId = idAt(marks, HomelandSecurityNamespacedKey.CLUE.key());
        if (clueId.isEmpty()) {
            return Optional.empty();
        }
        return idAt(marks, HomelandSecurityNamespacedKey.INVESTIGATION.key())
                .map(caseId -> new ClueItemMarks(clueId.get(), caseId,
                        idAt(marks, HomelandSecurityNamespacedKey.BRUSHED_BY.key())));
    }

    /** The clue an item is, when it is a clue of this case. */
    public static @NotNull Optional<UUID> clueOfCase(@NotNull ItemStack item, @NotNull UUID caseId) {
        return of(item).filter(marks -> marks.caseId().equals(caseId)).map(ClueItemMarks::clueId);
    }

    /** Writes onto a clue item the detective it came out of the ground for. */
    public static void stampBrushedBy(@NotNull ItemStack item, @NotNull UUID detective) {
        item.editPersistentDataContainer(marks ->
                marks.set(HomelandSecurityNamespacedKey.BRUSHED_BY.key(), PersistentDataType.STRING, detective.toString()));
    }

    private static @NotNull Optional<UUID> idAt(@NotNull PersistentDataContainerView marks, @NotNull NamespacedKey key) {
        String id = marks.get(key, PersistentDataType.STRING);
        if (id == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(id));
        } catch (IllegalArgumentException notAnId) {
            return Optional.empty();
        }
    }
}
