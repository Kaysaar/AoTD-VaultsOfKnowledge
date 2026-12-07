package data.kaysaar.aotd.vok.campaign.econ.stablestructures.impl.view;

import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import data.kaysaar.aotd.vok.campaign.econ.megastructures.impl.scripts.NidavelirMegastructure;
import data.kaysaar.aotd.vok.campaign.econ.megastructures.models.BaseMegastructureScript;
import data.kaysaar.aotd.vok.plugins.AoTDDataInserter;

public class NidavelirSystemStructureView extends BaseMegastructureSystemStructureView {

    @Override
    protected String getMegastructureId() {
        return "aotd_nidavelir";
    }

    @Override
    protected String getHostCondition() {
        return "aotd_nidavelir_complex";
    }

    @Override
    protected boolean matchesEntity(String type) {
        return "nid_shipyards".equals(type) || "nid_shipyards_damaged".equals(type);
    }

    @Override
    protected boolean isValidFocus(SectorEntityToken focus) {
        return focus instanceof PlanetAPI planet && AoTDDataInserter.canHostMegastructure(planet);
    }

    @Override
    protected String placementHint() {
        return "Choose a solid planet larger than 40 units in radius with no existing megastructure.";
    }

    @Override
    public boolean isAvailableToBuild(StarSystemAPI system, FactionAPI faction) {
        return "nid_shipyards_damaged".equals(id) && super.isAvailableToBuild(system, faction);
    }

    @Override
    protected SectorEntityToken getMegastructureOwnerEntity() {
        if (currentlyAssignedToken == null || currentlyAssignedToken.getStarSystem() == null) return null;

        // The damaged and restored shipyard visuals are replaced during restoration.
        // Resolve the real planetary owner via the currently active visual.
        for (PlanetAPI planet : currentlyAssignedToken.getStarSystem().getPlanets()) {
            BaseMegastructureScript script = BaseMegastructureScript.getInstanceOfScriptFromEntityIfPresent(
                    planet, getMegastructureId());
            if (!(script instanceof NidavelirMegastructure)) continue;
            NidavelirMegastructure nidavelir = (NidavelirMegastructure) script;
            if (nidavelir.getVisual() == null) continue;
            if (nidavelir.getVisual().getEntity() == currentlyAssignedToken) return planet;
        }
        return null;
    }
}
