package data.kaysaar.aotd.vok.demiurge.research;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.util.Misc;
import data.kaysaar.aotd.vok.scripts.research.AoTDFactionResearchManager;
import data.kaysaar.aotd.vok.scripts.research.models.ResearchOption;
import data.kaysaar.aotd.vok.scripts.research.models.ResearchOptionSpec;
import data.kaysaar.aotd.vok.ui.research.AoTDResearchNewPlugin;
import data.kaysaar.aotd.vok.ui.research.ResearchPanelComponent;
import data.kaysaar.aotd.vok.ui.research.TechTreeEra;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class CreatorResearchTree extends AoTDResearchNewPlugin {
    private static final float RESEARCH_FOOTER_HEIGHT = 130f;
    private final AoTDFactionResearchManager research;
    private final Map<String, String> selected;
    private final LabelAPI status;

    public CreatorResearchTree(float width, float height, AoTDFactionResearchManager research, Map<String, String> selected) {
        super(width, height + RESEARCH_FOOTER_HEIGHT);
        this.research = research;
        this.selected = selected;
        CustomPanelAPI panel = getMainPanel();
        for (UIComponentAPI child : panel.getChildrenCopy2()) {
            if (child != getZoomPanel().getPluginPanel() && child != getModButton().getPanelOfButton()) {
                panel.removeComponent(child);
            }
        }
        panel.getPosition().setSize(width, height);
        TooltipMakerAPI feedback = panel.createUIElement(width - 10f, 20f, false);
        status = feedback.addPara("Selecting a technology adds its prerequisites. Removing it also removes its dependents.", 0f);
        panel.addUIElement(feedback).inBL(5f, 0f);
        unlockButtonsFromHover();
    }

    @Override
    public void unlockButtonsFromHover() {
        getZoomPanel().blockButtonsFromHover();
        refresh();
    }

    private void refresh() {
        for (TechTreeEra era : getZoomPanel().getEras()) {
            for (ResearchPanelComponent node : era.getResearchOptionPanels()) {
                String id = node.spec.getId();
                if (research.haveResearched(id)) node.setColorOfBorder(Misc.getHighlightColor());
                else node.setColorOfBorder(research.haveResearchedAllReq(id) ? Misc.getPositiveHighlightColor() : Misc.getGrayColor());
            }
        }
    }

    @Override
    public void processInput(List<InputEventAPI> events) {
        for (InputEventAPI event : events) {
            if (event.isConsumed() || !event.isLMBDownEvent() || !getZoomPanel().getPluginPanel().getPosition().containsEvent(event)) continue;
            for (TechTreeEra era : getZoomPanel().getEras()) {
                for (ResearchPanelComponent node : era.getResearchOptionPanels()) {
                    if (node.getComponentPanel().getPosition().containsEvent(event)) {
                        Global.getSoundPlayer().playUISound("ui_button_pressed", 1f, 1f);
                        toggle(node.spec);
                        event.consume();
                        break;
                    }
                }
                if (event.isConsumed()) break;
            }
        }
    }

    private void toggle(ResearchOptionSpec spec) {
        String id = spec.getId();
        if (spec.isResearched()) {
            status.setText(spec.getName() + " is starting technology.");
            return;
        }
        if (selected.containsKey(id)) {
            int removed = removeBranch(id);
            status.setText(removed == 1 ? spec.getName() + " removed." : removed + " technologies removed, including " + spec.getName() + ".");
        } else {
            int added = selectWithPrerequisites(id);
            if (added < 0) return;
            status.setText(added == 1 ? spec.getName() + " selected." : added + " technologies selected, including " + spec.getName() + ".");
        }
        refresh();
    }

    public void researchAll() {
        int added = 0;
        int skipped = 0;
        for (TechTreeEra era : getZoomPanel().getEras()) {
            for (ResearchPanelComponent node : era.getResearchOptionPanels()) {
                String id = node.spec.getId();
                if (research.haveResearched(id)) continue;
                int count = selectWithPrerequisites(id);
                if (count < 0) skipped++;
                else added += count;
            }
        }
        if (skipped > 0) status.setText(added + " selected, " + skipped + " skipped. " + status.getText());
        else status.setText("All technologies in this tree are selected.");
        refresh();
    }

    private int selectWithPrerequisites(String id) {
        Set<ResearchOption> additions = new LinkedHashSet<>();
        if (!collectPrerequisites(id, new HashSet<>(), additions)) return -1;
        for (ResearchOption option : additions) {
            selected.put(option.Id, "true");
            option.setResearched(true);
        }
        return additions.size();
    }

    private boolean collectPrerequisites(String id, Set<String> visiting, Set<ResearchOption> additions) {
        ResearchOption option = research.getResearchOptionFromRepo(id);
        if (option == null) {
            status.setText("Missing prerequisite technology: " + id);
            return false;
        }
        if (option.isResearched() || additions.contains(option)) return true;
        if (!visiting.add(id)) {
            status.setText("Circular prerequisite for " + option.Name + ".");
            return false;
        }
        for (String required : option.ReqTechsToResearchFirst) {
            if (!collectPrerequisites(required, visiting, additions)) return false;
        }
        visiting.remove(id);
        additions.add(option);
        return true;
    }

    private int removeBranch(String id) {
        ArrayDeque<String> pending = new ArrayDeque<>();
        pending.add(id);
        int before = selected.size();
        while (!pending.isEmpty()) {
            String removed = pending.remove();
            if (selected.remove(removed) == null) continue;
            research.getResearchOptionFromRepo(removed).setResearched(false);
            for (ResearchOption option : research.getResearchRepoOfFaction()) {
                if (selected.containsKey(option.Id) && option.ReqTechsToResearchFirst.contains(removed)) {
                    pending.add(option.Id);
                }
            }
        }
        return before - selected.size();
    }
}
