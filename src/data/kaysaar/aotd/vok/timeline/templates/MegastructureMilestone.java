package data.kaysaar.aotd.vok.timeline.templates;

import java.util.List;
import data.kaysaar.aotd.vok.campaign.econ.megastructures.MegastructureSpecManager;
import data.scripts.timeline.TimelineEventManager;
import data.scripts.timeline.TimelineEventTrigger;
import data.scripts.timeline.TimelineScope;
import com.fs.starfarer.api.Global;
import data.kaysaar.aotd.vok.Ids.AoTDMemFlags;
import data.kaysaar.aotd.vok.campaign.econ.megastructures.MegastructureSpec;
import data.kaysaar.aotd.vok.campaign.econ.megastructures.models.BaseMegastructureScript;
import data.scripts.models.BaseFactionTimelineEvent;

public enum MegastructureMilestone {
    CLAIMED(AoTDMemFlags.MEGASTRUCTURE_FLAG_DISCOVERY),
    RESTORED(AoTDMemFlags.MEGASTRUCTURE_FLAG_RESTORE);

    private final String flag;

    private TimelineEventTrigger<MegastructureEventData> trigger;

    MegastructureMilestone(String flag) {
        this.flag = flag;
    }

    private String key(BaseFactionTimelineEvent event) {
        return flag + "_" + event.getID();
    }

    public void register(String modId) {
        trigger = TimelineEventManager.getInstance().registerEvent(modId, TimelineScope.SYSTEM, system -> previewData(), this::create, this::key);
    }

    private BaseFactionTimelineEvent create(MegastructureEventData data) {
        return switch (this) {
            case CLAIMED -> new MegastructureClaimEvent(data.id(), data.name(), data.image());
            case RESTORED -> new MegastructureRestoredEvent(data.id(), data.name(), data.image());
        };
    }

    public void record(BaseMegastructureScript structure) {
        var spec = structure.getSpec();
        if (!spec.hasTag("ignore_timeline")) {
            trigger.record(new MegastructureEventData(spec.getMegastructureID(), structure.getName(), structure.getCurrentImage()), false);
        }
    }

    private List<MegastructureEventData> previewData() {
        return MegastructureSpecManager.megastructuresSpec.values().stream().filter(spec -> !spec.hasTag("ignore_timeline"))
                .map(this::previewData).toList();
    }

    private MegastructureEventData previewData(MegastructureSpec spec) {
        String id = spec.getMegastructureID();
        String image = this == CLAIMED && "aotd_nidavelir".equals(id)
                ? Global.getSettings().getSpriteName("illustrations", "nidavelir_destroyed")
                : Global.getSettings().getSpriteName("megastructureImage", spec.getImageForMegastructure());
        return new MegastructureEventData(id, spec.getName(), image);
    }
}
