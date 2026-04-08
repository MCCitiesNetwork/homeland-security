package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class JailMenuConfigProvider {

    private @Nullable GeneratedJailListMenuConfig jailListMenuConfig;
    private @Nullable GeneratedJailConfirmMenuConfig jailConfirmMenuConfig;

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

    public boolean isFullyLoaded() {
        return jailListMenuConfig != null && jailConfirmMenuConfig != null;
    }
}
