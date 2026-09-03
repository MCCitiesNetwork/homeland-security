package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import net.democracycraft.democracyLib.api.service.mojang.MojangService;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.MurderInvestigationMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Opens the screen for one investigation.
 * <p>
 * Getting there means resolving the victim's name through Mojang first, because the case screen
 * names them throughout and a menu built before the answer arrives says "Unknown" permanently.
 * That dance was written out separately everywhere a case could be opened from - the command and
 * the list - and each copy had to remember the fallback path and the main-thread hop. One copy,
 * so the next place that opens a case inherits both.
 */
public final class InvestigationScreens {

    private InvestigationScreens() {
    }

    /**
     * Opens a case on top of whatever the player is looking at, so Back returns there.
     *
     * @param asRoot true to start a fresh trail instead, for a command that opens the case directly
     */
    public static void open(
            @NotNull Player player,
            @NotNull HomelandSecurity plugin,
            @NotNull Investigation<?, ?> investigation,
            boolean asRoot) {
        if (!(investigation instanceof MurderInvestigation murder)) {
            return;
        }

        MojangService<HomelandSecurity> mojangService = plugin.getMojangService();
        UUID victimUuid = murder.getVictim().getUniqueIdentifier();

        mojangService.getName(victimUuid).thenAccept(victimName ->
                plugin.getServer().getScheduler().runTask(plugin, () ->
                        show(player, plugin, murder, PlayerNames.displayName(victimUuid, victimName), asRoot)))
                .exceptionally(failedLookup -> {
                    StyledLog.warn(plugin.getComponentLogger(), "Investigations",
                            "Failed to resolve victim name for " + victimUuid + ": " + failedLookup.getMessage());

                    plugin.getServer().getScheduler().runTask(plugin, () ->
                            show(player, plugin, murder, PlayerNames.displayName(victimUuid), asRoot));
                    return null;
                });
    }

    private static void show(
            @NotNull Player player,
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull String victimName,
            boolean asRoot) {
        // The investigation builds the placeholder set already, including %investigation_id%, which
        // the menu needs and a hand-built map here kept omitting.
        Map<String, String> placeholders = new HashMap<>(investigation.getPlaceholders());
        placeholders.put("%investigation_title%",
                PlainTextComponentSerializer.plainText().serialize(investigation.getTitle()));
        placeholders.put("%victim_name%", victimName);

        MurderInvestigationMenu menu = new MurderInvestigationMenu(
                plugin,
                investigation,
                new MurderInvestigationMenuConfig(
                        plugin.getInvestigationMenuConfigProvider().getMurderInvestigationDetailMenuConfig(),
                        placeholders),
                plugin.getInvestigationManager(),
                victimName,
                player);

        if (asRoot) {
            MenuNavigator.openRoot(player, menu);
        } else {
            MenuNavigator.open(player, menu);
        }
    }
}
