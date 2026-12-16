package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/** Who is behind a respawn anchor that blows up: whoever clicked it, if the click was let through. */
class BlockKillListenerTest {

    private final World world = Mockito.mock(World.class);
    private final SetOffBlasts setOffBlasts = new SetOffBlasts(() -> 100L, Object::toString);
    private final BlockKillListener listener = new BlockKillListener(setOffBlasts, new DroppedBlocks(() -> 100L));

    @Test
    @DisplayName("a click on an anchor marks whoever made it")
    void aClickMarksWhoMadeIt() {
        listener.onInteract(clickOnAnchor(Event.Result.DEFAULT));

        Assertions.assertThat(setOffBlasts.by(SetOffBlasts.DAMAGE_TYPE, new Location(world, 14.5D, 64.5D, 11.5D))).contains(Players.ALICE);
    }

    @Test
    @DisplayName("a click a protection plugin refused marks nobody: the anchor was never used")
    void aRefusedClickMarksNobody() {
        listener.onInteract(clickOnAnchor(Event.Result.DENY));

        Assertions.assertThat(setOffBlasts.by(SetOffBlasts.DAMAGE_TYPE, new Location(world, 14.5D, 64.5D, 11.5D))).isEmpty();
    }

    private static PlayerInteractEvent clickOnAnchor(Event.Result useBlock) {
        Player alice = Mockito.mock(Player.class);
        Mockito.when(alice.getUniqueId()).thenReturn(Players.ALICE);
        Block anchor = Mockito.mock(Block.class);
        Mockito.when(anchor.getType()).thenReturn(Material.RESPAWN_ANCHOR);
        Mockito.when(anchor.getX()).thenReturn(14);
        Mockito.when(anchor.getY()).thenReturn(64);
        Mockito.when(anchor.getZ()).thenReturn(11);
        PlayerInteractEvent event = Mockito.mock(PlayerInteractEvent.class);
        Mockito.when(event.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
        Mockito.when(event.getClickedBlock()).thenReturn(anchor);
        Mockito.when(event.getPlayer()).thenReturn(alice);
        Mockito.when(event.useInteractedBlock()).thenReturn(useBlock);
        return event;
    }
}
