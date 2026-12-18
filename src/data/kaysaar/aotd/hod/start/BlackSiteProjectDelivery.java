package data.kaysaar.aotd.hod.start;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;
import com.fs.starfarer.api.util.Misc;
import data.kaysaar.aotd.vok.scripts.specialprojects.BlackSiteProjectManager;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class BlackSiteProjectDelivery implements EveryFrameScript {
    private final List<String> pending;
    private float daysLeft = 1.5f;

    public BlackSiteProjectDelivery(Collection<String> projects) {
        pending = new ArrayList<>(projects);
    }

    @Override
    public void advance(float amount) {
        if (isDone()) return;
        var sector = Global.getSector();
        daysLeft -= sector.getClock().convertToDays(amount);
        if (daysLeft > 0f) return;
        var production = sector.getPlayerFaction().getProduction();
        var market = production.getGatheringPoint();
        if (market == null || !market.hasSubmarket(Submarkets.SUBMARKET_STORAGE)) {
            market = Misc.getPlayerMarkets(true).stream().filter(m -> m.hasSubmarket(Submarkets.SUBMARKET_STORAGE))
                    .findFirst().orElse(null);
            if (market == null) {
                daysLeft = 0.5f;
                return;
            }
            production.setGatheringPoint(market);
        }
        var manager = BlackSiteProjectManager.getInstance();
        for (String id : pending) {
            try {
                var project = manager.getProject(id);
                if (project != null && project.getCountOfCompletion() == 0) project.finishProject();
            } catch (RuntimeException | LinkageError e) {
                Global.getLogger(BlackSiteProjectDelivery.class).error("Could not complete Black Site project " + id, e);
                sector.getCampaignUI().addMessage("Could not complete Black Site project " + id + ". See starsector.log for details.");
            }
        }
        pending.clear();
    }

    @Override
    public boolean isDone() {
        return pending.isEmpty();
    }

    @Override
    public boolean runWhilePaused() {
        return false;
    }
}
