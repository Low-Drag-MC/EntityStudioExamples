package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.esexamples.ai_playground.gravity.Cue;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.FoeKind;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Wave;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** What the player is told for a moment: the words in the middle, what a kill was worth, and that a shot hit; and the sounds to it. */
final class Notices {

    /** What a kill was worth. */
    record Kill(int points, boolean fell, int until) {}

    /** Words in the middle of the picture, with less loud ones under them. */
    record Words(Component text, @Nullable Component under, int colour, int until) {}

    static final int PALE = 0xFFFFF4DC;
    static final int GOLD = 0xFFFFD27A;
    static final int RED = 0xFFFF6A54;

    private static final int BRIEF = 45;
    /** How many kills are listed at once. */
    private static final int KEPT = 5;
    /** The last beats of the break between two waves, counted, in ticks after it began. */
    private static final int[] COUNTS = {30, 50, 70};
    private static final String[] HINTS = {"first", "second", "third", "fourth", "last"};

    private final Deque<Kill> kills = new ArrayDeque<>();
    @Nullable
    private Words middle;
    private int now;
    private int hitUntil;
    private int healedUntil = -1;
    private int breakSince = -1;
    private boolean hitKilled;
    /** How many the last turn has killed, and until when that is worth saying. */
    private int atOnce;
    private int atOnceUntil;
    private float hurt;
    /** Which way the last harm came from, degrees to the right of ahead. */
    private float hurtFrom;

    void tick() {
        now++;
        hurt = Math.max(0f, hurt - 0.05f);
        if (middle != null && middle.until < now) {
            middle = null;
        }
        while (!kills.isEmpty() && kills.peekFirst().until < now) {
            kills.removeFirst();
        }
        if (breakSince >= 0) {
            for (int count : COUNTS) {
                if (now - breakSince == count) {
                    Effects.tell("count", 0.5f, 1f);
                }
            }
        }
    }

    void take(Cue cue, int who, float amount) {
        boolean mine = Minecraft.getInstance().player != null && Minecraft.getInstance().player.getId() == who;
        switch (cue) {
            case FOE_DIED -> killed((int) Math.abs(amount), amount < 0f, mine);
            case PANEL -> atOnce = 0;
            case READY -> {
                int wave = (int) amount;
                breakSince = now;
                if (wave > 1) {
                    Effects.tell("clear", 0.8f);
                }
                say(wave == 1 ? Paper.say("hud.ready", 1) : Paper.say("hud.clear"),
                        Paper.say("hud." + HINTS[Math.clamp(wave - 1, 0, HINTS.length - 1)]), PALE, 80);
            }
            case WAVE -> {
                int wave = (int) amount;
                breakSince = -1;
                Effects.tell("wave", 0.8f);
                boolean last = wave == Wave.ALL.size();
                say(last ? Paper.say("hud.general") : Paper.say("hud.wave_now", wave),
                        last ? Paper.say("hud.general_comes") : null, last ? RED : PALE, last ? 90 : 40);
            }
            case HELD_ON -> say(Paper.say("hud.held_on"), null, GOLD, 50);
            case CRACKED -> {
                boolean over = amount >= FoeKind.GENERAL.health();
                say(Paper.say(over ? "hud.breaks" : "hud.cracked"),
                        amount == FoeKind.GENERAL.health() - 1 ? Paper.say("hud.cracked_again") : null, GOLD, 45);
            }
            case WON -> {
                middle = null;
                Effects.tell("won", 0.9f);
            }
            case LOST -> {
                middle = null;
                Effects.tell("lost", 0.9f);
            }
            case PLAYER_DOWN -> {
                if (mine) {
                    say(Paper.say("hud.down"), Paper.say("hud.down_under"), RED, 80);
                }
            }
            default -> {}
        }
    }

    private void killed(int points, boolean fell, boolean mine) {
        if (points > 0) {
            kills.addLast(new Kill(points, fell, now + BRIEF));
            while (kills.size() > KEPT) {
                kills.removeFirst();
            }
        }
        if (fell) {
            atOnce++;
            atOnceUntil = now + 40;
            // each of a row a step higher
            Effects.tell("gravity_kill", 0.6f, (float) Math.pow(2, Math.min(atOnce - 1, 7) / 6.0));
        } else if (mine) {
            Effects.tell("kill", 0.55f);
        }
        if (mine) {
            hit(true);
        }
    }

    private void say(Component text, @Nullable Component under, int colour, int ticks) {
        middle = new Words(text, under, colour, now + ticks);
    }

    /** A shot of the player's own hit a foe. */
    void hit(boolean killed) {
        if (!hitKilled || hitUntil < now) {
            hitKilled = killed;
        }
        hitUntil = now + (killed ? 8 : 4);
    }

    void hurt(float damage, float fromRight) {
        hurt = Math.min(1f, hurt + 0.30f + damage / 40f);
        hurtFrom = fromRight;
    }

    void healed() {
        healedUntil = now + 14;
    }

    boolean isHealed() {
        return healedUntil >= now;
    }

    @Nullable
    Words middle() {
        return middle;
    }

    Deque<Kill> kills() {
        return kills;
    }

    /** How many the last turn has killed, 0 when that is long ago. */
    int atOnce() {
        return atOnceUntil >= now ? atOnce : 0;
    }

    boolean isHit() {
        return hitUntil >= now;
    }

    boolean isKill() {
        return hitKilled;
    }

    /** From 0 to 1. */
    float hurt() {
        return hurt;
    }

    float hurtFrom() {
        return hurtFrom;
    }
}
