package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.CorpseKeyedDescribables;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableAdapter;
import net.democracycraft.homelandSecurity.api.gameplay.tool.scanner.InvestigationScanner;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.scanner.InvestigationScannerImp;
import net.democracycraft.homelandSecurity.internal.util.DescribableImp;
import net.democracycraft.homelandSecurity.internal.util.KeyedDescribableImp;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Responsible for the temporary debug chat hook that applies brushable adapters.
 */
public class BrushableDebugChatListener implements Listener {

    private final  HomelandSecurity plugin;

    public BrushableDebugChatListener(HomelandSecurity plugin){

        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerChat(@NotNull AsyncChatEvent event) {
        HomelandSecurity plugin = HomelandSecurity.getInstance();


        new BukkitRunnable() {
            @Override
            public void run() {
                Player player = event.getPlayer();

                InvestigationManager investigationManager = plugin.getInvestigationManager();


                InvestigationScanner scanner = new InvestigationScannerImp(
                        new KeyedDescribableImp(
                                new NamespacedKey(plugin, "scanner"),
                                new DescribableImp(Component.text("Debug Scanner"),
                                        Component.text("A scanner for debugging purposes.")
                                )
                        ),
                        player.getLocation().getBlock(),
                        investigationManager
                        );

                String msg = PlainTextComponentSerializer.plainText().serialize(event.message());

                if (msg.contains("hideItem")){
                    setBrushable(player, plugin);
                }

                if (msg.contains("scannerTest")){
                    Optional<Investigation<?,?>> firstInvestigationOptional = investigationManager.getInvestigations().stream().findFirst();
                    if(firstInvestigationOptional.isPresent()){
                        Investigation<?,?> investigation = firstInvestigationOptional.get();
                        for(ItemClue clue :  investigation.getClueManager().getCluesByType(ItemClue.class)){
                            if(clue != null){
                                player.getInventory().addItem(clue.getItem());
                            }
                        }

                        player.showDialog(scanner.getMenu());
                    }
                }

            }
        }.runTask(plugin);
    }

    private static void setBrushable(Player player, HomelandSecurity plugin) {
        Location location = player.getLocation();
        PacketBrushableAdapter adapter = PacketBrushableAdapter.from(
                player.getWorld().getHighestBlockAt(location).getLocation(),
                player.getInventory().getItemInMainHand()
        );

        adapter.apply();
        plugin.getPacketBrushableManager().register(adapter);
        player.sendMessage("Adapter applied!");
    }
}

