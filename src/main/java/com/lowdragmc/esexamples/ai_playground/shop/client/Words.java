package com.lowdragmc.esexamples.ai_playground.shop.client;

import com.lowdragmc.esexamples.ai_playground.shop.ShopExample;
import com.lowdragmc.esexamples.ai_playground.shop.Speech;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** What the keeper says, letter by letter as it says it, and for a while after. */
final class Words {

    /** Letters in a tick, and how long they are read after the last, in ticks: some, and more for each letter. */
    private static final float SPEAKS = 1.5f;
    private static final int STAYS = 45;
    private static final float READS = 1.1f;

    private String text = "";
    private float said;
    private int left;
    private int count = -1;

    static Component good(String id) {
        return Component.translatable(ShopExample.NS + ".good." + id);
    }

    /** What was said before this client came is not said again. */
    void skip(@Nullable Speech speech) {
        count = speech == null ? -1 : speech.count();
    }

    /** Takes over what is new; returns whether something is. */
    boolean hear(@Nullable Speech speech) {
        if (speech == null || speech.count() == count) {
            return false;
        }
        count = speech.count();
        Object[] args = speech.args().stream()
                .map(arg -> arg.startsWith("@") ? good(arg.substring(1)) : arg)
                .toArray();
        text = Component.translatable(speech.line().key(speech.way()), args).getString();
        said = 0f;
        left = STAYS + Math.round(READS * text.length());
        return true;
    }

    void tick() {
        if (said < text.length()) {
            said = Math.min(text.length(), said + SPEAKS);
        } else if (left > 0) {
            left--;
        }
    }

    /** Whether there is anything to be read. */
    boolean isShown() {
        return !text.isEmpty() && (left > 0 || isSpoken());
    }

    /** Whether it still speaks. */
    boolean isSpoken() {
        return said < text.length();
    }

    /** How long it takes to say, in seconds. */
    float seconds() {
        return text.length() / SPEAKS / 20f;
    }

    /** What has been said of it. */
    String soFar() {
        return text.substring(0, (int) said);
    }

    String all() {
        return text;
    }
}
