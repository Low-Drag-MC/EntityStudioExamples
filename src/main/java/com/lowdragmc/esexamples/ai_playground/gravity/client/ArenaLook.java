package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ai_playground.gravity.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.KitComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Parts;
import com.lowdragmc.esexamples.ai_playground.gravity.RoomLook;
import com.lowdragmc.esexamples.ai_playground.gravity.Shown;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The room as this client has it: the light in it, its lanterns, what lies about in pieces, and what everything drawn in it
 * reads on its board. Which way things fall is a direction here, which swings over when the room turns.
 */
final class ArenaLook implements Shown {

    /** How fast a turn runs over the tiles, blocks/s, and how long that is to be seen. */
    private static final float WAVE_SPEED = 26f;
    private static final float WAVE_LASTS = 1.5f;
    private static final float STIFF = 60f;
    private static final float DAMP = 8f;

    /** The rooms this client sees. */
    private static final List<ArenaLook> ALL = new ArrayList<>();

    final ArenaComponent arena;
    final Board board;
    final Lights lights = new Lights();
    final Shards shards;
    final Effects effects;
    private final Show show;
    private final Lanterns lanterns;
    private final Music music = new Music();
    @Nullable
    private final ESObject inside;
    @Nullable
    private final ESObject outside;

    private final Vector3f falls;
    private final Vector3f swing = new Vector3f();
    private final float[] bright = new float[Side.values().length];
    private final List<float[]> bodies = new ArrayList<>();
    private Side down;
    private boolean charged = true;
    private float slosh;
    private float sinceTurn = 100f;
    private float grave;
    private float time;
    private final Vector3f waveFrom = new Vector3f();
    private float waveAge = WAVE_LASTS;
    private int waveColour;
    @Nullable
    private GeneralLook general;

    ArenaLook(ArenaComponent arena) {
        this.arena = arena;
        ESObject root = arena.owner().root();
        Mips.readAll();
        board = new Board(arena.hostEntity().getId());
        board.show(root);
        effects = new Effects(root.tree(), arena.level());
        shards = new Shards(arena, board, this::knock);
        show = new Show(this);
        down = arena.down();
        falls = new Vector3f(down.down());
        lanterns = new Lanterns(root, down.down());
        inside = root.findByName(Parts.INSIDE);
        outside = root.findByName(Parts.OUTSIDE);
        ALL.add(this);
    }

    /** The room {@code at} is in, null out of doors. */
    @Nullable
    static ArenaLook at(Vec3 at) {
        for (ArenaLook look : ALL) {
            if (Room.contains(look.arena.toRoom(new Vector3d(at.x, at.y, at.z)), -1.5)) {
                return look;
            }
        }
        return null;
    }

    Show show() {
        return show;
    }

    void general(@Nullable GeneralLook general) {
        this.general = general;
    }

    /** The General while they are in this room. */
    @Nullable
    GeneralLook general() {
        return general;
    }

    /** Something as thick as {@code radius} stands in the light of this frame, {@code at} in the level. */
    void body(Vector3d at, float radius) {
        Vector3d room = arena.toRoom(at);
        bodies.add(new float[] {(float) room.x, (float) room.y, (float) room.z, radius});
    }

    /** A turn runs out over the tiles from {@code from} in the level. */
    void wave(Vector3d from, Side to) {
        waveFrom.set(arena.toRoom(from));
        waveAge = 0f;
        waveColour = Parts.colour(to);
        bright[to.ordinal()] = 3.2f;
    }

    /** How far it is on the way from one turn to the next, from 0 to 1. */
    float charge() {
        float part = 20f * sinceTurn / ArenaComponent.RECHARGE;
        // long after the last turn it is not charged only while the next is on its way
        return arena.isCharged() ? 1f : part > 1.3f ? 0f : Math.min(1f, part);
    }

    void turned() {
        sinceTurn = 0f;
        shards.stir();
    }

    private void knock(Vector3d inRoom, float speed) {
        if (sinceKnock > 0.05f) {
            sinceKnock = 0f;
            effects.sound("shards", arena.toLevel(inRoom), Math.min(0.5f, speed * 0.035f));
        }
    }

    private float sinceKnock;

    @Override
    public void tick() {
        music.tick(this);
        invite();
        boolean ready = arena.isCharged();
        if (ready && !charged && arena.phase().isPlaying()) {
            Effects.tell("charged", 0.5f);
        }
        charged = ready;
    }

