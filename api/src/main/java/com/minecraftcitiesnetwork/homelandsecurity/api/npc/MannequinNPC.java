package com.minecraftcitiesnetwork.homelandsecurity.api.npc;

import org.bukkit.entity.Mannequin;

/**
 * A player's body, as a real mannequin entity rather than a packet-only fake player. Its skin and
 * name are the corpse's, read from the corpse's own record.
 */
public interface MannequinNPC extends EntityNPC<Mannequin> {
}
