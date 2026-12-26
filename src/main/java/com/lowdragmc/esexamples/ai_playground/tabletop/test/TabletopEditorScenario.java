package com.lowdragmc.esexamples.ai_playground.tabletop.test;

import com.lowdragmc.entitystudio.gui.editor.ESEditor;
import com.lowdragmc.entitystudio.gui.editor.ESPrefabProject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.esexamples.ai_playground.tabletop.FloorPlan;
import com.lowdragmc.esexamples.ai_playground.tabletop.PropLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.UnitLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.UnitType;
import com.lowdragmc.lowdraglib2.editor.ui.EditorWindow;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ElementBounds;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import com.lowdragmc.lowdraglib2.uitest.input.Keys;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/** The board, two units, the cat and a building opened in the editor, where they are without a level or an entity under them. */
@LDLRegisterClient(
        name = "es_examples_tabletop_editor",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class TabletopEditorScenario implements UIScenario {

    private static final List<ResourceLocation> ALL = List.of(FloorPlan.BOARD, UnitLook.of(UnitType.SOLDIER).prefab(),
            UnitLook.of(UnitType.MOUSE_KING).prefab(), UnitLook.CAT, PropLook.prefab("toys_keep"));

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "tabletop").guiScale(2).scenarioTimeoutMs(240_000).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.openModularUI("the editor", ctx -> new ModularUI(
                                UI.of(EditorWindow.open(ESEditor.WINDOW_ID, ESEditor::new).setId("es_editor")))
                        .shouldCloseOnEsc(false).shouldCloseOnKeyInventory(false))
                .awaitModularUI()
                .waitUntil("laid out", ctx -> ESEditor.current() != null && ESEditor.current().getSizeWidth() > 0);
        for (ResourceLocation id : ALL) {
            var file = PrefabLoader.fileFor(id);
            s.settleMs(400).step("open " + id, ctx -> {
                try {
                    ESEditor.current().loadProject(ESPrefabProject.TYPE.loadProjectFromFile(file), file);
                } catch (Exception e) {
                    ctx.require(id + " opened: " + e, false);
                }
            });
            s.settleMs(300).timeoutMs(20_000).waitUntil(id + " is open", ctx -> {
                // no to a window of its own, and to saving what was open
                var asked = ctx.query().select(".__reject-button__").list();
                for (var button : asked) {
                    var at = ElementBounds.of(button.element());
                    ctx.input().moveTo(at.centerX(), at.centerY());
                    ctx.input().mouseDown(at.centerX(), at.centerY(), Keys.MOUSE_LEFT);
                    ctx.input().mouseUp(at.centerX(), at.centerY(), Keys.MOUSE_LEFT);
                }
                return asked.isEmpty() && id.equals(ESEditor.current().prefabId());
            });
            s.waitMs(2_000);
            s.check(id + " runs there", ctx -> id.equals(ESEditor.current().prefabId()));
            s.screenshot(id.getPath().replace('/', '_'));
        }
    }
}
