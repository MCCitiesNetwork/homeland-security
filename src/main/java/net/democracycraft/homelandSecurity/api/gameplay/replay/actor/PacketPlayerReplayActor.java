package net.democracycraft.homelandSecurity.api.gameplay.replay.actor;

import net.democracycraft.homelandSecurity.api.util.npc.PacketNPC;

/**
 * The human actor: a packet-spawned player clone wearing the portrayed player's own skin and
 * name, swinging their recorded weapon.
 * <p>
 * This is what a suspect or a human victim is re-enacted as. A player body is the only one that
 * can hold an item, swing an arm and draw a bow, so the weapon side of {@link ReplayActor} only
 * really means something here - on other actor kinds those calls are honest no-ops.
 */
public interface PacketPlayerReplayActor extends NPCReplayActor<PacketNPC> {
}
