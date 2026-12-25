package com.lowdragmc.esexamples.cinderfall.client;

import com.lowdragmc.entitystudio.client.prefab.UIProviders;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.esexamples.cinderfall.BowMoves;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.StarBowComponent;
import com.lowdragmc.lowdraglib2.gui.texture.SDFRectTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.mojang.blaze3d.platform.InputConstants;
import dev.vfyjxf.taffy.style.TaffyPosition;
import java.util.function.LongConsumer;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * The bow's crosshair: a dot, a ring round it that closes as the string is drawn and shines while a full arrow would be
 * a perfect one, and four ticks for a moment when an arrow hurts somebody. The dot is warm while it is on somebody. For
 * as long as a perfect dodge lets the next arrow be a counter the ring stays closed and shines; the edges of the screen
 * darken for a breath as it happens. While a place is being chosen, the buttons that take it and leave it are named.
 */
public final class Crosshair extends UIElement {

    private static final int COLD = 0xFFF2F6FF;
    private static final int WARM = 0xFFFFB070;
    private static final int SHINE = 0xFFFFE9A8;

    private static final float DOT = 2.5f;
    /** The ring's radius with the string slack and drawn in full, pixels. */
    private static final float OPEN = 13f;

    private static final float CLOSED = 4.5f;
    /** Seconds it opens again over once the string is let go. */
    private static final float OPENS = 0.18f;

    /** Radians a second it shines on and off while the next arrow is a counter. */
    private static final float PULSES = 16f;

    /** Off the bottom of the screen, over the bars. */
    private static final float ANSWERS_UP = 62f;

    private static final float ANSWERS_HEIGHT = 10f;

    private static final float MARK_SECONDS = 0.28f;
    private static final float MARK_LENGTH = 5f;

    private static long struckAt = Long.MIN_VALUE;
    private static boolean struckHard;

    @Nullable
    private final StarBowComponent bow;

    private static final ResourceLocation EDGES =
            ResourceLocation.fromNamespaceAndPath(CinderfallExample.NS, "textures/gui/xingqi_edges.png");

    /** How dark the edges get. */
    private static final float DARKENED = 0.8f;

    private final UIElement edges = new UIElement();
    private final UIElement ring = new UIElement();
    private final UIElement dot = new UIElement();
    private final UIElement[] marks = new UIElement[4];
    private final TextElement answers = new TextElement();
    private final LongConsumer onFrame = nanos -> frame();

    @Nullable
    private ModularUI followed;

    private float drawn;
    private long last;
    private float ringClosed = Float.NaN;
    private float ringShine = Float.NaN;
    private int dotColour;

    private Crosshair(@Nullable StarBowComponent bow) {
        this.bow = bow;
        layout(layout -> {
            layout.widthPercent(100);
            layout.heightPercent(100);
        });
        edges.layout(layout -> {
            layout.positionType(TaffyPosition.ABSOLUTE);
            layout.widthPercent(100);
            layout.heightPercent(100);
        });
        edges.style(style -> style.background(SpriteTexture.of(EDGES)));
        edges.setDisplay(false);
        addChildren(edges, ring, dot);
        centre(dot, DOT, DOT);
        for (int i = 0; i < marks.length; i++) {
            marks[i] = new UIElement();
            float turn = 45f + 90f * i;
            marks[i].transform(transform -> transform.rotation(turn));
            addChild(marks[i]);
        }
        answers.setText(Component.translatable(
                "es_examples_cinderfall.xingqi.place",
                InputConstants.getKey(BowMoves.SHOOT_KEY).getDisplayName(),
                InputConstants.getKey(BowMoves.FOCUS_KEY).getDisplayName()));
        answers.textStyle(style -> style.textAlignHorizontal(Horizontal.CENTER)
                .textAlignVertical(Vertical.CENTER)
                .fontSize(8f)
                .textShadow(true)
                .textColor(COLD));
        answers.layout(layout -> {
            layout.positionType(TaffyPosition.ABSOLUTE);
            layout.left(0);
            layout.right(0);
            layout.bottom(ANSWERS_UP);
            layout.height(ANSWERS_HEIGHT);
        });
        answers.setDisplay(false);
        addChild(answers);
        addEventListener(UIEvents.MUI_CHANGED, event -> follow(getModularUI()));
    }

    static void register() {
        UIProviders.register(BowMoves.CROSSHAIR, Crosshair::make);
    }

    private static UI make(ESComponent component) {
        return UI.of(new Crosshair(component.owner().getComponent(StarBowComponent.class)));
    }

