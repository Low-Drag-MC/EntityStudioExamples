package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import com.lowdragmc.entitystudio.core.material.TextureBinding;
import com.lowdragmc.entitystudio.runtime.material.GameTextureSource;
import com.lowdragmc.esexamples.ai_playground.tabletop.TabletopExample;
import com.mojang.blaze3d.platform.GlStateManager;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

/** A picture that is written while the game runs, for the materials of one board to read. */
abstract class Slate extends AbstractTexture {

    private final ResourceLocation id;
    final TextureBinding binding;
    final int wide;
    final int high;
    private boolean made;

    Slate(String name, int board, int wide, int high) {
        id = TabletopExample.id("board/" + board + "/" + name + ".png");
        binding = TextureBinding.of(new GameTextureSource(id, false));
        this.wide = wide;
        this.high = high;
        Minecraft.getInstance().getTextureManager().register(id, this);
    }

    /** Hands it all to the graphics card. */
    final void write() {
        GlStateManager._bindTexture(getId());
        GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 1);
        content().rewind();
        send(!made);
        made = true;
        GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 4);
    }

    abstract Buffer content();

    abstract void send(boolean first);

    final void filtered(int filter) {
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
    }

    @Override
    public void load(ResourceManager resources) {
        // nothing of it is a file: it is written anew with the next frame
        made = false;
    }

    void gone() {
        Minecraft.getInstance().getTextureManager().release(id);
    }

    /** Rows of four numbers, beside one another. */
    static final class Numbers extends Slate {

        private final FloatBuffer numbers;

        Numbers(String name, int board, int rows) {
            super(name, board, rows, 1);
            numbers = BufferUtils.createFloatBuffer(rows * 4);
        }

        void set(int row, float x, float y, float z, float w) {
            numbers.put(row * 4, x).put(row * 4 + 1, y).put(row * 4 + 2, z).put(row * 4 + 3, w);
        }

        @Override
        Buffer content() {
            return numbers;
        }

        @Override
        void send(boolean first) {
            if (first) {
                filtered(GL11.GL_NEAREST);
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA32F, wide, 1, 0, GL11.GL_RGBA, GL11.GL_FLOAT, numbers);
            } else {
                GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, wide, 1, GL11.GL_RGBA, GL11.GL_FLOAT, numbers);
            }
        }
    }

    /** Bytes, one or four at each place, smooth in between. */
    static final class Greys extends Slate {

        final ByteBuffer greys;
        private final boolean four;
        /** How many times half as large it is there too, for who wants to know what is usual round a place. */
        private final int halved;

        Greys(String name, int board, int wide, int high, boolean four, int halved) {
            super(name, board, wide, high);
            this.four = four;
            this.halved = halved;
            greys = BufferUtils.createByteBuffer(wide * high * (four ? 4 : 1));
        }

        @Override
        Buffer content() {
            return greys;
        }

        @Override
        void send(boolean first) {
            int parts = four ? GL11.GL_RGBA : GL11.GL_RED;
            if (first) {
                filtered(GL11.GL_LINEAR);
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, four ? GL11.GL_RGBA8 : GL30.GL_R8, wide, high, 0, parts, GL11.GL_UNSIGNED_BYTE, greys);
            } else {
                GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, wide, high, parts, GL11.GL_UNSIGNED_BYTE, greys);
            }
            if (halved > 0) {
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, halved);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
                GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
            }
        }
    }
}
