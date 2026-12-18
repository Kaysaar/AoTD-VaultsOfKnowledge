package data.kaysaar.aotd.vok.demiurge.research;

import data.kaysaar.aotd.hod.api.PreviewScope;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import data.kaysaar.aotd.hod.market.ColonyPreview;
import data.kaysaar.aotd.hod.world.SystemPlan;
import data.kaysaar.aotd.vok.scripts.research.AoTDFactionResearchManager;
import data.kaysaar.aotd.vok.scripts.research.AoTDMainResearchManager;
import data.kaysaar.aotd.vok.scripts.specialprojects.BlackSiteProjectManager;
import data.kaysaar.aotd.vok.scripts.specialprojects.SpecialProjectSpecManager;

import data.kaysaar.aotd.vok.scripts.specialprojects.models.ProjectReward;

import java.util.ArrayList;
import java.util.Map;
import java.util.Set;

public class PreviewResearch extends AoTDMainResearchManager {
    private final AoTDMainResearchManager previous;
    private final SystemPlan plan;

    private PreviewResearch(AoTDMainResearchManager previous, SystemPlan plan) {
        this.previous = previous;
        this.plan = plan;
        if (previous == null) {
            for (FactionAPI faction : Global.getSector().getAllFactions()) {
                if ((faction.isPlayerFaction() || faction.isShowInIntelTab()) && !Factions.PIRATES.equals(faction.getId())) {
                    factionResearchManagers.add(new AoTDFactionResearchManager(faction, new ArrayList<>()));
                }
            }
        }
        updateResearchOptionsFromSpec();
        if (previous != null) factionResearchManagers.addAll(previous.getFactionResearchManagers());
    }

    public static void excludeProjectShips(Set<String> ships) {
        if (SpecialProjectSpecManager.getSpecs().isEmpty()) SpecialProjectSpecManager.reLoad();
        ships.removeIf(id -> !BlackSiteProjectManager.getProjectMatchingRewardThroughSpec(ProjectReward.ProjectRewardType.SHIP, id).isEmpty());
    }

    public static PreviewScope openTree(SystemPlan plan) {
        PreviewResearch preview = new PreviewResearch(null, plan);
        preview.updateModIdRepo();
        for (var option : preview.getManagerForPlayer().getResearchRepoOfFaction()) {
            option.isResearched = TechnologiesTab.isResearched(plan, option.Id);
            option.metOtherReq = true;
            option.havePaidForResearch = true;
        }
        Map<String, Object> data = Global.getSector().getPersistentData();
        boolean hadProjects = data.containsKey(BlackSiteProjectManager.memflag);
        Object previous = data.put(managerMemo, preview);
        return () -> {
            if (!hadProjects) data.remove(BlackSiteProjectManager.memflag);
            if (previous == null) data.remove(managerMemo, preview);
            else data.replace(managerMemo, preview, previous);
        };
    }

    public static PreviewScope open() {
        return open(null);
    }

    public static PreviewScope open(SystemPlan plan) {
        Map<String, Object> data = Global.getSector().getPersistentData();
        AoTDMainResearchManager previous = loadData();
        if (previous instanceof PreviewResearch active && (plan == null || plan == active.plan)) return () -> {};
        PreviewResearch preview = new PreviewResearch(previous, plan);
        if (SpecialProjectSpecManager.getSpecs().isEmpty()) SpecialProjectSpecManager.reLoad();
        Object previousProjects = data.remove(BlackSiteProjectManager.memflag);
        data.put(managerMemo, preview);
        return () -> {
            if (previousProjects == null) data.remove(BlackSiteProjectManager.memflag);
            else data.put(BlackSiteProjectManager.memflag, previousProjects);
            if (previous == null) data.remove(managerMemo, preview);
            else data.replace(managerMemo, preview, previous);
        };
    }

    @Override
    public boolean isAvailableForFaction(String id, FactionAPI faction) {
        if (plan != null && faction != null && faction.isPlayerFaction()) return TechnologiesTab.isResearched(plan, id);
        return super.isAvailableForFaction(id, faction);
    }

    @Override
    public boolean isAvailableForThisMarket(String id, MarketAPI market) {
        if (market instanceof ColonyPreview preview) return TechnologiesTab.isResearched(preview.getPlan(), id);
        return previous == null ? super.isAvailableForThisMarket(id, market) : previous.isAvailableForThisMarket(id, market);
    }
}
