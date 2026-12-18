package data.kaysaar.aotd.vok.demiurge.blacksite;

import data.kaysaar.aotd.hod.ui.creator.FactionCreatorDialog;
import ashlib.data.plugins.ui.models.CustomButton;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import data.kaysaar.aotd.hod.api.CreatorTab;
import data.kaysaar.aotd.hod.start.BlackSiteProjectDelivery;
import data.kaysaar.aotd.hod.world.SystemPlan;
import data.kaysaar.aotd.vok.scripts.specialprojects.BlackSiteProjectManager;
import data.kaysaar.aotd.vok.scripts.specialprojects.SpecialProjectSpecManager;
import data.kaysaar.aotd.vok.scripts.specialprojects.models.AoTDSpecialProject;
import data.kaysaar.aotd.vok.scripts.specialprojects.models.AoTDSpecializationSpec;
import data.kaysaar.aotd.vok.scripts.specialprojects.models.AoTDSpecialProjectSpec;
import data.kaysaar.aotd.vok.ui.basecomps.holograms.BaseImageHologram;
import data.kaysaar.aotd.vok.ui.basecomps.holograms.HologramViewer;
import data.kaysaar.aotd.vok.ui.basecomps.holograms.ShipHologram;
import data.kaysaar.aotd.vok.ui.basecomps.holograms.WeaponHologram;
import data.kaysaar.aotd.vok.ui.specialprojects.SpecialProjectShowcase;

