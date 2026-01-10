package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable;

import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockChange;

public final class PacketBrushableAdapterFactory {

    public static WrapperPlayServerBlockChange fakeBlock(
            Vector3i pos,
            WrappedBlockState state
    ){
        return new WrapperPlayServerBlockChange(pos, state);
    }
}
