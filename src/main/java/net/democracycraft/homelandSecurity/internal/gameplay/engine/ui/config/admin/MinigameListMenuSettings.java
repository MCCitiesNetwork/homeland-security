package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.admin;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/minigame-list-menu.yml}, as Configurate reads them.
 * A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record MinigameListMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("count-minimessage") String countMiniMessage,
        @Setting("row-minimessage") String rowMiniMessage,
        @Setting("empty-minimessage") String emptyMiniMessage,
        @Setting("pending-state") String pendingState,
        @Setting("running-state") String runningState,
        @Setting("paused-state") String pausedState,
        @Setting("completed-state") String completedState,
        @Setting("timed-out-state") String timedOutState,
        @Setting("cancelled-state") String cancelledState,
        @Setting("forced-win-state") String forcedWinState,
        @Setting("forced-loss-state") String forcedLossState
) implements ScreenSettings {
}
