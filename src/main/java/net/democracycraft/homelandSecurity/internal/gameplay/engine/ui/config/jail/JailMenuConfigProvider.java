package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class JailMenuConfigProvider {

    private @Nullable GeneratedJailListMenuConfig jailListMenuConfig;
    private @Nullable GeneratedJailConfirmMenuConfig jailConfirmMenuConfig;

    private @Nullable GeneratedProcessingRoomListMenuConfig processingRoomListMenuConfig;
    private @Nullable GeneratedProcessingRoomConfirmMenuConfig processingRoomConfirmMenuConfig;

    private @Nullable GeneratedJailSentenceMenuConfig jailSentenceMenuConfig;

    private @Nullable GeneratedJailHistoryMenuConfig jailHistoryMenuConfig;

    public void setJailListMenuConfig(@NotNull GeneratedJailListMenuConfig jailListMenuConfig) {
        this.jailListMenuConfig = jailListMenuConfig;
    }

    public @NotNull GeneratedJailListMenuConfig getJailListMenuConfig() {
        if (jailListMenuConfig == null) {
            throw new IllegalStateException("JailListMenuConfig is not loaded yet.");
        }
        return jailListMenuConfig;
    }

    public void setJailConfirmMenuConfig(@NotNull GeneratedJailConfirmMenuConfig jailConfirmMenuConfig) {
        this.jailConfirmMenuConfig = jailConfirmMenuConfig;
    }

    public @NotNull GeneratedJailConfirmMenuConfig getJailConfirmMenuConfig() {
        if (jailConfirmMenuConfig == null) {
            throw new IllegalStateException("JailConfirmMenuConfig is not loaded yet.");
        }
        return jailConfirmMenuConfig;
    }

    public void setProcessingRoomListMenuConfig(@NotNull GeneratedProcessingRoomListMenuConfig processingRoomListMenuConfig) {
        this.processingRoomListMenuConfig = processingRoomListMenuConfig;
    }

    public @NotNull GeneratedProcessingRoomListMenuConfig getProcessingRoomListMenuConfig() {
        if (processingRoomListMenuConfig == null) {
            throw new IllegalStateException("ProcessingRoomListMenuConfig is not loaded yet.");
        }
        return processingRoomListMenuConfig;
    }

    public void setProcessingRoomConfirmMenuConfig(@NotNull GeneratedProcessingRoomConfirmMenuConfig processingRoomConfirmMenuConfig) {
        this.processingRoomConfirmMenuConfig = processingRoomConfirmMenuConfig;
    }

    public @NotNull GeneratedProcessingRoomConfirmMenuConfig getProcessingRoomConfirmMenuConfig() {
        if (processingRoomConfirmMenuConfig == null) {
            throw new IllegalStateException("ProcessingRoomConfirmMenuConfig is not loaded yet.");
        }
        return processingRoomConfirmMenuConfig;
    }

    public void setJailSentenceMenuConfig(@NotNull GeneratedJailSentenceMenuConfig jailSentenceMenuConfig) {
        this.jailSentenceMenuConfig = jailSentenceMenuConfig;
    }

    public @NotNull GeneratedJailSentenceMenuConfig getJailSentenceMenuConfig() {
        if (jailSentenceMenuConfig == null) {
            throw new IllegalStateException("JailSentenceMenuConfig is not loaded yet.");
        }
        return jailSentenceMenuConfig;
    }

    private @Nullable GeneratedJailEntryMenuConfig jailEntryMenuConfig;

    private @Nullable GeneratedBailMenuConfig bailMenuConfig;

    public void setBailMenuConfig(@NotNull GeneratedBailMenuConfig bailMenuConfig) {
        this.bailMenuConfig = bailMenuConfig;
    }

    public @NotNull GeneratedBailMenuConfig getBailMenuConfig() {
        if (bailMenuConfig == null) {
            throw new IllegalStateException("BailMenuConfig is not loaded yet.");
        }
        return bailMenuConfig;
    }

    public void setJailEntryMenuConfig(@NotNull GeneratedJailEntryMenuConfig jailEntryMenuConfig) {
        this.jailEntryMenuConfig = jailEntryMenuConfig;
    }

    public @NotNull GeneratedJailEntryMenuConfig getJailEntryMenuConfig() {
        if (jailEntryMenuConfig == null) {
            throw new IllegalStateException("JailEntryMenuConfig is not loaded yet.");
        }
        return jailEntryMenuConfig;
    }

    private @Nullable GeneratedSurrenderConfirmMenuConfig surrenderConfirmMenuConfig;

    public void setSurrenderConfirmMenuConfig(@NotNull GeneratedSurrenderConfirmMenuConfig surrenderConfirmMenuConfig) {
        this.surrenderConfirmMenuConfig = surrenderConfirmMenuConfig;
    }

    public @NotNull GeneratedSurrenderConfirmMenuConfig getSurrenderConfirmMenuConfig() {
        if (surrenderConfirmMenuConfig == null) {
            throw new IllegalStateException("SurrenderConfirmMenuConfig is not loaded yet.");
        }
        return surrenderConfirmMenuConfig;
    }

    public void setJailHistoryMenuConfig(@NotNull GeneratedJailHistoryMenuConfig jailHistoryMenuConfig) {
        this.jailHistoryMenuConfig = jailHistoryMenuConfig;
    }

    public @NotNull GeneratedJailHistoryMenuConfig getJailHistoryMenuConfig() {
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