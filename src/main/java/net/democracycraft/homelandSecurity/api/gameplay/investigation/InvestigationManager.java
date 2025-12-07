package net.democracycraft.homelandSecurity.api.gameplay.investigation;

import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;

public interface InvestigationManager {

    Investigation registerInvestigation(Investigation investigation);

    Investigation removeInvestigation(Investigation investigation);

    Investigation getInvestigationByCorpse(Corpse corpse);

}
