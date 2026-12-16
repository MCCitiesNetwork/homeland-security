package com.minecraftcitiesnetwork.homelandsecurity.jail;

import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import com.minecraftcitiesnetwork.homelandsecurity.jail.bail.BailMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.processing.ProcessingRoomConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.processing.ProcessingRoomListMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.surrender.SurrenderConfirmMenuSettings;

public class JailMenuConfigProvider {

    private final @NotNull AtomicReference<JailListMenuSettings> jailListMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<JailConfirmMenuSettings> jailConfirmMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<ProcessingRoomListMenuSettings> processingRoomListMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<ProcessingRoomConfirmMenuSettings> processingRoomConfirmMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<JailSentenceMenuSettings> jailSentenceMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<JailHistoryMenuSettings> jailHistoryMenuConfig = new AtomicReference<>();

    public void setJailListMenuConfig(@NotNull JailListMenuSettings jailListMenuConfig) {
        this.jailListMenuConfig.set(jailListMenuConfig);
    }

    public @NotNull JailListMenuSettings jailListMenuConfig() {
        return Optional.ofNullable(jailListMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("JailListMenuConfig is not loaded yet."));
    }

    public void setJailConfirmMenuConfig(@NotNull JailConfirmMenuSettings jailConfirmMenuConfig) {
        this.jailConfirmMenuConfig.set(jailConfirmMenuConfig);
    }

    public @NotNull JailConfirmMenuSettings jailConfirmMenuConfig() {
        return Optional.ofNullable(jailConfirmMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("JailConfirmMenuConfig is not loaded yet."));
    }

    public void setProcessingRoomListMenuConfig(@NotNull ProcessingRoomListMenuSettings processingRoomListMenuConfig) {
        this.processingRoomListMenuConfig.set(processingRoomListMenuConfig);
    }

    public @NotNull ProcessingRoomListMenuSettings processingRoomListMenuConfig() {
        return Optional.ofNullable(processingRoomListMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("ProcessingRoomListMenuConfig is not loaded yet."));
    }

    public void setProcessingRoomConfirmMenuConfig(@NotNull ProcessingRoomConfirmMenuSettings processingRoomConfirmMenuConfig) {
        this.processingRoomConfirmMenuConfig.set(processingRoomConfirmMenuConfig);
    }

    public @NotNull ProcessingRoomConfirmMenuSettings processingRoomConfirmMenuConfig() {
        return Optional.ofNullable(processingRoomConfirmMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("ProcessingRoomConfirmMenuConfig is not loaded yet."));
    }

    public void setJailSentenceMenuConfig(@NotNull JailSentenceMenuSettings jailSentenceMenuConfig) {
        this.jailSentenceMenuConfig.set(jailSentenceMenuConfig);
    }

    public @NotNull JailSentenceMenuSettings jailSentenceMenuConfig() {
        return Optional.ofNullable(jailSentenceMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("JailSentenceMenuConfig is not loaded yet."));
    }

    private final @NotNull AtomicReference<JailEntryMenuSettings> jailEntryMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<BailMenuSettings> bailMenuConfig = new AtomicReference<>();

    public void setBailMenuConfig(@NotNull BailMenuSettings bailMenuConfig) {
        this.bailMenuConfig.set(bailMenuConfig);
    }

    public @NotNull BailMenuSettings bailMenuConfig() {
        return Optional.ofNullable(bailMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("BailMenuConfig is not loaded yet."));
    }

    public void setJailEntryMenuConfig(@NotNull JailEntryMenuSettings jailEntryMenuConfig) {
        this.jailEntryMenuConfig.set(jailEntryMenuConfig);
    }

    public @NotNull JailEntryMenuSettings jailEntryMenuConfig() {
        return Optional.ofNullable(jailEntryMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("JailEntryMenuConfig is not loaded yet."));
    }

    private final @NotNull AtomicReference<SurrenderConfirmMenuSettings> surrenderConfirmMenuConfig = new AtomicReference<>();

    public void setSurrenderConfirmMenuConfig(@NotNull SurrenderConfirmMenuSettings surrenderConfirmMenuConfig) {
        this.surrenderConfirmMenuConfig.set(surrenderConfirmMenuConfig);
    }

    public @NotNull SurrenderConfirmMenuSettings surrenderConfirmMenuConfig() {
        return Optional.ofNullable(surrenderConfirmMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("SurrenderConfirmMenuConfig is not loaded yet."));
    }

    public void setJailHistoryMenuConfig(@NotNull JailHistoryMenuSettings jailHistoryMenuConfig) {
        this.jailHistoryMenuConfig.set(jailHistoryMenuConfig);
    }

    public @NotNull JailHistoryMenuSettings jailHistoryMenuConfig() {
        return Optional.ofNullable(jailHistoryMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("JailHistoryMenuConfig is not loaded yet."));
    }

    public boolean isFullyLoaded() {
        return jailListMenuConfig.get() != null &&
                jailConfirmMenuConfig.get() != null &&
                processingRoomListMenuConfig.get() != null &&
                processingRoomConfirmMenuConfig.get() != null &&
                jailSentenceMenuConfig.get() != null &&
                jailHistoryMenuConfig.get() != null &&
                jailEntryMenuConfig.get() != null &&
                bailMenuConfig.get() != null &&
                surrenderConfirmMenuConfig.get() != null;
    }
}