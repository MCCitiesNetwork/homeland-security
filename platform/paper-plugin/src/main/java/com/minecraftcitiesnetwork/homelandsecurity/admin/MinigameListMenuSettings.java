package com.minecraftcitiesnetwork.homelandsecurity.admin;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/minigame-list-menu.yml}, as Configurate reads them.
 * A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record MinigameListMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("count-minimessage") @Required @NotNull String countMiniMessage,
        @Setting("row-minimessage") @Required @NotNull String rowMiniMessage,
        @Setting("empty-minimessage") @Required @NotNull String emptyMiniMessage,
        @Setting("pending-state") @Required @NotNull String pendingState,
        @Setting("running-state") @Required @NotNull String runningState,
        @Setting("paused-state") @Required @NotNull String pausedState,
        @Setting("completed-state") @Required @NotNull String completedState,
        @Setting("timed-out-state") @Required @NotNull String timedOutState,
        @Setting("cancelled-state") @Required @NotNull String cancelledState,
        @Setting("forced-win-state") @Required @NotNull String forcedWinState,
        @Setting("forced-loss-state") @Required @NotNull String forcedLossState
) implements ScreenSettings {
}
