package net.democracycraft.homelandSecurity.internal.data.config;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

/**
 * What {@code /hs reload} does, shared with the Reload button on Admin Tools: re-read every config,
 * rebuild the tools from it, load the jail history, and reload the scanner locations.
 */
public final class PluginReload {

    /**
     * What a reload did.
     *
     * @param toolsReloaded    whether the tools were rebuilt; they are left alone while the
     *                         investigation manager is not ready
     * @param clues            how many tools are registered after the rebuild, or 0 when left alone
     * @param scannersReloaded completes once the scanner locations are read again
     */
    public record Outcome(boolean toolsReloaded, int clues, @NotNull CompletableFuture<Void> scannersReloaded) {
    }

    private PluginReload() {
    }

    /**
     * Reloads. Completes on the main thread once the configs, the tools and the jail history are
     * done; the scanner locations follow on {@link Outcome#scannersReloaded()}. Completes
     * exceptionally when any of those steps fails.
     */
    public static @NotNull CompletableFuture<Outcome> run(@NotNull HomelandSecurity plugin) {
        CompletableFuture<Outcome> done = new CompletableFuture<>();
        plugin.reloadHomelandSecurity()
                .thenRun(() -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    try {
                        done.complete(afterConfigs(plugin));
                    } catch (RuntimeException failure) {
                        done.completeExceptionally(failure);
                    }
                }))
                .exceptionally(failure -> {
                    done.completeExceptionally(failure);
                    return null;
                });
        return done;
    }

    private static @NotNull Outcome afterConfigs(@NotNull HomelandSecurity plugin) {
        // Tools are rebuilt from the configs that just loaded, so only once the investigation
        // manager they belong to is up.
        boolean toolsReloaded = plugin.isInvestigationManagerReady();
        int clues = 0;
        if (toolsReloaded) {
            plugin.reloadTools();
            clues = plugin.getToolRegistry().getAllTools().size();
        }

        plugin.getJailingManager().load();

        return new Outcome(toolsReloaded, clues, plugin.getInvestigationScannerLocations().reloadAsync());
    }
}