    /** An arrow of this client's player has hurt somebody. */
    static void struck(boolean hard) {
        struckAt = Util.getMillis();
        struckHard = hard;
    }

    private void follow(@Nullable ModularUI ui) {
        if (followed == ui) {
            return;
        }
        if (followed != null) {
            followed.removeFrameCallback(onFrame);
        }
        followed = ui;
        if (ui != null) {
            ui.addFrameCallback(onFrame);
        }
    }

    private void frame() {
        if (bow == null) {
            return;
        }
        long now = Util.getMillis();
        float passed = Math.min(0.1f, (now - last) / 1000f);
        last = now;
        float held = bow.drawnFor();
        boolean counter = bow.mayCounter();
        float towards = counter ? 1f : Mth.clamp(held / BowMoves.FULL_AT, 0f, 1f);
        drawn = Math.max(drawn - passed / OPENS, towards);
        boolean perfect = held >= BowMoves.FULL_AT && held <= BowMoves.PERFECT_UNTIL;
        float shine = counter
                ? 0.6f + 0.4f * Mth.sin(now / 1000f * PULSES)
                : perfect ? 1f - (held - BowMoves.FULL_AT) / (BowMoves.PERFECT_UNTIL - BowMoves.FULL_AT) : 0f;
        ring(drawn * (2f - drawn), shine, counter || perfect);
        int middle = bow.isOnTarget() ? WARM : COLD;
        if (middle != dotColour) {
            dotColour = middle;
            dot.style(style -> style.background(new SDFRectTexture()
                    .setRadius(DOT / 2f)
                    .setStroke(0f)
                    .setColor(middle)
                    .setBorderColor(middle)));
        }
        float dark = BowView.phase() * DARKENED;
        edges.setDisplay(dark > 0f);
        if (dark > 0f) {
            edges.style(style -> style.opacity(dark));
        }
        marks(now);
        AbilitySystemComponent system = AbilitySystems.of(bow.hostEntity());
        answers.setDisplay(system != null && system.isGenericConfirmBound());
    }

    /** The ring, closed by so much and shining by so much; laid out anew only when it has changed. */
    private void ring(float closed, float shine, boolean shines) {
        if (closed == ringClosed && shine == ringShine) {
            return;
        }
        ringClosed = closed;
        ringShine = shine;
        float radius = Mth.lerp(closed, OPEN, CLOSED);
        centre(ring, 2f * radius, 2f * radius);
        ring.style(style -> style.background(new SDFRectTexture()
                .setRadius(radius)
                .setStroke(shines ? 1.6f : 1f)
                .setColor(faded(SHINE, 0.45f * shine))
                .setBorderColor(faded(shines ? SHINE : COLD, Mth.lerp(closed, 0.35f, 0.95f)))));
    }

    /** The four ticks of a hit: out from the middle, and gone. */
    private void marks(long now) {
        float t = struckAt == Long.MIN_VALUE ? 1f : (now - struckAt) / 1000f / MARK_SECONDS;
        for (int i = 0; i < marks.length; i++) {
            UIElement mark = marks[i];
            mark.setDisplay(t < 1f);
            if (t >= 1f) {
                continue;
            }
            float out = 1f - (1f - t) * (1f - t);
            float length = struckHard ? MARK_LENGTH * 1.5f : MARK_LENGTH;
            float away = (struckHard ? 5f : 4f) + 4f * out;
            double angle = Math.toRadians(45 + 90 * i);
            float x = (float) Math.cos(angle) * (away + length / 2f);
            float y = (float) Math.sin(angle) * (away + length / 2f);
            place(mark, length, struckHard ? 1.5f : 1f, x, y);
            int colour = faded(struckHard ? WARM : COLD, 1f - t * t);
            mark.style(style ->
                    style.background(new SDFRectTexture().setStroke(0f).setColor(colour).setBorderColor(colour)));
        }
    }

    private static void centre(UIElement element, float width, float height) {
        place(element, width, height, 0f, 0f);
    }

    /** {@code element} with its middle {@code x, y} off the middle of the screen. */
    private static void place(UIElement element, float width, float height, float x, float y) {
        element.layout(layout -> {
            layout.positionType(TaffyPosition.ABSOLUTE);
            layout.leftPercent(50);
            layout.topPercent(50);
            layout.marginLeft(x - width / 2f);
            layout.marginTop(y - height / 2f);
            layout.width(width);
            layout.height(height);
        });
    }

    private static int faded(int colour, float opacity) {
        return (Math.clamp((int) (255 * opacity), 0, 255) << 24) | (colour & 0xFFFFFF);
    }
}
