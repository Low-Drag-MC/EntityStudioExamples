package com.lowdragmc.esexamples.ai_playground.band.test;

import com.lowdragmc.entitystudio.gui.editor.ESEditor;
import com.lowdragmc.entitystudio.gui.editor.ESPrefabProject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.esexamples.ai_playground.band.Monster;
import com.lowdragmc.esexamples.ai_playground.band.StageRoom;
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
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/** The stage, each of the band and what a client adds to it opened in the editor, where their components run without a level or an entity under them. */
@LDLRegisterClient(
        name = "es_examples_band_editor",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class BandEditorScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "band").guiScale(2).scenarioTimeoutMs(240_000).settleAfterAssertions(false);
    }

    private static List<ResourceLocation> all() {
        List<ResourceLocation> all = new ArrayList<>(List.of(StageRoom.STAGE, StageRoom.CRITTERS, StageRoom.STRINGS, StageRoom.SHOW));
        for (Monster monster : Monster.values()) {
            all.add(monster.prefab());
        }
        return all;
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.openModularUI("the editor", ctx -> new ModularUI(
                                UI.of(EditorWindow.open(ESEditor.WINDOW_ID, ESEditor::new).setId("es_editor")))
                        .shouldCloseOnEsc(false).shouldCloseOnKeyInventory(false))
                .awaitModularUI()
                .waitUntil("laid out", ctx -> ESEditor.current() != null && ESEditor.current().getSizeWidth() > 0);
        for (ResourceLocation id : all()) {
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
