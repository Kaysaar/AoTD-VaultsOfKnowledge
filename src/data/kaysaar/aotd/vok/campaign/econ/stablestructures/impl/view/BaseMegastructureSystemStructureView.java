package data.kaysaar.aotd.vok.campaign.econ.stablestructures.impl.view;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import data.kaysaar.aotd.tot.ids.AoTDTags;
import data.kaysaar.aotd.tot.stablestructures.AoTDStableStructureImpl;
import data.kaysaar.aotd.vok.campaign.econ.megastructures.models.BaseMegastructureScript;
import data.kaysaar.aotd.vok.campaign.econ.megastructures.MegastructureSpecManager;
import data.kaysaar.aotd.vok.campaign.econ.megastructures.models.BaseMegastructureSection;

import data.kaysaar.aotd.tot.misc.AoTDToolboxMisc;
import data.kaysaar.aotd.tot.ui.starsystems.stuctures.map.ChooseOrbitForBuildingMap;
import data.kaysaar.aotd.tot.ui.starsystems.stuctures.map.ChoosePlanetForBuildingMap;
import data.kaysaar.aotd.tot.ui.starsystems.stuctures.map.StructureLocationPicker;
import org.lwjgl.util.vector.Vector2f;
import org.lazywizard.lazylib.MathUtils;

import java.awt.Color;

public abstract class BaseMegastructureSystemStructureView extends AoTDStableStructureImpl {

    protected abstract String getMegastructureId();

    protected abstract SectorEntityToken getMegastructureOwnerEntity();

    public BaseMegastructureScript getMegastructureScript() {
        SectorEntityToken entity = getMegastructureOwnerEntity();
        if (entity == null) return null;
        return BaseMegastructureScript.getInstanceOfScriptFromEntityIfPresent(entity, getMegastructureId());
    }

    @Override
    public String getSystemStructureCapacityModifierName() {
        return getName();
    }

    @Override
    public boolean isAvailableToBuild(StarSystemAPI systemAPI, FactionAPI factionAttemptingToBuildIt) {
        if (systemAPI == null || !systemAPI.hasTag(AoTDTags.AOTD_HOD_SYSTEM_PREVIEW)) return false;
        if (systemAPI.getCustomEntities().stream().anyMatch(entity -> !entity.isExpired() && matchesEntity(entity.getCustomEntityType()))) return false;
        String condition = getHostCondition();
        if (condition != null && systemAPI.getPlanets().stream().anyMatch(planet -> planet.getMarket() != null && planet.getMarket().hasCondition(condition))) return false;
        return systemAPI.getPlanets().stream().anyMatch(this::isValidFocus);
    }

    protected String getHostCondition() {
        return getMegastructureId();
    }

    protected boolean matchesEntity(String type) {
        return id.equals(type);
    }

    protected boolean isValidFocus(SectorEntityToken focus) {
        return focus instanceof PlanetAPI planet && !planet.isStar() && planet.getMarket() != null;
    }

    protected String placementHint() {
        return "Choose a planet or moon to host this megastructure.";
    }

    @Override
    public boolean canPlaceAt(StarSystemAPI system, SectorEntityToken focus, Vector2f position) {
        return isValidFocus(focus);
    }

    @Override
    public StructureLocationPicker createLocationPicker(float width, float height, StarSystemAPI system) {
        if (getHostCondition() != null) {
            return new ChoosePlanetForBuildingMap(width, height, system, this::isValidFocus,
                    planet -> MathUtils.getPointOnCircumference(planet.getLocation(), planet.getRadius() + 340f, planet.getCircularOrbitAngle()));
        }
        ChooseOrbitForBuildingMap picker = new ChooseOrbitForBuildingMap(width, height, system, id);
        picker.getOrbitComponent().setClampPlanetOrbitRadius(false);
        for (var component : picker.getMapZoom().getAllEntitiesComponents()) {
            if (!isValidFocus(component.getToken())) component.getHooks().remove("orbit");
        }
        return picker;
    }

    @Override
    public void initializeBuiltStructure(SectorEntityToken entity, SectorEntityToken focus) {
        if (!isValidFocus(focus)) throw new IllegalArgumentException(placementHint());
        super.initializeBuiltStructure(entity, focus);
        String condition = getHostCondition();
        if (condition == null) return;
        var market = focus.getMarket();
        focus.getMemoryWithoutUpdate().set("$aotd_mega_already", true);
        if (!market.hasCondition(condition)) market.addCondition(condition);
    }