import java.util.Set;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class BlackSiteTab implements CreatorTab {
    public static final String ID = "aotd_hod_black_site";
    @Override
    public String getButtonFactionId() {
        return Factions.PIRATES;
    }

    @Override
    public void collectRequiredMods(SystemPlan plan, Map<String, String> data, Set<String> required) {
        if (SpecialProjectSpecManager.getSpecs().isEmpty()) SpecialProjectSpecManager.reLoad();
        for (String id : data.keySet()) {
            var spec = SpecialProjectSpecManager.getSpecs().get(id);
            if (spec != null) required.add(spec.getModId());
        }
    }

    @Override
    public int getOrder() {
        return 40;
    }

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public String getTitle() {
        return "Black Site";
    }

    @Override
    public void show(CustomPanelAPI panel, SystemPlan plan, Map<String, String> data, FactionCreatorDialog creator) {
        if (SpecialProjectSpecManager.getSpecs().isEmpty()) SpecialProjectSpecManager.reLoad();
        var mods = Global.getSettings().getModManager();
        var projects = SpecialProjectSpecManager.getSpecs().values().stream()
                .filter(spec -> mods.isModEnabled(spec.getModId()))
                .sorted(Comparator.comparing(AoTDSpecialProjectSpec::getName).thenComparing(AoTDSpecialProjectSpec::getId))
                .toList();
        float width = panel.getWidth();
        float listWidth = 400f;
        TooltipMakerAPI list = panel.createUIElement(listWidth, panel.getHeight(), true);
        if (projects.isEmpty()) {
            panel.addUIElement(list).inTL(0f, 0f);
            list.addPara("No Black Site projects available.", 5f);
            return;
        }
        CustomPanelAPI details = panel.createCustomPanel(width - listWidth - 10f, panel.getHeight(), null);
        panel.addComponent(details).inTL(listWidth + 10f, 0f);
        Map<AoTDSpecializationSpec, List<AoTDSpecialProject>> groups = new LinkedHashMap<>();
        SpecialProjectSpecManager.getSpecializations().stream().sorted(Comparator.comparing(AoTDSpecializationSpec::getOrder))
                .forEach(type -> groups.put(type, new ArrayList<>()));
        for (var spec : projects) {
            var project = spec.getPlugin();
            groups.computeIfAbsent(project.getSpecialization(), type -> new ArrayList<>()).add(project);
        }
        AoTDSpecialProject first = null;
        for (var group : groups.entrySet()) {
            if (group.getValue().isEmpty()) continue;
            var type = group.getKey();
            list.addSectionHeading(type == null ? "Other projects" : type.getName(), Alignment.MID, 5f);
            for (var project : group.getValue()) {
                if (first == null) first = project;
                addProject(list, listWidth - 10f, project, data, details);
            }
        }
        panel.addUIElement(list).inTL(0f, 0f);
        showDetails(details, first, data.containsKey(first.getProjectSpec().getId()));
    }

    private void addProject(TooltipMakerAPI list, float width, AoTDSpecialProject project, Map<String, String> data, CustomPanelAPI details) {
        var spec = project.getProjectSpec();
        var colors = Global.getSettings().getFactionSpec(Factions.PLAYER);
        CustomButton row = new CustomButton(width, 80f, spec.getId(), 0f, colors.getBaseUIColor(), colors.getDarkUIColor(), colors.getBrightUIColor());
        row.createUI();
        row.mainButton.getPosition().inTL(0f, 0f);
        var hologram = createHologram(spec, 70f);
        if (hologram != null) {
            hologram.setRenderLine(false);
            row.panel.addComponent(hologram.getComponentPanel()).inLMid(0f);
        }
        CustomPanelAPI caption = row.panel.createCustomPanel(width - 80f, 75f, null);
        row.panel.addComponent(caption).inTL(80f, 5f);
        project.init();
        Runnable update = () -> {
            boolean selected = data.containsKey(spec.getId());
            if (selected) row.mainButton.highlight();
            else row.mainButton.unhighlight();
            project.wasCompleted = selected;
            for (var stage : project.getStages()) {
                stage.setProgress(selected ? stage.getSpec().getDays() : 0f);
                stage.setCompleted(selected);
            }
            caption.clearChildren();
            TooltipMakerAPI text = caption.createUIElement(caption.getWidth(), caption.getHeight(), false);
            project.createTooltipForButton(text, width, true);
            caption.addUIElement(text).inTL(0f, 0f);
        };
        update.run();
        row.setListener(() -> {
            if (data.remove(spec.getId()) == null) data.put(spec.getId(), "true");
            update.run();
            showDetails(details, project, data.containsKey(spec.getId()));
        });
        list.addCustom(row.getPanel(), 5f);
    }

    private HologramViewer createHologram(AoTDSpecialProjectSpec spec, float size) {
        if (!spec.hasTag("dangerous") || Global.getSector().getFaction(Factions.DWELLER) != null) {
            return BlackSiteProjectManager.createHologramViewer(spec, size);
        }
        var settings = Global.getSettings();
        var color = settings.getFactionSpec(Factions.DWELLER).getBrightUIColor().brighter();
        var icon = spec.getIconData();
        String id = icon.getIconId();
        var renderer = switch (icon.getType()) {
            case SHIP -> new ShipHologram(id, color);
            case WEAPON -> new WeaponHologram(id, color);
            case ITEM -> new BaseImageHologram(settings.getSprite(settings.getSpecialItemSpec(id).getIconName()), color);
            case COMMODITY -> new BaseImageHologram(settings.getSprite(settings.getCommoditySpec(id).getIconName()), color);
            case CUSTOM -> null;
        };
        return renderer == null ? null : new HologramViewer(size, size, renderer);
    }

    private void showDetails(CustomPanelAPI panel, AoTDSpecialProject project, boolean selected) {
        var spec = project.getProjectSpec();
        panel.clearChildren();
        float size = Math.min(spec.getIconData().getSize(), Math.min(panel.getWidth() - 10f, panel.getHeight() - 110f));
        float showcaseHeight = Math.max(panel.getHeight() - 150f, size + 10f);
        var hologram = createHologram(spec, size);
        if (hologram != null) {
            var showcase = new SpecialProjectShowcase(panel.getWidth(), showcaseHeight, null, null);
            showcase.setProject(project);
            showcase.mainObject = hologram;
            hologram.setRenderLine(false);
            showcase.getMainPanel().addComponent(hologram.getComponentPanel()).inMid();
            panel.addComponent(showcase.getMainPanel()).inTL(0f, 0f);
        } else {
            showcaseHeight = 0f;
        }
        TooltipMakerAPI info = panel.createUIElement(panel.getWidth(), panel.getHeight() - showcaseHeight, true);
        info.addSectionHeading(spec.getName(), Alignment.MID, 0f);
        info.addPara(selected ? "Completed at start" : "Not selected", 6f);
        info.addPara(spec.getDescription(), 8f);
        info.addSectionHeading("Project rewards", Alignment.MID, 12f);
        project.createRewardSection(info, panel.getWidth() - 10f);
        panel.addUIElement(info).inTL(0f, showcaseHeight);
    }

    @Override
    public void apply(StarSystemAPI system, FactionAPI faction, Map<String, String> data) {
        if (!data.isEmpty()) Global.getSector().addScript(new BlackSiteProjectDelivery(data.keySet()));
    }
}
