package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Provider for investigation menu configurations.
 * Holds all loaded investigation menu configs and provides access to them.
 */
public class InvestigationMenuConfigProvider {

    private final HomelandSecurity plugin;

    private @Nullable GeneratedInvestigationListMenuConfig investigationListMenuConfig;
    private @Nullable GeneratedInvestigationDetailMenuConfig investigationDetailMenuConfig;
    private @Nullable GeneratedInvestigationClueListMenuConfig investigationClueListMenuConfig;
    private @Nullable GeneratedInvestigationSuspectListMenuConfig investigationSuspectListMenuConfig;

    public InvestigationMenuConfigProvider(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    public void setInvestigationListMenuConfig(@NotNull GeneratedInvestigationListMenuConfig config) {
        this.investigationListMenuConfig = config;
    }

    public void setInvestigationDetailMenuConfig(@NotNull GeneratedInvestigationDetailMenuConfig config) {
        this.investigationDetailMenuConfig = config;
    }

    public void setInvestigationClueListMenuConfig(@NotNull GeneratedInvestigationClueListMenuConfig config) {
        this.investigationClueListMenuConfig = config;
    }

    public void setInvestigationSuspectListMenuConfig(@NotNull GeneratedInvestigationSuspectListMenuConfig config) {
        this.investigationSuspectListMenuConfig = config;
    }

    public @NotNull GeneratedInvestigationListMenuConfig getInvestigationListMenuConfig() {
        if (investigationListMenuConfig == null) {
            throw new IllegalStateException("InvestigationListMenuConfig is not loaded yet.");
        }
        return investigationListMenuConfig;
    }

    public @NotNull GeneratedInvestigationDetailMenuConfig getInvestigationDetailMenuConfig() {
        if (investigationDetailMenuConfig == null) {
            throw new IllegalStateException("InvestigationDetailMenuConfig is not loaded yet.");
        }
        return investigationDetailMenuConfig;
    }

    public @NotNull GeneratedInvestigationClueListMenuConfig getInvestigationClueListMenuConfig() {
        if (investigationClueListMenuConfig == null) {
            throw new IllegalStateException("InvestigationClueListMenuConfig is not loaded yet.");
        }
        return investigationClueListMenuConfig;
    }

    public @NotNull GeneratedInvestigationSuspectListMenuConfig getInvestigationSuspectListMenuConfig() {
        if (investigationSuspectListMenuConfig == null) {
            throw new IllegalStateException("InvestigationSuspectListMenuConfig is not loaded yet.");
        }
        return investigationSuspectListMenuConfig;
    }

    public boolean isFullyLoaded() {
        return investigationListMenuConfig != null
                && investigationDetailMenuConfig != null
                && investigationClueListMenuConfig != null
                && investigationSuspectListMenuConfig != null;
    }
}

