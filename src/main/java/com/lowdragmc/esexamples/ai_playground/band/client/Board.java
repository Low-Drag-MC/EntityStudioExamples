package com.lowdragmc.esexamples.ai_playground.band.client;

import com.lowdragmc.entitystudio.core.material.TextureBinding;
import com.lowdragmc.entitystudio.runtime.material.GameTextureSource;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.band.BandExample;
import com.lowdragmc.esexamples.ai_playground.band.StageLook;
import com.mojang.blaze3d.platform.GlStateManager;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

/** One stage's board: the numbers its materials read ({@link StageLook.Board}), as a picture one pixel high. */
final class Board extends AbstractTexture {

    private static final int WIDE = 32;

    private final ResourceLocation id;
    private final FloatBuffer numbers = BufferUtils.createFloatBuffer(WIDE * 4);
    private boolean made;

    Board(int stage) {
        id = BandExample.id("board/" + stage + ".png");
        Minecraft.getInstance().getTextureManager().register(id, this);
    }

    /** What is drawn by {@code tree} reads this board from now on. */
    void show(PrefabInstance tree) {
        List<MeshRendererBase> meshes = new ArrayList<>();
        tree.root().getComponentsInChildren(MeshRendererBase.class, meshes);
        TextureBinding binding = TextureBinding.of(new GameTextureSource(id, false));
        meshes.forEach(mesh -> mesh.setTextureParameterValueOnMaterials(StageLook.BOARD, binding));
    }

    void set(StageLook.Board row, float x, float y, float z, float w) {
        numbers.put(row.ordinal() * 4, x).put(row.ordinal() * 4 + 1, y).put(row.ordinal() * 4 + 2, z).put(row.ordinal() * 4 + 3, w);
    }

    void set(StageLook.Board row, Vector3f xyz, float w) {
        set(row, xyz.x, xyz.y, xyz.z, w);
    }

    void set(StageLook.Board row, int column, float number) {
        numbers.put(row.ordinal() * 4 + column, number);
    }

    /** Hands it all to the graphics card. */
    void write() {
        GlStateManager._bindTexture(getId());
        GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 4);
        numbers.rewind();
        if (!made) {
            made = true;
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA32F, WIDE, 1, 0, GL11.GL_RGBA, GL11.GL_FLOAT, numbers);
        } else {
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, WIDE, 1, GL11.GL_RGBA, GL11.GL_FLOAT, numbers);
        }
    }

    @Override
    public void load(ResourceManager resources) {
        // nothing of it is a file: it is written anew with the next frame
        made = false;
    }

    void gone() {
        Minecraft.getInstance().getTextureManager().release(id);
    }
}
