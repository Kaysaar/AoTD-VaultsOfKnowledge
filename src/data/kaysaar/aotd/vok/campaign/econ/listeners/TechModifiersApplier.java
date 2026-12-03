package data.kaysaar.aotd.vok.campaign.econ.listeners;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.listeners.EconomyTickListener;
import com.fs.starfarer.api.campaign.listeners.PlayerColonizationListener;
import data.kaysaar.aotd.vok.Ids.AoTDTechIds;
import data.kaysaar.aotd.vok.campaign.econ.conditions.GPModifiers;
import data.kaysaar.aotd.vok.campaign.econ.conditions.TechnologyBonusesApplier;
import data.kaysaar.aotd.vok.campaign.econ.conditions.ResearchedUpkeepModifier;
import data.kaysaar.aotd.vok.scripts.research.AoTDMainResearchManager;

public class TechModifiersApplier implements PlayerColonizationListener, EconomyTickListener {
    private String colonizedMarketId;

    public static void applyResourceConditionToAllMarkets() {
        for (MarketAPI m : Global.getSector().getEconomy().getMarketsCopy()) {
            if(!m.isInEconomy())continue;
            if(AoTDMainResearchManager.getInstance().isAvailableForThisMarket(AoTDTechIds.DOMAIN_TYPE_MODEL_STANDARDIZATION,m)){
                ResearchedUpkeepModifier.applyRessourceCond(m);
            }
            TechnologyBonusesApplier.applyRessourceCond(m);
            if(AoTDMainResearchManager.getInstance().isAvailableForThisMarket(AoTDTechIds.SOPHISTICATED_ELECTRONIC_SYSTEMS,m)){
                GPModifiers.applyRessourceCond(m);
            }
        }
    }

    @Override
    public void reportPlayerColonizedPlanet(PlanetAPI planetAPI) {
        MarketAPI m = planetAPI.getMarket();
        colonizedMarketId = m.getId();
        AoTDMainResearchManager.getInstance().logPlayerResearch("colony founded market=" + m.getId() + " faction=" + m.getFactionId());
        if (AoTDMainResearchManager.getInstance().isAvailableForThisMarket(AoTDTechIds.DOMAIN_TYPE_MODEL_STANDARDIZATION, m)) {
            ResearchedUpkeepModifier.applyRessourceCond(m);
        }
        if (AoTDMainResearchManager.getInstance().isAvailableForThisMarket(AoTDTechIds.SOPHISTICATED_ELECTRONIC_SYSTEMS, m)) {
            GPModifiers.applyRessourceCond(m);

        }
        TechnologyBonusesApplier.applyRessourceCond(m);
    }

    @Override
    public void reportPlayerAbandonedColony(MarketAPI marketAPI) {

    }

    @Override
    public void reportEconomyTick(int i) {
        applyResourceConditionToAllMarkets();
        if (colonizedMarketId != null) {
            AoTDMainResearchManager.getInstance().logPlayerResearch("first economy tick after colony market=" + colonizedMarketId);
            colonizedMarketId = null;
        }
    }

    @Override
    public void reportEconomyMonthEnd() {

    }
}
