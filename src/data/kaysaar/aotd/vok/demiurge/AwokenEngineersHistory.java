package data.kaysaar.aotd.vok.demiurge;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.impl.campaign.ids.Conditions;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import data.demiurge.history.FactionHistory;
import data.demiurge.history.HistoryCatalog;
import data.kaysaar.aotd.hod.world.SystemPlan;
import data.kaysaar.aotd.vok.demiurge.research.TechnologiesTab;
import data.kaysaar.aotd.vok.timeline.VaultsTimelineEvents;
import data.kaysaar.aotd.vok.timeline.templates.MegastructureClaimEvent;
import data.kaysaar.aotd.vok.timeline.templates.ResearchedTechnologyEvent;
import data.scripts.managers.AoTDFactionManager;
import data.scripts.models.BaseCustomTimelineEvent;
import data.scripts.models.CycleTimelineEvents;
import data.scripts.models.TimelineEventType;
import data.scripts.timelineevents.research_explo.MildConditionEvent;
import data.scripts.timelineevents.special.FirstColonyEstablishment;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Map;

public class AwokenEngineersHistory extends BaseCustomTimelineEvent {
    public AwokenEngineersHistory(String id, String title, String note, String artwork, String log) {
        super(id, title, note, Global.getSettings().getSpriteName("illustrations", artwork), TimelineEventType.UNIQUE, log);
    }

    public static void recordMilestones(SystemPlan plan, StarSystemAPI system) {
        for (PlanetAPI planet : system.getPlanets()) {
            if (planet.getMarket() == null || !planet.getMarket().isPlayerOwned()) continue;
            HistoryCatalog.colony(planet.getId(), planet.getName()).forEach((key, event) -> {
                if (event instanceof FirstColonyEstablishment && planet.hasCondition("aotd_nidavelir_complex")) {
                    event.setDate(195, 17, 4);
                } else if (event instanceof MildConditionEvent && planet.hasCondition(Conditions.MILD_CLIMATE)) {
                    event.setDate(196, 9, 3);
                } else return;
                FactionHistory.record(key, event);
            });
        }
        var technologies = new ArrayList<>(plan.tabData.getOrDefault(TechnologiesTab.ID, Map.of()).keySet());
        VaultsTimelineEvents.systemHistory(system.getBaseName()).forEach((key, event) -> {
            if (event instanceof MegastructureClaimEvent claim && "aotd_nidavelir".equals(claim.getMegastructureId())) {
                event.setDate(195, 19, 8);
            } else if (event instanceof ResearchedTechnologyEvent research) {
                int index = technologies.indexOf(research.getTechnologyId());
                if (index < 0) return;
                event.setDate(196 + index / 4, 12, 2 + index % 4 * 3);
            } else return;
            FactionHistory.record(key, event);
        });
    }

    public static void recordHistory() {
        if (!AwokenEngineersOriginHandler.isSelected()) return;
        record(-5, 14, 2, "warning", "First Light", "The observatory detects a supernova.", "abyssal_light2",
                "The shock front from the Intergalactic Abyss will reach Helios in fifteen cycles. Hyperspace interference has cut our link to the Domain.");
        record(-3, 6, 8, "evacuation", "Last Shuttle", "Perses evacuates to Hephaestus.", "cargo_loading",
                "The last engineers brought their families aboard Nidavelir. We sealed the stasis bunkers and switched the ring to automatic control.");
        record(10, 14, 2, "impact", "Impact", "The shock front strikes Helios.", "bombard_saturation_result",
                "Perses reports orbital debris raining on its cities. Radiation has saturated the surface. The damaged Hypershunt has entered emergency hibernation.");
        record(47, 21, 9, "records", "Missing Charts", "Helios vanishes from the charts.", "comm_relay",
                "During Leonis's conquests, the last surviving copy of the Helios survey disappeared from the Persean shipping registry.");
        record(195, 3, 4, "awakening", "Emergency Thaw", "Four in ten sleepers survive.", "cryosleeper_interior",
                "Failing pumps triggered the thaw. We can see the missing sections of the ring from here, half buried in the desert.");
        record(197, 8, 6, "charter", "First Charter", "The Hephaestus League is founded.", "committee",
                "We signed the charter in the old shift office. The temporary council's first vote put the air recyclers back on public power.");
        record(200, 17, 3, "spear", "DBG Solar Spear", "A sealed berth opens on Nidavelir.", "salvor_explore_hull",
                "Demeter's workshops are self-sufficient. While crews salvage fallen ring sections, our engineers study a ship unlike anything in the yard records.");
        record(205, 12, 11, "election", "First Flight", "The League elects its chair.", "free_orbit",
                Global.getSector().getPlayerPerson().getNameString() + " restored DBG Solar Spear and flew her home. We elected the pilot to chair the League and named the ship our flagship by charter.");
        AoTDFactionManager.getInstance().getCycles().sort(Comparator.comparingInt(CycleTimelineEvents::getRecordedCycle));
    }

    private static void record(int cycle, int day, int month, String key, String title, String note, String artwork, String log) {
        String id = "$aotd_vok_awoken_" + key;
        CycleTimelineEvents history = AoTDFactionManager.getInstance().getCycle(cycle);
        if (history.getEventsDuringCycle().stream().anyMatch(event -> id.equals(event.getID()))) return;
        AwokenEngineersHistory event = new AwokenEngineersHistory(id, title, note, artwork, log);
        event.setDate(cycle, day, month);
        history.addNewEvent(event);
    }

    @Override
    public boolean grantsXPOnOccurrence() {
        return false;
    }

    @Override
    public int getPointsForGoal() {
        return 0;
    }

    @Override
    public void createPointSection(TooltipMakerAPI tooltip) {
        tooltip.addPara("Hephaestus League archives", Misc.getGrayColor(), 8f);
    }
}
