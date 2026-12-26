package com.lowdragmc.esexamples.ai_playground.tabletop.dev;

import com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph;
import com.lowdragmc.entitystudio.core.material.MaterialData;
import com.lowdragmc.entitystudio.gui.editor.importer.ImportIssue;
import com.lowdragmc.entitystudio.gui.editor.importer.ImportSettings;
import com.lowdragmc.entitystudio.gui.editor.importer.ImportedKind;
import com.lowdragmc.entitystudio.gui.editor.importer.PrefabBuilder;
import com.lowdragmc.entitystudio.gui.editor.importer.SourceCache;
import com.lowdragmc.entitystudio.gui.editor.importer.SourceModel;
import com.lowdragmc.entitystudio.gui.editor.resource.AssetLookup;
import com.lowdragmc.entitystudio.gui.editor.resource.ESShaderGraphResource;
import com.lowdragmc.entitystudio.gui.editor.resource.MaterialResource;
import com.lowdragmc.entitystudio.gui.editor.resource.SourceModelResource;
import com.lowdragmc.entitystudio.runtime.asset.AssetFile;
import com.lowdragmc.entitystudio.runtime.asset.AssetFolders;
import com.lowdragmc.entitystudio.runtime.asset.MaterialCodec;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ImportedIds;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.esexamples.ai_playground.tabletop.TabletopExample;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/** Writing the example's files where they are committed from. */
final class Files {

    private Files() {}

    /** {@code path} in the namespace's folder, written, as a reference. */
    static String write(String path, String type, CompoundTag data) {
        File file = AssetFolders.fileAt(TabletopExample.NS + "/" + path);
        if (!AssetFile.write(file, type, data)) {
            throw new IllegalStateException("could not write " + file);
        }
        AssetLookup.invalidate();
        return AssetFile.refFor(file);
    }

    static String graph(String name, ESShaderGraph graph) {
        return write(
                "material/" + name + ESShaderGraphResource.INSTANCE.getFileExtension(),
                ESShaderGraphResource.INSTANCE.getName(),
                ESShaderGraphResource.INSTANCE.serializeGraph(graph));
    }

    static String material(MaterialData material) {
        return write(
                "material/" + material.name() + ".es_material.nbt",
                MaterialResource.INSTANCE.getName(),
                MaterialCodec.write(material));
    }

    /** The prefab, its parts by the ids their names give: what a world has changed of one it keeps by those ids. */
    static void prefab(ResourceLocation id, ESObject root) {
        if (!PrefabLoader.write(id, ImportedIds.assign(root, id.toString()))) {
            throw new IllegalStateException("could not write the prefab " + id);
        }
    }

    /** {@code <name>.glb} of the namespace's sources, imported; the same folder for the same name from build to build. */
    static SourceModel imported(String name) {
        String folder = UUID.nameUUIDFromBytes((TabletopExample.NS + ":" + name).getBytes(StandardCharsets.UTF_8)).toString();
        SourceModel source = new SourceModel(name + ".glb", folder, ImportSettings.DEFAULT, TabletopExample.NS);
        var level = Minecraft.getInstance().level;
        var tag = SourceModelResource.INSTANCE.serializeResource(
                source, level == null ? RegistryAccess.EMPTY : level.registryAccess());
        write("model/" + name + ".es_source.nbt", SourceModelResource.INSTANCE.getName(), (CompoundTag) tag);
        var issues = SourceCache.ensureParsed(source).stream()
                .filter(issue -> issue.severity() != ImportIssue.Severity.INFO)
                .toList();
        if (!issues.isEmpty()) {
            throw new IllegalStateException("importing " + name + " reported " + issues);
        }
        AssetLookup.invalidate();
        return source;
    }

    /** The clips of an import, by the names they have in the model. */
    static Map<String, String> clips(SourceModel source) {
        Map<String, String> clips = new LinkedHashMap<>();
        for (File file : SourceCache.cached(
                SourceCache.cacheDir(source), ImportedKind.ANIMATION.folder, ".es_animation.nbt")) {
            clips.put(file.getName().replace(".es_animation.nbt", ""), AssetFile.refFor(file));
        }
        return clips;
    }

    /** The import's objects under a root called {@code name}, all of them in {@code material}. */
    static ESObject instance(SourceModel source, String name, String material) {
        ESObject root = PrefabBuilder.instantiate(new ESObject("made_under"), source);
        if (root == null) {
            throw new IllegalStateException("the import of " + name + " is empty");
        }
        root.setParent(null, false);
        root.setName(name);
        List<MeshRendererBase> meshes = new ArrayList<>();
        root.getComponentsInChildren(MeshRendererBase.class, meshes);
        for (MeshRendererBase mesh : meshes) {
            String[] slots = mesh.materials().clone();
            Arrays.fill(slots, material);
            mesh.setMaterials(slots);
        }
        return root;
    }
}
