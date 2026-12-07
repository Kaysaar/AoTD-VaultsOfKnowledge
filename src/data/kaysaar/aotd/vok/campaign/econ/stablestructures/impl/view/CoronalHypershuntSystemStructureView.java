package data.kaysaar.aotd.vok.campaign.econ.stablestructures.impl.view;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.impl.campaign.CoronalTapParticleScript;
import com.fs.starfarer.api.impl.campaign.ids.Entities;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.StarTypes;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.campaign.rulecmd.AoTDHypershuntColonization;
import data.kaysaar.aotd.tot.ui.starsystems.stuctures.map.ChoosePlanetForBuildingMap;
import data.kaysaar.aotd.tot.ui.starsystems.stuctures.map.StructureLocationPicker;
import org.lazywizard.lazylib.MathUtils;

public class CoronalHypershuntSystemStructureView extends BaseMegastructureSystemStructureView {

    @Override
    protected String getHostCondition() {
        return null;
    }

    @Override
    protected boolean isValidFocus(SectorEntityToken focus) {
        return focus instanceof PlanetAPI star && star.isStar()
                && (StarTypes.BLUE_GIANT.equals(star.getTypeId()) || StarTypes.BLUE_SUPERGIANT.equals(star.getTypeId()));
    }

    private float orbitRadius(SectorEntityToken star) {
        return star.getRadius() + Global.getSettings().getCustomEntitySpec(Entities.CORONAL_TAP).getDefaultRadius() + 100f;
    }

    @Override
    public StructureLocationPicker createLocationPicker(float width, float height, StarSystemAPI system) {
        float angle = MathUtils.getRandomNumberInRange(0f, 360f);
        return new ChoosePlanetForBuildingMap(width, height, system, this::isValidFocus,
                star -> MathUtils.getPointOnCircumference(star.getLocation(), orbitRadius(star), angle), true);
    }

    @Override
    protected String placementHint() {
        return "Choose a blue giant or blue supergiant for the Hypershunt to orbit.";
    }

    @Override
    public void initializeBuiltStructure(SectorEntityToken entity, SectorEntityToken focus) {
        super.initializeBuiltStructure(entity, focus);
        float radius = orbitRadius(focus);
        entity.setCircularOrbitPointingDown(focus, entity.getCircularOrbitAngle(), radius, radius / 20f);
        if (entity.getMarket() != null && entity.getMarket().hasCondition("aotd_coronal_market_cond")) return;
        entity.getStarSystem().addTag(Tags.HAS_CORONAL_TAP);
        entity.getStarSystem().addScript(new CoronalTapParticleScript(entity));
        AoTDHypershuntColonization setup = new AoTDHypershuntColonization();
        var market = setup.createCoronalColony(Global.getSector(), Factions.PLAYER, entity, "");
        setup.configurePlayerColony(market);
    }

    @Override
    protected String getMegastructureId() {
        return "coronal_hypershunt";
    }

    @Override
    protected SectorEntityToken getMegastructureOwnerEntity() {
        return currentlyAssignedToken;
    }
}