    @Override
    public boolean showWhenUnavailable(StarSystemAPI systemAPI, FactionAPI factionAttemptingToBuildIt) {
        return false;
    }

    @Override
    public boolean canBeShutDown() {
        return false;
    }

    @Override
    public boolean canMountAICores() {
        return false;
    }

    @Override
    public boolean canMountItems() {
        return false;
    }

    @Override
    public int getSystemStructureCapacityBonus() {
        return AoTDToolboxMisc.shouldIgnoreSystemStructure(currentlyAssignedToken) ? 0 : 1;
    }

    @Override
    public void advance(float amount) {
        // Visual proxy only; the megastructure script performs all real logic.
    }

    @Override
    public void apply() {
    }

    @Override
    public void unapply() {
    }

    @Override
    public String getName() {
        BaseMegastructureScript script = getMegastructureScript();
        if (script != null) return script.getName();
        return getSpecEntity() == null ? getMegastructureId() : getSpecEntity().getDefaultName();
    }

    @Override
    public String getImageName() {
        BaseMegastructureScript script = getMegastructureScript();
        if (script != null) return script.getCurrentImage();
        return getSpecEntity() == null ? null : getSpecEntity().getInteractionImage();
    }

    @Override
    public void createTooltipForEffectSection(TooltipMakerAPI tooltip, AoTDStableStructureTooltipMode mode) {
        tooltip.addPara(placementHint(), 5f);
        tooltip.addPara("Starts damaged. Only one can be placed in a system.", 5f);
    }

    @Override
    public void createTooltip(TooltipMakerAPI tooltip, AoTDStableStructureTooltipMode mode) {
        StarSystemAPI system = currentlyAssignedToken == null ? null : currentlyAssignedToken.getStarSystem();
        createTooltip(tooltip, mode, system, Global.getSector().getPlayerFaction());
    }

    @Override
    public void createTooltip(TooltipMakerAPI tooltip, AoTDStableStructureTooltipMode mode,
                              StarSystemAPI system, FactionAPI factionAttemptingToBuildIt) {
        BaseMegastructureScript script = getMegastructureScript();
        tooltip.addTitle(getName());

        if (system != null && system.hasTag(AoTDTags.AOTD_HOD_SYSTEM_PREVIEW)) {
            var spec = MegastructureSpecManager.getSpecForMegastructure(getMegastructureId());
            if (spec != null) tooltip.addPara(spec.getDescription(), 10f);
            createTooltipForEffectSection(tooltip, mode);
            return;
        }
        if (script == null) {
            tooltip.addPara("This entry represents an existing Domain-era megastructure and cannot be constructed or dismantled here.",
                    Misc.getGrayColor(), 5f);
            return;
        }

        if (script.getSpec() != null && script.getSpec().getDescription() != null) {
            tooltip.addPara(script.getSpec().getDescription(), 10f);
        }

        Color base = currentlyAssignedToken != null && currentlyAssignedToken.getFaction() != null
                ? currentlyAssignedToken.getFaction().getBaseUIColor() : Misc.getBasePlayerColor();
        Color dark = currentlyAssignedToken != null && currentlyAssignedToken.getFaction() != null
                ? currentlyAssignedToken.getFaction().getDarkUIColor() : Misc.getDarkPlayerColor();
        tooltip.addSectionHeading("Megastructure Status", base, dark, Alignment.MID, 10f);

        int restored = 0;
        int total = 0;
        if (script.getMegaStructureSections() != null) {
            for (BaseMegastructureSection section : script.getMegaStructureSections()) {
                if (section == null) continue;
                total++;
                if (section.isRestored()) restored++;
            }
        }

        tooltip.addPara("Restored sections: %s / %s", 5f,
                restored == total && total > 0 ? Misc.getPositiveHighlightColor() : Misc.getHighlightColor(),
                String.valueOf(restored), String.valueOf(total));

        if (script.getMegaStructureSections() != null) {
            for (BaseMegastructureSection section : script.getMegaStructureSections()) {
                if (section == null) continue;
                tooltip.addPara("%s: %s", 3f,
                        section.isRestored() ? Misc.getPositiveHighlightColor() : Misc.getNegativeHighlightColor(),
                        section.getName(), section.isRestored() ? "Restored" : "Damaged");
            }
        }

        if (script.doesHaveCustomSectionForTooltip()) {
            script.printCustomSection(tooltip);
        }
    }
}