    /** Says to who stands outside and looks at it how to get in. */
    private void invite() {
        Minecraft game = Minecraft.getInstance();
        if (game.hitResult instanceof EntityHitResult hit
                && ESEntityRuntime.find(hit.getEntity(), ArenaComponent.class) == arena
                && ESEntityRuntime.find(game.player, KitComponent.class) == null) {
            game.gui.setOverlayMessage(Paper.say("hud.enter", game.options.keyUse.getTranslatedKeyMessage()), false);
        }
    }

    @Override
    public void frame(float seconds) {
        seconds = Math.min(seconds, 0.1f);
        time += seconds;
        sinceKnock += seconds;
        sinceTurn += seconds;
        waveAge += seconds;
        swingOver(seconds);
        panels(seconds);

        Vec3 origin = arena.origin();
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vector3d eyeInRoom = arena.toRoom(new Vector3d(eye.x, eye.y, eye.z));
        boolean within = Room.contains(eyeInRoom, -0.5);
        visible(inside, within);
        visible(outside, !within);

        float danger = general != null || arena.phase().isPlaying() && arena.wave() == 5 ? 1f : 0f;
        grave += (danger - grave) * Math.min(1f, seconds * 0.8f);
        board.set(RoomLook.Board.WHERE, (float) origin.x, (float) origin.y, (float) origin.z, 0f);
        board.set(RoomLook.Board.DOWN, new Vector3f(falls).normalize(), slosh);
        board.set(RoomLook.Board.NOW, down.ordinal(), charged ? 1f : 0f, grave, sinceTurn);
        float ran = waveAge / WAVE_LASTS;
        Vector3f dye = Colours.light(waveColour);
        board.set(RoomLook.Board.WAVE, waveFrom, waveAge * WAVE_SPEED);
        board.set(RoomLook.Board.WAVE_DYE, dye, ran >= 1f ? 0f : 1.5f * (1f - ran) * (1f - ran));
        board.set(RoomLook.Board.PANELS, bright[0], bright[1], bright[2], bright[3]);
        board.set(RoomLook.Board.PANELS_TOO, bright[4], bright[5], 0f, 0f);
        // the lanterns gutter as they are thrown about
        float gutter = 1f - 0.45f * (float) Math.exp(-sinceTurn * 3f) * (0.5f + 0.5f * (float) Math.sin(time * 41f));
        lanterns.frame(seconds, down.down(), bodies, gutter, board);
        shards.frame(seconds, down.down());
        show.frame(seconds);
        lights.frame(seconds, eyeInRoom, board);
        shadows(eyeInRoom);
        board.write();
    }

    private static void visible(@Nullable ESObject part, boolean seen) {
        if (part != null && part.isVisible() != seen) {
            part.setVisible(seen);
        }
    }

    private void swingOver(float seconds) {
        Side now = arena.down();
        if (now != down) {
            if (now == down.opposite()) {
                // straight through the middle would be no swing: a push to one side
                swing.add(now.down().y() != 0f ? new Vector3f(5f, 0f, 3f) : new Vector3f(0f, 5f, 0f));
            }
            down = now;
        }
        for (float left = seconds; left > 0f; left -= 0.01f) {
            float step = Math.min(left, 0.01f);
            Vector3f pull = new Vector3f(down.down()).sub(falls).mul(STIFF).fma(-DAMP, swing);
            swing.fma(step, pull);
            falls.fma(step, swing);
        }
        slosh += (Math.min(1f, swing.length() * 0.35f) - slosh) * Math.min(1f, seconds * (swing.length() > 1f ? 12f : 1.6f));
    }

    private void panels(float seconds) {
        for (Side side : Side.values()) {
            int i = side.ordinal();
            float wanted = !arena.phase().isPlaying()
                    ? 0.55f + 0.25f * (float) Math.sin(time * 1.3f + i)
                    : side == down ? 0.05f : charged ? 1f + 0.16f * (float) Math.sin(time * 3.2f + i) : 0.16f;
            float speed = bright[i] > wanted ? 2.4f : 7f;
            bright[i] += (wanted - bright[i]) * Math.min(1f, seconds * speed);
        }
    }

    private void shadows(Vector3d eye) {
        bodies.sort((a, b) -> Double.compare(eye.distanceSquared(a[0], a[1], a[2]), eye.distanceSquared(b[0], b[1], b[2])));
        int row = RoomLook.Board.BODY.row();
        for (int i = 0; i < RoomLook.BODIES; i++) {
            if (i < bodies.size()) {
                float[] body = bodies.get(i);
                board.set(row + i, body[0], body[1], body[2], body[3]);
            } else {
                board.set(row + i, 0f, 0f, 0f, 0f);
            }
        }
        bodies.clear();
    }

    @Override
    public void close() {
        ALL.remove(this);
        show.clear();
        shards.clear();
        music.stop();
        board.gone();
    }
}
