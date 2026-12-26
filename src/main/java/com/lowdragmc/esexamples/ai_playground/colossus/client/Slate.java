package com.lowdragmc.esexamples.ai_playground.colossus.client;

import com.lowdragmc.entitystudio.core.material.TextureBinding;
import com.lowdragmc.entitystudio.runtime.material.GameTextureSource;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.esexamples.ai_playground.colossus.ColossusExample;
import com.lowdragmc.esexamples.ai_playground.colossus.ValleyLook;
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

/** One valley's board: the numbers its materials read ({@link ValleyLook.Board}), as a picture one pixel high. */
final class Slate extends AbstractTexture {

    private static final int WIDE = ValleyLook.ROWS;

    private final ResourceLocation id;
    private final TextureBinding binding;
    private final FloatBuffer numbers = BufferUtils.createFloatBuffer(WIDE * 4);
    private boolean made;

    Slate(int arena) {
        id = ColossusExample.id("board/" + arena + ".png");
        binding = TextureBinding.of(new GameTextureSource(id, false));
        Minecraft.getInstance().getTextureManager().register(id, this);
    }

    /** What is drawn by {@code tree} stands in this valley from now on. */
    void show(ESObject tree) {
        List<MeshRendererBase> meshes = new ArrayList<>();
        tree.getComponentsInChildren(MeshRendererBase.class, meshes);
        meshes.forEach(mesh -> mesh.setTextureParameterValueOnMaterials(ValleyLook.BOARD, binding));
    }

    void set(int row, float x, float y, float z, float w) {
        numbers.put(row * 4, x).put(row * 4 + 1, y).put(row * 4 + 2, z).put(row * 4 + 3, w);
    }

    void set(ValleyLook.Board row, float x, float y, float z, float w) {
        set(row.row(), x, y, z, w);
    }

    void set(ValleyLook.Board row, Vector3f xyz, float w) {
        set(row.row(), xyz.x, xyz.y, xyz.z, w);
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
