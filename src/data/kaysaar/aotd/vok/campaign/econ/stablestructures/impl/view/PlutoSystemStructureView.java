package data.kaysaar.aotd.vok.campaign.econ.stablestructures.impl.view;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.impl.campaign.ids.Conditions;
import com.fs.starfarer.api.impl.campaign.procgen.PlanetGenDataSpec;

public class PlutoSystemStructureView extends BaseMegastructureSystemStructureView {

    @Override
    protected boolean isValidFocus(SectorEntityToken focus) {
        if (!(focus instanceof PlanetAPI planet) || !super.isValidFocus(focus)) return false;
        var spec = (PlanetGenDataSpec) Global.getSettings().getSpec(PlanetGenDataSpec.class, planet.getTypeId(), true);
        return spec != null && ("cat_lava".equals(spec.getCategory()) || "cat_barren".equals(spec.getCategory()))
                && planet.getMarket().hasCondition(Conditions.ORE_ULTRARICH)
                && planet.getMarket().hasCondition(Conditions.RARE_ORE_ULTRARICH);
    }

    @Override
    protected String placementHint() {
        return "Choose a volcanic or barren world with both ultrarich ore and ultrarich rare ore.";
    }

    @Override
    public void initializeBuiltStructure(SectorEntityToken entity, SectorEntityToken focus) {
        if (!isValidFocus(focus)) throw new IllegalArgumentException(placementHint());
        entity.setMarket(focus.getMarket());
        focus.getMarket().getConnectedEntities().add(entity);
        super.initializeBuiltStructure(entity, focus);
    }

    @Override
    protected String getMegastructureId() {
        return "aotd_pluto_station";
    }

    @Override
    protected SectorEntityToken getMegastructureOwnerEntity() {
        if (currentlyAssignedToken == null) return null;
        // Pluto's script is stored on its planet, not on the orbiting station.
        return currentlyAssignedToken.getOrbitFocus();
    }
}
