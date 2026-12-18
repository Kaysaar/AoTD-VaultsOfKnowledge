package data.kaysaar.aotd.vok.demiurge.research;

import data.kaysaar.aotd.hod.api.PreviewScope;
import data.kaysaar.aotd.hod.ui.creator.FactionCreatorDialog;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.ModPlugin;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import data.kaysaar.aotd.hod.api.CreatorTab;
import data.kaysaar.aotd.hod.world.SystemPlan;
import data.kaysaar.aotd.vok.campaign.econ.listeners.AoTDListenerUtilis;
import data.kaysaar.aotd.vok.plugins.AoTDVokModPlugin;
import data.kaysaar.aotd.vok.scripts.research.AoTDFactionResearchManager;
import data.kaysaar.aotd.vok.scripts.research.AoTDMainResearchManager;
import data.kaysaar.aotd.vok.scripts.research.models.ResearchOption;
import data.kaysaar.aotd.vok.scripts.research.models.ResearchOptionSpec;
import data.kaysaar.aotd.vok.scripts.research.models.ResearchRewardType;

import java.util.Set;
import java.util.Map;

public class TechnologiesTab implements CreatorTab {
    public static final String ID = "aotd_hod_technologies";
    private static final Map<String, ResearchOptionSpec> specs = AoTDMainResearchManager.getSpecsFromFiles();

    private PreviewScope restore;
    private Runnable clearPreviewFleet;
    private CreatorResearchTree tree;

    public static void populateUpgradePaths() {
        for (ModPlugin plugin : Global.getSettings().getModManager().getEnabledModPlugins()) {
            if (plugin instanceof AoTDVokModPlugin vok) {
                vok.populatePaths();
                return;
            }
        }
    }

    public static boolean isResearched(SystemPlan plan, String id) {
        ResearchOptionSpec spec = specs.get(id);
        return spec != null && (spec.isResearched() || plan.tabData.getOrDefault(ID, Map.of()).containsKey(id));
    }

    public static String missingIndustryResearch(SystemPlan plan, String industryId) {
        String missing = null;
        for (ResearchOptionSpec spec : specs.values()) {
            if (spec.getRewards().get(industryId) != ResearchRewardType.INDUSTRY) continue;
            if (isResearched(plan, spec.getId())) return null;
            missing = missing == null ? spec.getName() : missing + " or " + spec.getName();
        }
        return missing == null ? null : "Requires research: " + missing + ".";
    }

    @Override
    public void collectRequiredMods(SystemPlan plan, Map<String, String> data, Set<String> required) {
        for (String id : data.keySet()) {
            ResearchOptionSpec spec = specs.get(id);
            if (spec != null) required.add(spec.getModId());
        }
    }

    @Override
    public int getOrder() {
        return 10;
    }

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public String getTitle() {
        return "Technologies";
    }

    @Override
    public void show(CustomPanelAPI panel, SystemPlan plan, Map<String, String> data, FactionCreatorDialog creator) {
        restore = PreviewResearch.openTree(plan);
        var sector = Global.getSector();
        if (sector.getPlayerFleet() == null) {
            var fleet = Global.getFactory().createEmptyFleet(Factions.PLAYER, "", false);
            clearPreviewFleet = () -> {
                if (sector.getPlayerFleet() == fleet) sector.setPlayerFleet(null);
            };
            sector.setPlayerFleet(fleet);
        }
        AoTDMainResearchManager research = AoTDMainResearchManager.getInstance();
        tree = new CreatorResearchTree(panel.getWidth(), panel.getHeight(), research.getManagerForPlayer(), data);
        panel.addComponent(tree.getMainPanel()).inTL(0f, 0f);
    }

    @Override
    public String getActionTitle() {
        return "Research All";
    }

    @Override
    public void performAction() {
        if (tree != null) tree.researchAll();
    }

    @Override
    public void close() {
        try {
            if (tree != null) tree.getZoomPanel().clearUI();
        } finally {
            tree = null;
            if (clearPreviewFleet != null) clearPreviewFleet.run();
            clearPreviewFleet = null;
            if (restore != null) restore.close();
            restore = null;
        }
    }

    @Override
    public String validate(SystemPlan plan, Map<String, String> data) {
        for (String id : data.keySet()) {
            ResearchOptionSpec spec = specs.get(id);
            if (spec == null) return "Unknown technology " + id;
            for (String required : spec.getReqTechsToResearchFirst()) {
                if (!isResearched(plan, required)) return spec.getName() + " requires " + (specs.containsKey(required) ? specs.get(required).getName() : required) + ".";
            }
        }
        return null;
    }

    public static void applyResearch(StarSystemAPI system, FactionAPI faction, Map<String, String> data) {
        if (data.isEmpty()) return;
        AoTDFactionResearchManager manager = AoTDMainResearchManager.getInstance().getSpecificFactionManager(faction);
        for (String id : data.keySet()) {
            ResearchOption option = manager.getResearchOptionFromRepo(id);
            if (!option.isResearched()) {
                option.setResearched(true);
                AoTDListenerUtilis.finishedResearch(id, faction);
            }
        }
    }
}
