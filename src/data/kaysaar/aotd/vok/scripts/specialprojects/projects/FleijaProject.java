package data.kaysaar.aotd.vok.scripts.specialprojects.projects;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import data.kaysaar.aotd.vok.Ids.AoTDTechIds;
import data.kaysaar.aotd.vok.scripts.research.AoTDMainResearchManager;
import data.kaysaar.aotd.vok.scripts.specialprojects.models.AoTDSpecialProject;
import data.kaysaar.aotd.vok.scripts.specialprojects.models.ProjectReward;

public class FleijaProject extends AoTDSpecialProject {
    String deliveryLocation;

    @Override
    public void createRewardSection(TooltipMakerAPI tooltip, float width) {
        tooltip.addPara("Gain one FLEIJA missile launcher.", Misc.getPositiveHighlightColor(), 5f);
    }

    @Override
    public void createRewardSectionForInfo(TooltipMakerAPI tooltip, float width) {
        createRewardSection(tooltip, width);
        tooltip.addPara("The launcher was delivered to " + deliveryLocation + ".", 5f);
    }

    @Override
    public boolean checkIfProjectShouldUnlock() {
        return AoTDMainResearchManager.getInstance().isResearchedForPlayer(AoTDTechIds.CORE_DIRECTIVE_ENGINEERING);
    }

    @Override
    public Object grantReward() {
        MarketAPI gatheringPoint = Global.getSector().getPlayerFaction().getProduction().getGatheringPoint();
        if (gatheringPoint == null || !gatheringPoint.hasSubmarket(Submarkets.SUBMARKET_STORAGE)) {
            gatheringPoint = Misc.getPlayerMarkets(true).stream().filter(market -> market.hasSubmarket(Submarkets.SUBMARKET_STORAGE)).findFirst().orElse(null);
        }
        CargoAPI cargo;
        if (gatheringPoint != null) {
            cargo = gatheringPoint.getSubmarket(Submarkets.SUBMARKET_STORAGE).getCargo();
            deliveryLocation = "local storage at " + gatheringPoint.getName();
        } else {
            cargo = Global.getSector().getPlayerFleet().getCargo();
            deliveryLocation = "your fleet";
        }
        ProjectReward reward = getProjectSpec().getRewards().get(0);
        cargo.addWeapons(reward.id, reward.amount);
        return Global.getSettings().getWeaponSpec(reward.id);
    }
}
