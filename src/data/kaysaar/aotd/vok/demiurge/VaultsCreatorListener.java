package data.kaysaar.aotd.vok.demiurge;

import data.kaysaar.aotd.hod.api.PreviewScope;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import data.kaysaar.aotd.hod.api.CreatorListener;
import data.kaysaar.aotd.hod.api.CreatorTabs;
import data.kaysaar.aotd.hod.api.CustomOriginManager;
import data.kaysaar.aotd.hod.world.SystemPlan;
import data.kaysaar.aotd.vok.demiurge.blacksite.BlackSiteTab;
import data.kaysaar.aotd.vok.demiurge.research.PreviewResearch;
import data.kaysaar.aotd.vok.demiurge.research.TechnologiesTab;

import java.util.Map;
import java.util.Set;

public class VaultsCreatorListener implements CreatorListener {
    public static void register() {
        CreatorTabs.register("aotd_vok", TechnologiesTab.ID, TechnologiesTab::new);
        CreatorTabs.register("aotd_vok", BlackSiteTab.ID, BlackSiteTab::new);
        CreatorTabs.registerListener("aotd_vok", new VaultsCreatorListener());
        AwokenEngineersOriginHandler engineers = new AwokenEngineersOriginHandler();
        CustomOriginManager.getInstance().registerHandler(AwokenEngineersOriginHandler.ID, engineers);
        CreatorTabs.registerListener(AwokenEngineersOriginHandler.ID, engineers);
    }

    @Override
    public void afterSystemCreation(SystemPlan plan, StarSystemAPI system, FactionAPI faction) {
        TechnologiesTab.applyResearch(system, faction, plan.tabData.getOrDefault(TechnologiesTab.ID, Map.of()));
    }

    @Override
    public PreviewScope openPreview(SystemPlan plan) {
        return PreviewResearch.open(plan);
    }

    @Override
    public String industryRequirement(SystemPlan plan, String industryId) {
        return TechnologiesTab.missingIndustryResearch(plan, industryId);
    }

    @Override
    public void populateUpgradePaths() {
        TechnologiesTab.populateUpgradePaths();
    }

    @Override
    public void filterBlueprintShips(Set<String> ships) {
        PreviewResearch.excludeProjectShips(ships);
    }
}
