package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.brushable;

import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockChange;
import org.jetbrains.annotations.NotNull;

public final class PacketBrushableAdapterFactory {

    private PacketBrushableAdapterFactory() {
    }

    public static @NotNull WrapperPlayServerBlockChange fakeBlock(
            @NotNull Vector3i pos,
            @NotNull WrappedBlockState state
    ){
        return new WrapperPlayServerBlockChange(pos, state);
    }
}
