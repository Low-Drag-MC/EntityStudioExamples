package com.lowdragmc.esexamples.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;

import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ImportedIds;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabFile;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.esexamples.ESExamples;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The prefabs this mod ships keep the ids of their parts from one build of them to the next: what a world has changed of
 * one — a scene's dragon its ground, its entrance — is saved by them, and is lost with them.
 */
@GameTestHolder(ESExamples.MOD_ID)
public final class PrefabIdsGameTest {

    private PrefabIdsGameTest() {}

    @GameTest(template = "empty", batch = "prefab_ids")
    @PrefixGameTestTemplate(false)
    public static void theShippedPrefabsPartsHaveTheIdsTheirNamesGive(GameTestHelper helper) {
        List<ResourceLocation> shipped = PrefabLoader.list().stream()
                .filter(id -> id.getNamespace().startsWith(ESExamples.MOD_ID))
                .toList();
        assertTrue(helper, "there are prefabs to look at, " + shipped, shipped.size() > 1);
        for (ResourceLocation id : shipped) {
            ESObject tree = new PrefabFile(PrefabLoader.fileFor(id)).readTree();
            assertTrue(helper, id + " can be read", tree != null);
            same(helper, id.toString(), tree, ImportedIds.assign(tree, id.toString()));
        }
        helper.succeed();
    }

    private static void same(GameTestHelper helper, String at, ESObject shipped, ESObject named) {
        assertEq(helper, at + "'s id", named.uuid(), shipped.uuid());
        assertEq(helper, at + "'s components", ids(named), ids(shipped));
        for (int i = 0; i < shipped.childObjects().size(); i++) {
            ESObject child = shipped.childObjects().get(i);
            same(helper, at + "/" + child.name(), child, named.childObjects().get(i));
        }
    }

    private static List<String> ids(ESObject object) {
        return object.components().stream()
                .map((ESComponent component) -> component.type() + " " + component.id())
                .toList();
    }
}
