package com.minecraftcitiesnetwork.homelandsecurity.npc;

import com.minecraftcitiesnetwork.homelandsecurity.api.npc.PacketNPC;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.UUID;

class NPCManagerImpTest {

    private static final int ENTITY_ID = 1_234_567;

    private final NPCManagerImp manager = new NPCManagerImp();

    private static PacketNPC packetNPC() {
        PacketNPC npc = Mockito.mock(PacketNPC.class);
        Mockito.when(npc.uniqueIdentifier()).thenReturn(UUID.randomUUID());
        Mockito.when(npc.entityId()).thenReturn(ENTITY_ID);
        return npc;
    }

    @Test
    void aRegisteredPacketNPCIsFoundByItsEntityId() {
        PacketNPC npc = packetNPC();

        manager.addNPC(npc);

        Assertions.assertThat(manager.getPacketNPCByEntityId(ENTITY_ID)).containsSame(npc);
    }

    @Test
    void aRemovedPacketNPCIsNoLongerFoundByItsEntityId() {
        PacketNPC npc = packetNPC();
        manager.addNPC(npc);

        manager.removeNPC(npc);

        Assertions.assertThat(manager.getPacketNPCByEntityId(ENTITY_ID)).isEmpty();
        Assertions.assertThat(manager.allNPCs()).isEmpty();
    }

    @Test
    void removingAnotherNPCWithTheSameEntityIdLeavesTheRegisteredOne() {
        PacketNPC registered = packetNPC();
        manager.addNPC(registered);

        manager.removeNPC(packetNPC());

        Assertions.assertThat(manager.getPacketNPCByEntityId(ENTITY_ID)).containsSame(registered);
    }
}
