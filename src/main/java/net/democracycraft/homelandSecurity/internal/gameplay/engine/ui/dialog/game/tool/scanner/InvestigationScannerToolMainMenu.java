package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.tool.scanner;

import io.papermc.paper.registry.data.dialog.ActionButton;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.api.HomelandSecurityApi;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.api.gameplay.tool.scanner.InvestigationScanner;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.InvestigationScannerMainMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.ItemClueScannerMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.tool.ToolMenu;
import net.democracycraft.homelandSecurity.internal.util.namespace.HomelandSecurityNamespacedKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.*;

@Dialog
public class InvestigationScannerToolMainMenu extends ToolMenu<InvestigationScanner, InvestigationScannerMainMenuConfig> {

    private final InvestigationManager investigationManager;

    public InvestigationScannerToolMainMenu(
            InvestigationScanner tool,
            InvestigationScannerMainMenuConfig config,
            InvestigationManager investigationManager
    ) {
        super(tool, config);
        this.investigationManager = investigationManager;
    }

    @DialogButton(id = "open_available_clues_menu", order = 1)
    ActionButton.Builder openAvailableCluesMenuButton() {
        return ActionButton.builder(
                config.openAvailableCluesMenuButtonText()
        ).width(config.openAvailableCluesMenuButtonWidth());
    }

    @DialogButtonHandler(buttonId = "open_available_clues_menu")
    void onOpenAvailableCluesMenuButtonClicked(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        ItemStack[] items = player.getInventory().getContents();
        Collection<Clue<?>> foundClues = new ArrayList<>();

        NamespacedKey clueKey = HomelandSecurityNamespacedKey.CLUE.getKey();
        NamespacedKey investigationKey = HomelandSecurityNamespacedKey.INVESTIGATION.getKey();

        findClues(items, clueKey, investigationKey, foundClues);

        if (foundClues.isEmpty()) {
            player.sendMessage(Component.text("No clues on you").color(NamedTextColor.RED));
            return;
        }

        List<ItemClue> itemClues = foundClues.stream()
                .filter(ItemClue.class::isInstance)
                .map(ItemClue.class::cast)
                .toList();

        if (itemClues.isEmpty()) {
            player.sendMessage(Component.text("No item clues on you").color(NamedTextColor.RED));
            return;
        }

        ItemClue firstClue = itemClues.getFirst();

        io.papermc.paper.dialog.Dialog clueDialog = DialogFactory.create(

                new ItemClueScannerMenu(
                        firstClue,
                        new ItemClueScannerMenuConfig(
                                HomelandSecurityApi.getInstance().getItemClueScannerMenuConfig(),
                                Map.of("%clue_name%", PlainTextComponentSerializer.plainText().serialize(firstClue.getKeyedDescribable().getName()),
                                "%clue_description%", PlainTextComponentSerializer.plainText().serialize(firstClue.getKeyedDescribable().getDescription())
                                )
                        ),
                        itemClues.iterator(),
                        tool)
        );

        if (clueDialog != null) {
            player.showDialog(clueDialog);
        }
    }

    private void findClues(ItemStack @NotNull [] items, NamespacedKey clueKey, NamespacedKey investigationKey, Collection<Clue<?>> foundClues) {
        for (ItemStack item : items) {
            if (item == null || item.getType().isAir()) continue;

            if (!item.hasItemMeta()) continue;

            var pdc = item.getItemMeta().getPersistentDataContainer();
            if (!pdc.has(clueKey, PersistentDataType.STRING)) continue;

            String stringClueUniqueIdentifier = pdc.get(clueKey, PersistentDataType.STRING);
            String stringInvestigationUniqueIdentifier = pdc.get(investigationKey, PersistentDataType.STRING);
            if (stringClueUniqueIdentifier == null || stringInvestigationUniqueIdentifier == null) continue;

            try {
                UUID investigationId = UUID.fromString(stringInvestigationUniqueIdentifier);

                UUID clueId = UUID.fromString(stringClueUniqueIdentifier);


                Investigation<?,?> investigation = investigationManager.getInvestigation(investigationId);

                if (investigation != null) {
                    Clue<?> clue = investigation.getClueManager().getClue(clueId);
                    if (clue == null) continue;
                    foundClues.add(clue);

                }
            } catch (IllegalArgumentException ignored) {
            }
        }
    }


}
