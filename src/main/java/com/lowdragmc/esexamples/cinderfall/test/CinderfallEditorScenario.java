package com.lowdragmc.esexamples.cinderfall.test;

import com.lowdragmc.entitystudio.gui.editor.ESEditor;
import com.lowdragmc.entitystudio.gui.editor.ESPrefabProject;
import com.lowdragmc.entitystudio.gui.editor.scene.ESSceneProject;

import com.lowdragmc.entitystudio.gui.editor.sequence.SequenceProviderContainer;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.entitystudio.runtime.scene.SceneLoader;

import com.lowdragmc.esexamples.cinderfall.BladeFinish;
import com.lowdragmc.esexamples.cinderfall.BowFinish;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.DragonEntrance;
import com.lowdragmc.lowdraglib2.editor.resource.IResourcePath;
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
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;

/**
 * The example opened in the editor, as someone reading it does: each of its prefabs, the scene, and each of its
 * sequences played there. A prefab's components run in the editor, where there is no level and no entity under them.
 */
@LDLRegisterClient(
        name = "es_examples_cinderfall_editor",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class CinderfallEditorScenario implements UIScenario {

    private static final List<String> PREFABS = List.of("dreadmaw", "zuijin", "zuijin_rift", "cinderfall_arena");

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples").guiScale(2).scenarioTimeoutMs(240_000).settleAfterAssertions(false);
    }

    /** Waits until {@code opened}, saying no to a window of its own for it and to saving what was open. */
    private static void awaitOpen(ScenarioBuilder s, String name, BooleanSupplier opened) {
        s.settleMs(300).timeoutMs(20_000).waitUntil(name + " is open", ctx -> {
            if (ESEditor.current() == null || !ESEditor.current().isOnScreen()) {
                return false; // on its way into the scene's own level
            }
            var asked = ctx.query().select(".__reject-button__").list();
            for (var button : asked) {
                var at = ElementBounds.of(button.element());
                ctx.input().moveTo(at.centerX(), at.centerY());
                ctx.input().mouseDown(at.centerX(), at.centerY(), Keys.MOUSE_LEFT);
                ctx.input().mouseUp(at.centerX(), at.centerY(), Keys.MOUSE_LEFT);
            }
            return asked.isEmpty() && opened.getAsBoolean();
        });
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.openModularUI("the editor", ctx -> new ModularUI(
                                UI.of(EditorWindow.open(ESEditor.WINDOW_ID, ESEditor::new).setId("es_editor")))
                        .shouldCloseOnEsc(false).shouldCloseOnKeyInventory(false))
                .awaitModularUI()
                .waitUntil("laid out", ctx -> ESEditor.current() != null && ESEditor.current().getSizeWidth() > 0);
        for (String name : PREFABS) {
            var id = ResourceLocation.fromNamespaceAndPath(CinderfallExample.NS, name);
            var file = PrefabLoader.fileFor(id);
            s.settleMs(400).step("open " + name, ctx -> {
                try {
                    ESEditor.current().loadProject(ESPrefabProject.TYPE.loadProjectFromFile(file), file);
                } catch (Exception e) {
                    ctx.require(name + " opened: " + e, false);
                }
            });
            awaitOpen(s, name, () -> id.equals(ESEditor.current().prefabId()));
            s.waitMs(2_000);
            s.check(name + " runs there", ctx -> id.equals(ESEditor.current().prefabId()));
        }
        s.settleMs(400).step("open the scene", ctx -> {
            var file = SceneLoader.fileFor(CinderfallExample.SCENE);
            try {
                ESEditor.current().loadProject(ESSceneProject.TYPE.loadProjectFromFile(file), file);
            } catch (Exception e) {
                ctx.require("the scene opened: " + e, false);
            }
        });
        awaitOpen(s, "the scene", () -> ESEditor.current().sceneSession() != null);
        s.waitMs(3_000);
        s.check("the scene runs there", ctx -> ESEditor.current().sceneSession() != null);

        s.settleMs(400).step("an empty prefab", ctx -> ESEditor.current().loadProject(new ESPrefabProject(), null));
        awaitOpen(s, "the empty prefab", () -> ESEditor.current().prefabRoot() != null);
        for (String sequence : List.of(DragonEntrance.SEQUENCE, BladeFinish.SEQUENCE,
                BowFinish.Fall.THROWN.sequence(), BowFinish.Fall.SHOT_DOWN.sequence())) {
            var path = IResourcePath.parse(sequence);
            String name = sequence.substring(sequence.lastIndexOf('/') + 1);
            s.settleMs(400).step("open " + name, ctx -> SequenceProviderContainer.open(ESEditor.current(), path));
            s.timeoutMs(40_000).waitUntil(name + " is open", ctx -> ESEditor.current() != null
                    && ESEditor.current().isOnScreen()
                    && SequenceProviderContainer.openView(path) != null);
            s.waitMs(1_500);
            s.step("play " + name, ctx -> SequenceProviderContainer.openView(path).preview().play());
            s.timeoutMs(40_000).waitUntil(name + " played to its end", ctx -> {
                var state = SequenceProviderContainer.openView(path).state();
                return state.playhead() >= state.document.duration() - 0.5f;
            });
            s.step("done with " + name, ctx -> SequenceProviderContainer.openView(path).preview().setOn(false));
            s.waitMs(1_500);
        }
    }
}
