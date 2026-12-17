package com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * A told bystander's chance to step in, as it stands: whom they may defend, from whom, and until when
 * their first blow on the attacker still counts as defence.
 *
 * @param attacker     who they may strike
 * @param defended     whom they would be defending
 * @param untilMs      until when, as a hit's time is kept: local wall-clock time read as UTC
 * @param defendedDied whether the defended is dead, so this is the grace after the killing
 */
public record StepInWindow(@NotNull UUID attacker, @NotNull UUID defended, long untilMs, boolean defendedDied) {
}
