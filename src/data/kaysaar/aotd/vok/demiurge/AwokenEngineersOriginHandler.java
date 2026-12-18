package data.kaysaar.aotd.vok.demiurge;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.RepLevel;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.campaign.ids.Conditions;
import com.fs.starfarer.api.impl.campaign.ids.Entities;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.Planets;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import data.kaysaar.aotd.hod.api.CommunityOrigin;
import data.kaysaar.aotd.hod.api.CreatorListener;
import data.kaysaar.aotd.hod.api.CustomOriginManager;
import data.kaysaar.aotd.hod.world.SectorChart;
import data.kaysaar.aotd.hod.world.SystemBody;
import data.kaysaar.aotd.hod.world.SystemBuilder;
import data.kaysaar.aotd.hod.world.SystemPlan;
import data.kaysaar.aotd.vok.plugins.AoTDDataInserter;
import data.kaysaar.aotd.vok.scripts.specialprojects.BlackSiteProjectManager;
import org.json.JSONObject;
import org.lwjgl.util.vector.Vector2f;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public class AwokenEngineersOriginHandler extends CommunityOrigin implements CreatorListener {
    public static final String ID = "aotd_hod_awoken_engineers";

    public AwokenEngineersOriginHandler() {
        setAuthor("Zero");
    }

    public static boolean isSelected() {
        return Global.getSector().getPlayerMemoryWithoutUpdate().is(CustomOriginManager.ORIGIN_ID, ID);
    }

    @Override
    public Vector2f findHomeLocation(Vector2f core, float halfWidth, float halfHeight, Predicate<Vector2f> canPlace) {
        Vector2f southeast = new Vector2f(halfWidth, -halfHeight);
        Predicate<Vector2f> inAbyss = SectorChart.getAbyssTest();
        float lightYear = Misc.getUnitsPerLightYear();
        Vector2f rim = SystemBuilder.findGridLocation(southeast, halfWidth, halfHeight, false,
                point -> point.x > core.x && point.y < core.y
                        && inAbyss.test(new Vector2f(point.x, point.y - 2f * lightYear)) && canPlace.test(point));
        if (rim == null) return SystemBuilder.gridLocation(southeast, halfWidth, halfHeight, false, canPlace);
        float range = 5f * lightYear;
        List<Vector2f> neighbors = Global.getSector().getStarSystems().stream()
                .filter(system -> !system.hasTag(Tags.THEME_HIDDEN) && !system.hasTag(Tags.SYSTEM_CUT_OFF_FROM_HYPER)
                        && !system.hasTag(Tags.THEME_CORE) && !system.hasTag(Tags.THEME_CORE_POPULATED)
                        && !system.hasTag(Tags.THEME_CORE_UNPOPULATED) && system.getConstellation() != null
                        && system.getConstellation().getNamePick() != null
                        && system.getConstellation().getNamePick().nameWithRomanSuffixIfAny != null)
                .map(StarSystemAPI::getLocation)
                .filter(point -> point.x > core.x && point.y < core.y && !inAbyss.test(point)
                        && Misc.getDistance(rim, point) <= 2f * range)
                .sorted(Comparator.comparingDouble(point -> Misc.getDistanceSq(rim, point))).toList();
        for (Vector2f neighbor : neighbors) {
            Vector2f location = SystemBuilder.findGridLocation(neighbor, halfWidth, halfHeight, false,
                    point -> point.x > core.x && point.y < core.y && Misc.getDistance(point, rim) <= range
                            && Misc.getDistance(point, neighbor) <= range && canPlace.test(point));
            if (location != null) return location;
        }
        return rim;
    }

    @Override
    public void finishHomeSystem(SystemPlan plan, StarSystemAPI home, Map<SystemBody, SectorEntityToken> created) {
        new AwokenEngineersHypershunt().addTo(home);
        if (home.getEntitiesWithTag(Tags.GATE).isEmpty()) {
            SectorEntityToken gate = home.addCustomEntity(null, null, Entities.INACTIVE_GATE, Factions.NEUTRAL);
            gate.setCircularOrbit(home.getStar(), 135f, 6800f, 300f);
            gate.setFacing(90f);
        }
        String population = Global.getSettings().getModManager().isModEnabled("Cryo_but_better")
                ? "aotd_domain_majority" : "aotd_pre_collapse_population";
        for (SystemBody body : plan.bodies) {
            if (!SystemBody.PLANET.equals(body.kind)) continue;
            PlanetAPI planet = (PlanetAPI) created.get(body);
            MarketAPI market = planet.getMarket();
            if (body.colony != null) market.addCondition(population);
            switch (body.type) {
                case Planets.PLANET_LAVA -> AoTDDataInserter.placePluto(planet);
                case Planets.IRRADIATED -> {
                    market.addCondition(Conditions.IRRADIATED);
                    market.addCondition(Conditions.EXTREME_TECTONIC_ACTIVITY);
                    market.addCondition(Conditions.DENSE_ATMOSPHERE);
                    market.addCondition(Conditions.HOT);
                }
                case Planets.DESERT -> {
                    market.addCondition(Conditions.POLLUTION);
                    market.addCondition(Conditions.LOW_GRAVITY);
                    market.getMemoryWithoutUpdate().set("$aotd_fac_explored", true);
                }
                case Planets.BARREN, Planets.FROZEN -> {
                    market.addCondition(Conditions.COLD);
                    market.addCondition(Conditions.TECTONIC_ACTIVITY);
                }
            }
        }
    }

    @Override
    public void afterSystemCreation(SystemPlan plan, StarSystemAPI system, FactionAPI faction) {
        if (!ID.equals(plan.presetId)) return;
        Global.getSector().getPlayerMemoryWithoutUpdate().set(BlackSiteProjectManager.memflagBlacksite, true);
        for (String id : List.of(Factions.HEGEMONY, Factions.TRITACHYON, Factions.PERSEAN, Factions.LUDDIC_CHURCH)) {
            faction.setRelationship(id, RepLevel.HOSTILE);
        }
        if (Global.getSettings().getModManager().isModEnabled("aotd_sop")) {
            AwokenEngineersHistory.recordMilestones(plan, system);
        }
    }

    @Override
    public void addEffects(TooltipMakerAPI tooltip, JSONObject origin, SystemPlan system) {
        tooltip.addSectionHeading("Survivors of Nidavelir", Alignment.MID, 15f);
        tooltip.addPara(origin.optString("effects"), 10f);
        tooltip.addPara("On Hephaestus, the damaged Nidavelir Complex occupies one of two industry slots. A Black Site operates above an explored Pre-Collapse Facility. The water moon Demeter feeds both colonies through aquaculture.", 8f);
        tooltip.addPara("A damaged Coronal Hypershunt orbits the blue giant. Its defenders are gone. The derelict Pluto Mining Station hangs above the rich ore fields of Pluotos. An inactive Gate orbits between the irradiated ruins of Perses and Hephaestus.", 8f);
    }
}
