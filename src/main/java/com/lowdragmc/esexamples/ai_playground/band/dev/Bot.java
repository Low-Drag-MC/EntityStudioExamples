package com.lowdragmc.esexamples.ai_playground.band.dev;

import com.lowdragmc.esexamples.ai_playground.band.Player;
import com.lowdragmc.esexamples.ai_playground.band.client.BandStage;
import com.lowdragmc.esexamples.ai_playground.band.rules.Note;
import com.lowdragmc.lowdraglib2.uitest.input.InputDriver;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** Plays a show as well as it is told to, a key at a time, so that a scenario can look at one. */
public final class Bot {

    /** For how long a key is down that need not be held. */
    private static final double TAPS = 0.06;
    /** From when to when in the song it lets out the great croak, if that is ready. */
    private static final double CROAKS = 41;
    private static final double CROAKED = 60;
    private static final int[] KEYS = {GLFW.GLFW_KEY_D, GLFW.GLFW_KEY_F, GLFW.GLFW_KEY_J, GLFW.GLFW_KEY_K};

    @Nullable
    private static Bot now;

    private final Random random = new Random(7);
    /** How far off the beat it is, in seconds, and which part of the notes it does not see. */
    private final double loose;
    private double blind;
    /** Where it presses the keys of the keyboard, or null when it strikes the strings themselves. */
    @Nullable
    private final InputDriver keyboard;
    private final double[] down = new double[Note.LANES];
    private int next;
    private double off;
    private double last = -100;
    private double croaked;

    private Bot(double loose, double blind, @Nullable InputDriver keyboard) {
        this.loose = loose;
        this.blind = blind;
        this.keyboard = keyboard;
    }

    /** From now on, until {@link #leave}. */
    public static void play(double loose, double blind) {
        play(loose, blind, null);
    }

    static void play(double loose, double blind, @Nullable InputDriver keyboard) {
        leave();
        now = new Bot(loose, blind, keyboard);
        NeoForge.EVENT_BUS.register(now);
    }

    /** It sees no more notes from now on. */
    static void shutsEyes() {
        now.blind = 1;
    }

    private void press(BandStage stage, int lane, boolean on) {
        if (keyboard == null) {
            if (on) {
                stage.press(lane);
            } else {
                stage.release(lane);
            }
        } else if (on) {
            keyboard.keyDown(KEYS[lane], 0);
        } else {
            keyboard.keyUp(KEYS[lane], 0);
        }
    }

    public static void leave() {
        if (now != null) {
            NeoForge.EVENT_BUS.unregister(now);
            now = null;
        }
    }

    @SubscribeEvent
    public void onFrame(RenderFrameEvent.Pre event) {
        List<BandStage> all = BandStage.shown();
        BandStage stage = all.isEmpty() ? null : all.getFirst();
        Player me = stage == null || Minecraft.getInstance().player == null
                ? null : stage.stage().player(Minecraft.getInstance().player.getUUID());
        if (me == null) {
            return;
        }
        double time = stage.time();
        if (time < last - 1) {
            next = 0;
            croaked = 0;
            Arrays.fill(down, 0);
        }
        last = time;
        if (time > Math.max(CROAKS, croaked + 1) && time < CROAKED && blind < 1) {
            croaked = time;
            if (keyboard == null) {
                stage.croak();
            } else {
                keyboard.keyDown(GLFW.GLFW_KEY_SPACE, 0);
                keyboard.keyUp(GLFW.GLFW_KEY_SPACE, 0);
            }
        }
        for (int lane = 0; lane < Note.LANES; lane++) {
            if (down[lane] != 0 && time >= down[lane]) {
                down[lane] = 0;
                press(stage, lane, false);
            }
        }
        List<Note> notes = stage.stage().song().chart(me.level());
        while (next < notes.size() && time >= notes.get(next).at() + off) {
            Note note = notes.get(next++);
            off = loose * random.nextGaussian();
            if (random.nextDouble() < blind) {
                continue;
            }
            if (down[note.lane()] != 0) {
                press(stage, note.lane(), false);
            }
            press(stage, note.lane(), true);
            down[note.lane()] = note.isHeld() ? note.end() : time + TAPS;
        }
    }
}
