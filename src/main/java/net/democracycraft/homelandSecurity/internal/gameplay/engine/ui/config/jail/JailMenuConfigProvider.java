package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class JailMenuConfigProvider {

    private @Nullable JailListMenuSettings jailListMenuConfig;
    private @Nullable JailConfirmMenuSettings jailConfirmMenuConfig;

    private @Nullable ProcessingRoomListMenuSettings processingRoomListMenuConfig;
    private @Nullable ProcessingRoomConfirmMenuSettings processingRoomConfirmMenuConfig;

    private @Nullable JailSentenceMenuSettings jailSentenceMenuConfig;

    private @Nullable JailHistoryMenuSettings jailHistoryMenuConfig;

    public void setJailListMenuConfig(@NotNull JailListMenuSettings jailListMenuConfig) {
        this.jailListMenuConfig = jailListMenuConfig;
    }

    public @NotNull JailListMenuSettings getJailListMenuConfig() {
        if (jailListMenuConfig == null) {
            throw new IllegalStateException("JailListMenuConfig is not loaded yet.");
        }
        return jailListMenuConfig;
    }

    public void setJailConfirmMenuConfig(@NotNull JailConfirmMenuSettings jailConfirmMenuConfig) {
        this.jailConfirmMenuConfig = jailConfirmMenuConfig;
    }

    public @NotNull JailConfirmMenuSettings getJailConfirmMenuConfig() {
        if (jailConfirmMenuConfig == null) {
            throw new IllegalStateException("JailConfirmMenuConfig is not loaded yet.");
        }
        return jailConfirmMenuConfig;
    }

    public void setProcessingRoomListMenuConfig(@NotNull ProcessingRoomListMenuSettings processingRoomListMenuConfig) {
        this.processingRoomListMenuConfig = processingRoomListMenuConfig;
    }

    public @NotNull ProcessingRoomListMenuSettings getProcessingRoomListMenuConfig() {
        if (processingRoomListMenuConfig == null) {
            throw new IllegalStateException("ProcessingRoomListMenuConfig is not loaded yet.");
        }
        return processingRoomListMenuConfig;
    }

    public void setProcessingRoomConfirmMenuConfig(@NotNull ProcessingRoomConfirmMenuSettings processingRoomConfirmMenuConfig) {
        this.processingRoomConfirmMenuConfig = processingRoomConfirmMenuConfig;
    }

    public @NotNull ProcessingRoomConfirmMenuSettings getProcessingRoomConfirmMenuConfig() {
        if (processingRoomConfirmMenuConfig == null) {
            throw new IllegalStateException("ProcessingRoomConfirmMenuConfig is not loaded yet.");
        }
        return processingRoomConfirmMenuConfig;
    }

    public void setJailSentenceMenuConfig(@NotNull JailSentenceMenuSettings jailSentenceMenuConfig) {
        this.jailSentenceMenuConfig = jailSentenceMenuConfig;
    }

    public @NotNull JailSentenceMenuSettings getJailSentenceMenuConfig() {
        if (jailSentenceMenuConfig == null) {
            throw new IllegalStateException("JailSentenceMenuConfig is not loaded yet.");
        }
        return jailSentenceMenuConfig;
    }

    private @Nullable JailEntryMenuSettings jailEntryMenuConfig;

    private @Nullable BailMenuSettings bailMenuConfig;

    public void setBailMenuConfig(@NotNull BailMenuSettings bailMenuConfig) {
        this.bailMenuConfig = bailMenuConfig;
    }

    public @NotNull BailMenuSettings getBailMenuConfig() {
        if (bailMenuConfig == null) {
            throw new IllegalStateException("BailMenuConfig is not loaded yet.");
        }
        return bailMenuConfig;
    }

    public void setJailEntryMenuConfig(@NotNull JailEntryMenuSettings jailEntryMenuConfig) {
        this.jailEntryMenuConfig = jailEntryMenuConfig;
    }

    public @NotNull JailEntryMenuSettings getJailEntryMenuConfig() {
        if (jailEntryMenuConfig == null) {
            throw new IllegalStateException("JailEntryMenuConfig is not loaded yet.");
        }
        return jailEntryMenuConfig;
    }

    private @Nullable SurrenderConfirmMenuSettings surrenderConfirmMenuConfig;

    public void setSurrenderConfirmMenuConfig(@NotNull SurrenderConfirmMenuSettings surrenderConfirmMenuConfig) {
        this.surrenderConfirmMenuConfig = surrenderConfirmMenuConfig;
    }

    public @NotNull SurrenderConfirmMenuSettings getSurrenderConfirmMenuConfig() {
        if (surrenderConfirmMenuConfig == null) {
            throw new IllegalStateException("SurrenderConfirmMenuConfig is not loaded yet.");
        }
        return surrenderConfirmMenuConfig;
    }

    public void setJailHistoryMenuConfig(@NotNull JailHistoryMenuSettings jailHistoryMenuConfig) {
        this.jailHistoryMenuConfig = jailHistoryMenuConfig;
    }

    public @NotNull JailHistoryMenuSettings getJailHistoryMenuConfig() {
        if (jailHistoryMenuConfig == null) {
            throw new IllegalStateException("JailHistoryMenuConfig is not loaded yet.");
        }
        return jailHistoryMenuConfig;
    }

    public boolean isFullyLoaded() {
        return jailListMenuConfig != null &&
                jailConfirmMenuConfig != null &&
                processingRoomListMenuConfig != null &&
                processingRoomConfirmMenuConfig != null &&
                jailSentenceMenuConfig != null &&
                jailHistoryMenuConfig != null &&
                jailEntryMenuConfig != null &&
                bailMenuConfig != null &&
                surrenderConfirmMenuConfig != null;
    }
}