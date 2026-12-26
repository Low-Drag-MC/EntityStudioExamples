package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.esexamples.ai_playground.fishing.Place;
import com.lowdragmc.esexamples.ai_playground.fishing.Report;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fish;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Track;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** A fish just landed: it swings aboard on the line, is held up before who caught it, flops, and goes into the basket. */
final class Trophy {

    static final float SWINGS = 0.55f;
    static final float LASTS = 3.4f;

    final int who;
    private final FishLook fish;
    private final Vector3f from;
    private final Vector3f lip = new Vector3f();
    private final float size;
    @Nullable
    private final Effects.Cue cheer;
    private float age;
    private boolean flopped;

    /** @param cheer what is seen when it comes into the hand, or null */
    Trophy(Level level, Place place, int who, Kind kind, float size, Vector3f from, @Nullable Effects.Cue cheer) {
        this.cheer = cheer;
        this.who = who;
        this.size = size;
        this.from = new Vector3f(from);
        lip.set(from);
        fish = new FishLook(level, place, kind, 0);
        fish.hear(new Report.Told(0, Fish.Mood.FAST, size, new Track(0, from.x, from.y, from.z, 0f, 0f, 0f, 0f)), 0);
    }

    boolean isOver() {
        return age > LASTS;
    }

    /** Where the line holds it, while it does, and then a hand. */
    Vector3f mouth() {
        return lip;
    }

    /** Whether it is in a hand: off the line, and not in the basket yet. */
    boolean isHeld() {
        return age > SWINGS && age < LASTS - 0.35f;
    }

    boolean hangs() {
        return age < SWINGS + 0.35f;
    }

    /**
     * @param eye of who caught it, who looks along {@code yaw}
     * @param hand for who is seen by others: where they hold it by its lip; null for this client's own eyes
     */
    void frame(Vector3f eye, float yaw, @Nullable Vector3f hand, float seconds, Effects effects) {
        age += seconds;
        fish.frame(0, seconds);
        float far = 0.95f + 0.75f * fish.length();
        // broadside, its nose to the left; from a hand it hangs as steep as there is room under it
        float turned = yaw + (float) Math.PI / 2f;
        float up = hand == null ? 0f : (float) Math.asin(Math.min(0.95f, 0.8f / fish.length()));
        Vector3f held = hand == null
                ? new Vector3f(eye).add(far * (float) Math.sin(yaw), -0.16f - 0.06f * size, far * (float) Math.cos(yaw))
                : FishLook.nose(turned, up, fish.length()).negate().add(hand);
        float in = Math.clamp(age / SWINGS, 0f, 1f);
        in = in * in * (3f - 2f * in);
        Vector3f at = new Vector3f(from).lerp(held, in).add(0f, 1.1f * in * (1f - in) * 4f * 0.5f, 0f);
        float gone = Math.clamp((age - LASTS + 0.35f) / 0.35f, 0f, 1f);
        at.y -= 0.9f * gone * gone;
        if (!flopped && age > SWINGS) {
            flopped = true;
            fish.play("flop");
            effects.play(Effects.Cue.FLOPS, held);
            if (cheer != null) {
                effects.show(cheer, held, 0.5f + 0.7f * fish.length());
            }
        }
        float turn = yaw + (float) Math.PI / 2f * in;
        float nod = 0.9f * (1f - in) + up * in + 0.08f * (float) Math.sin(age * 9f);
        fish.show(at, turn, nod, 0.3f, seconds, 0f);
        lip.set(FishLook.nose(turn, nod, fish.length())).add(at);
    }

    void dress(Board board) {
        fish.dress(board);
    }

    void close() {
        fish.close();
    }
}
