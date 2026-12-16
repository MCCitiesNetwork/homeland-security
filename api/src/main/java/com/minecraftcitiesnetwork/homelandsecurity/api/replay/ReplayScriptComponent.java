package com.minecraftcitiesnetwork.homelandsecurity.api.replay;

/**
 * The script side of a replay: what happened, as data. A timeline, one actor's track, a single
 * keyframe, the shot attached to one.
 * <p>
 * Script components are immutable and have no presence in the world - nothing to show, nothing to
 * destroy, and no identity of their own: a keyframe is identified by where it sits in its track,
 * not by a handle somebody holds. They exist as components so a replay can name and reason about
 * its parts uniformly, and so the future exact-movement recorder can ship new script kinds without
 * teaching anything else about them.
 * <p>
 * Because they carry no per-instance state beyond their data, implementations should answer
 * {@link com.minecraftcitiesnetwork.homelandsecurity.api.util.KeyedDescribable#namespaceKey()},
 * {@code getName()} and {@code description()} from shared constants. A timeline holds thousands
 * of keyframes; a fresh key or component per keyframe would be pure allocation.
 */
public interface ReplayScriptComponent extends ReplayComponent {
}
