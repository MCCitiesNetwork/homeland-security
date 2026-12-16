package com.minecraftcitiesnetwork.homelandsecurity.api.replay.actor;

import com.minecraftcitiesnetwork.homelandsecurity.api.npc.EntityNPC;
import org.bukkit.entity.Entity;

/**
 * A non-player actor: the wolf that was killed, the horse that was shot. A murder case's victim is
 * not always a person - {@code TameableCorpse} exists for exactly that - and a replay of such a
 * case has to put the animal on stage, not a human stand-in wearing its name.
 * <p>
 * The body is an {@link EntityNPC}, so its type is a real Bukkit entity type and the client
 * renders it as the animal it was. The item and swing side of {@link ReplayActor} has no meaning
 * here and is a no-op: an animal's attack is its own animation, not a held weapon.
 *
 * @param <EntityType> the Bukkit entity type being portrayed
 */
public interface EntityNPCReplayActor<EntityType extends Entity>
        extends NPCReplayActor<EntityNPC<EntityType>> {
}
