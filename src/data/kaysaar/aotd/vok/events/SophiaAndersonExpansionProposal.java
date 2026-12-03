package data.kaysaar.aotd.vok.events;

import ashlib.data.plugins.events.AshlibBaseEvent;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import data.kaysaar.aotd.vok.Ids.AoTDIndustries;
import data.kaysaar.aotd.vok.misc.AoTDMisc;

import java.awt.*;

public class SophiaAndersonExpansionProposal extends AshlibBaseEvent {
    public SophiaAndersonExpansionProposal() {
        super("aotd_sophia_proposal");
    }

    @Override
    public String getEventName() {
        return "Astral Collegium?";
    }

    @Override
    public float getImmediateEventDelayDays() {
        return 2f;
    }

    @Override
    public float getImageCropY() {
        return 100F;
    }

    @Override
    public String getImageName() {
        return Global.getSettings().getSpriteName("illustrations", "galatia_academy");
    }

    @Override
    public void createTooltipForEvent(TooltipMakerAPI tooltip) {
        tooltip.addSectionHeading("Effects of Event", Alignment.MID, 5f);
        tooltip.addPara(
                "You can now build the %s, a Grand Wonder that boosts research, " +
                        "lets you undertake research projects, and attracts new scientists.",
                10f, Color.ORANGE, "Astral Collegium"
        );
    }
    @Override
    public boolean canEvenFireEvent() {
        return true;
    }

    @Override
    public boolean shouldFireImmediately() {
        return true;
    }
    @Override
    public void configureEvent() {
        maxAmount = 1;
    }

    @Override
    public boolean isMinorEvent() {
        return false;
    }

}
