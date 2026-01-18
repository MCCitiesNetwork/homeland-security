package net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable;

import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.util.Vector3i;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.jetbrains.annotations.Nullable;

public interface PacketBrushableManager {
    void register(PacketBrushableAdapter adapter);

    void removeAdapter(Location location);

    @Nullable WrappedBlockState get(World world, Vector3i pos);

    @Nullable Block getBlock(World world, Vector3i pos);

    void setProgress(Block pos, int stage);

    float getStage(Block pos);

    @Nullable BrushableAnimator getAnimator(Block block);

    void restoreAll();




}
