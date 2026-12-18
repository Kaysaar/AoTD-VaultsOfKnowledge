package data.kaysaar.aotd.vok.timeline;

import com.fs.starfarer.api.Global;
import data.kaysaar.aotd.tot.stablestructures.AoTDStableStructureSpecManager;
import data.scripts.timeline.TimelineScope;
import data.scripts.timeline.TimelineEventManager;
import data.kaysaar.aotd.vok.Ids.AoTDMemFlags;
import data.kaysaar.aotd.vok.scripts.research.AoTDMainResearchManager;
import data.kaysaar.aotd.vok.scripts.research.models.ResearchOptionSpec;
import data.kaysaar.aotd.vok.scripts.specialprojects.BlackSiteProjectManager;
import data.kaysaar.aotd.vok.scripts.specialprojects.SpecialProjectSpecManager;
import data.kaysaar.aotd.vok.timeline.military.LockheedDomainEvent;
import data.kaysaar.aotd.vok.timeline.military.OrbitalFleetworkEvent;
import data.kaysaar.aotd.vok.timeline.military.TierFourStationHighTechEvent;
import data.kaysaar.aotd.vok.timeline.military.TierFourStationLowTechEvent;
import data.kaysaar.aotd.vok.timeline.prosperity.DadelousArrayEvent;
import data.kaysaar.aotd.vok.timeline.prosperity.GardensOfElysiumEvent;
import data.kaysaar.aotd.vok.timeline.prosperity.MiningMegaplexEvent;
import data.kaysaar.aotd.vok.timeline.prosperity.ResortCenterWorld;
import data.kaysaar.aotd.vok.timeline.research.JanusDeviceEvent;
import data.kaysaar.aotd.vok.timeline.research.MacroIndustrialComplexResearch;
import data.kaysaar.aotd.vok.timeline.research.ResearchFacilityEvent;
import data.kaysaar.aotd.vok.timeline.research.StreamlinedProductionResearch;
import data.kaysaar.aotd.vok.timeline.templates.FirstSystemStructureEvent;
import data.kaysaar.aotd.vok.timeline.templates.MegastructureMilestone;
import data.kaysaar.aotd.vok.timeline.templates.SpecialProjectCompletionEvent;
import data.kaysaar.aotd.vok.timeline.templates.ResearchedTechnologyEvent;
import data.kaysaar.aotd.vok.timeline.unique.BifrostNetworkEstablished;
import data.kaysaar.aotd.vok.timeline.unique.FirstGrandWonderEvent;
import data.kaysaar.aotd.vok.timeline.unique.HyperdimensionalProcessorEvent;
import data.listeners.timeline.MiscEventListener;
import data.listeners.timeline.models.FirstIndustryListener;
import data.listeners.timeline.models.HistoryEventListener;
import data.memory.AoTDSopMemFlags;
import data.scripts.models.BaseFactionTimelineEvent;
import data.scripts.timelineevents.templates.FirstIndustryEvent;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class VaultsTimelineEvents {
    private static final String MOD_ID = "aotd_vok";

    private static final Set<String> customResearch = new HashSet<>();

    public static void registerHistory() {
        TimelineEventManager manager = TimelineEventManager.getInstance();
        manager.registerEvent(MOD_ID, TimelineScope.SYSTEM, VaultsTimelineEvents::addSystemListeners);
        manager.registerEvent(MOD_ID, TimelineScope.COLONY, () -> new MiscEventListener(AoTDSopMemFlags.FIRST_ITEM, new HyperdimensionalProcessorEvent()));
        registerResearchEvent(MOD_ID, StreamlinedProductionResearch::new);
        registerResearchEvent(MOD_ID, MacroIndustrialComplexResearch::new);
        registerResearchEvent(MOD_ID, JanusDeviceEvent::new);
        for (ResearchOptionSpec spec : AoTDMainResearchManager.getSpecsFromFiles().values()) {
            if (!spec.recordResearchDate) continue;
            String id = spec.getId();
            String name = spec.getName();
            String modId = spec.getModId().isBlank() ? MOD_ID : spec.getModId();
            manager.registerEvent(modId, TimelineScope.SYSTEM, (campaign, add) -> {
                if (!customResearch.contains(id)) {
                    add.accept(new MiscEventListener(AoTDMemFlags.RESEARCH_TECH_EVENT, new ResearchedTechnologyEvent(id, name)));
                }
            });
        }
        manager.registerEvent(MOD_ID, TimelineScope.COLONY, (campaign, add) -> {
            for (FirstIndustryEvent event : customIndustryEvents()) add.accept(new FirstIndustryListener(AoTDSopMemFlags.FIRST_INDUSTRY, event));
        });
        for (MegastructureMilestone milestone : MegastructureMilestone.values()) milestone.register(MOD_ID);
    }

    private static List<FirstIndustryEvent> customIndustryEvents() {
        return List.of(new LockheedDomainEvent(null), new OrbitalFleetworkEvent(null),
                new TierFourStationLowTechEvent(null), new TierFourStationHighTechEvent(null),
                new DadelousArrayEvent(null), new GardensOfElysiumEvent(null), new FirstGrandWonderEvent("aotd_persean_university"),
                new FirstGrandWonderEvent("aotd_charon_ferry"), new ResortCenterWorld(null), new MiningMegaplexEvent(null),
                new ResearchFacilityEvent(null));
    }

    public static void registerResearchEvent(String modId, Supplier<? extends ResearchedTechnologyEvent> factory) {
        String id = factory.get().getTechnologyId();
        if (customResearch.contains(id)) throw new IllegalArgumentException("Duplicate research timeline event for " + id);
        TimelineEventManager.getInstance().registerEvent(modId, TimelineScope.SYSTEM,
                () -> new MiscEventListener(AoTDMemFlags.RESEARCH_TECH_EVENT, factory.get()));
        customResearch.add(id);
    }

    public static Map<String, BaseFactionTimelineEvent> systemHistory(String name) {
        return TimelineEventManager.getInstance().getHistory(MOD_ID, TimelineScope.SYSTEM, name);
    }

    private static void addSystemListeners(boolean campaign, Consumer<HistoryEventListener> add) {
        for (String id : AoTDStableStructureSpecManager.getSpecsList().keySet()) {
            var spec = Global.getSettings().getCustomEntitySpec(id);
            if (spec != null && spec.getTags().contains(FirstSystemStructureEvent.RECORD_BUILD_DATE)) {
                add.accept(new MiscEventListener(new FirstSystemStructureEvent(id)));
            }
        }
        List<String> projects = campaign
                ? BlackSiteProjectManager.getInstance().getProjects().values().stream().map(project -> project.getProjectSpec().getId()).toList()
                : SpecialProjectSpecManager.getSpecs().values().stream().map(spec -> spec.getId()).toList();
        for (String id : projects) {
            add.accept(new MiscEventListener(AoTDMemFlags.RESEARCH_PROJECT_EVENT, new SpecialProjectCompletionEvent(id)));
        }
        BifrostNetworkEstablished bridge = campaign ? new BifrostNetworkEstablished() : BifrostNetworkEstablished.forHistory();
        if (bridge != null) add.accept(new MiscEventListener(AoTDMemFlags.MEGASTRUCTURE_FLAG_DISCOVERY, bridge));
    }
}
