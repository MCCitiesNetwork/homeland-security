package com.minecraftcitiesnetwork.homelandsecurity.api.replay;

import com.minecraftcitiesnetwork.homelandsecurity.api.util.KeyedDescribable;

/**
 * Anything a replay is made of. The root of two families that share nothing but their kind:
 * <ul>
 *     <li>{@link ReplayScriptComponent} - the script. Immutable, weightless, no presence in the
 *     world: a timeline, a track, a keyframe, a shot. It says what happened.</li>
 *     <li>{@link ReplayStageComponent} - the stage. Rendered per viewer, alive until destroyed:
 *     an actor, a marker. It says what is being shown, and to whom.</li>
 * </ul>
 * All this root itself promises is what a component <em>is</em> - its namespaced kind, and a name
 * and description a screen or a log can show without inventing wording. Deliberately nothing more:
 * identity and lifecycle belong to the stage family, because a keyframe has neither. A timeline
 * carries thousands of keyframes, and making every one of them own a UUID and a destructor would
 * be an abstraction the data does not have.
 */
public interface ReplayComponent extends KeyedDescribable {
}
