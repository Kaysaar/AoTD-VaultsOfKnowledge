package data.kaysaar.aotd.vok.scripts.misc;

import ashlib.data.plugins.ui.models.ProgressBarComponentV2;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.PersistentUIDataAPI;
import com.fs.starfarer.api.impl.campaign.ids.Abilities;
import com.fs.starfarer.api.impl.campaign.rulecmd.AddAbility;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.*;

import com.fs.starfarer.api.util.Misc;
import data.kaysaar.aotd.vok.ui.basecomps.ImageViewer;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class AoTDCompoundShowcase implements CustomUIPanelPlugin {
    CustomPanelAPI mainPanel;
    ProgressBarComponentV2 component;
    public static String memKey = "$aotd_compoun_on";
    public static boolean showInAbilityTooltip() {
        return Global.getSettings().getModManager().isModEnabled("sikrsun");
    }

    private static float getCompoundFraction() {
        CargoAPI cargo = Global.getSector().getPlayerFleet().getCargo();
        return cargo.getFuel() > 0f ? Math.min(1f, AoTDFuelConsumptionScript.getCompound(cargo) / cargo.getFuel()) : 0f;
    }

    public CustomPanelAPI getMainPanel() {
        return mainPanel;
    }

    public AoTDCompoundShowcase(float width, float height) {
        mainPanel = Global.getSettings().createCustom(width, height, this);
        Color c = new Color(122, 36, 245);
        c = Misc.interpolateColor(c,Misc.getDarkPlayerColor().brighter(),0.45f);
        float progress = getCompoundFraction();
        component = new ProgressBarComponentV2(width-15, height-4, Math.round(progress * 100f) + "%", null, c, Misc.getBasePlayerColor(), progress);
        component.getProgressLabel().setColor(new Color(201, 156, 255));
        ImageViewer viewer = new ImageViewer(20, 20, Global.getSettings().getSpriteName("aotd_icons", "compound_info"));
        viewer.setColorOverlay(c);
        mainPanel.addComponent(viewer.getComponentPanel()).inTL(7, 10);
        mainPanel.addComponent(component.getRenderingPanel()).inTL(25, 10);
    }


    @Override
    public void positionChanged(PositionAPI position) {

    }

    @Override
    public void renderBelow(float alphaMult) {

    }

    @Override
    public void render(float alphaMult) {

    }

    @Override
    public void advance(float amount) {

        float progress = getCompoundFraction();
        if (Math.round(progress * 1000f) != Math.round(component.getProgress() * 1000f)) {
            component.setBarText(Math.round(progress * 100f) + "%");
            component.setProgress(progress);
            component.getProgressLabel().setColor(new Color(201, 156, 255));
        }

    }

    @Override
    public void processInput(List<InputEventAPI> events) {

    }

    @Override
    public void buttonPressed(Object buttonId) {

    }
}
