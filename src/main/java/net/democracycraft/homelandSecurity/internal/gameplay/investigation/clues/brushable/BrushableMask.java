package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable;

import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerMultiBlockChange.EncodedBlock;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.Function;

/**
 * Hides a buried clue inside a batched block update.
 * <p>
 * The server sends the changes of one tick per chunk section: a single change as a block update,
 * two or more as one batch. A search places all its clues in the same tick, close to the body, so
 * they usually share a section and go out as a batch. Only single updates used to be rewritten, so
 * everyone in view saw the real suspicious sand - and anyone outside the scene kept seeing it until
 * they reloaded the chunk.
 */
public final class BrushableMask {

    private BrushableMask() {
    }

    /**
     * Rewrites every entry of a batch that sits on a clue into the block the clue stands in for.
     * The entries are changed in place; their coordinates are absolute.
     *
     * @param blocks the batch's entries
     * @param fakeAt the global block-state id a position should show, or empty when no clue is
     *               buried there. An id rather than a state because that is all the entry stores.
     * @return the positions rewritten, empty when the batch touches no clue
     */
    public static @NotNull List<Vector3i> maskBatch(
            @NotNull EncodedBlock @NotNull [] blocks,
            @NotNull Function<Vector3i, OptionalInt> fakeAt
    ) {
        List<Vector3i> masked = new ArrayList<>();
        for (EncodedBlock block : blocks) {
            Vector3i position = new Vector3i(block.getX(), block.getY(), block.getZ());
            OptionalInt fake = fakeAt.apply(position);
            if (fake.isPresent()) {
                block.setBlockId(fake.getAsInt());
                masked.add(position);
            }
        }
        return masked;
    }
}
