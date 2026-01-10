package net.democracycraft.homelandSecurity.internal.gameplay.tool.scanner;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.OwnedClue;
import net.democracycraft.homelandSecurity.api.gameplay.tool.scanner.InvestigationScanner;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.InvestigationScannerMainMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.tool.scanner.InvestigationScannerToolMainMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.BlockToolImp;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Optional;

public class InvestigationScannerImp extends BlockToolImp<Clue<?>, PlayerInteractEvent> implements InvestigationScanner {

    private final Dialog menu;

    private final InvestigationManager investigationManager;

    public InvestigationScannerImp(KeyedDescribable describable, Block block, InvestigationManager investigationManager) {
        super(describable, block);
        this.menu = DialogFactory.create(new InvestigationScannerToolMainMenu(this, InvestigationScannerMainMenuConfig.createTestConfig(), investigationManager));
        this.investigationManager = investigationManager;
    }


    @Override
    public Optional<Investigation<?, ?>> scanClue(Clue<?> clue) {
        return investigationManager.getInvestigationsByClue(clue).stream().findFirst();
    }

    @Override
    public @NotNull Dialog getMenu() {
        return menu;
    }

    @Override
    public Class<PlayerInteractEvent> getEventClass() {
        return PlayerInteractEvent.class;
    }

    @Override
    public void activate(Clue<?> parameter, Player player) {
        if(parameter instanceof OwnedClue<?> ownedClue){
            Collection<Investigation<?,?>> investigations = investigationManager.getInvestigationsByClue(ownedClue);

            if(!investigations.isEmpty()){
                player.sendMessage(parameter.getKeyedDescribable().describable().description());
            }
        }

    }
}
