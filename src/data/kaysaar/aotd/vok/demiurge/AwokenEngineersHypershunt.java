package data.kaysaar.aotd.vok.demiurge;

import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.impl.campaign.procgen.themes.MiscellaneousThemeGenerator;

public class AwokenEngineersHypershunt extends MiscellaneousThemeGenerator {
    public void addTo(StarSystemAPI system) {
        var tap = addCoronalTap(system).entity;
        var memory = tap.getMemoryWithoutUpdate();
        memory.set("$defenderFleetDefeated", true);
        memory.unset("$usable");
    }
}
