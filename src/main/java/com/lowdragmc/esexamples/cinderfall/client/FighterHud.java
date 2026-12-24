package com.lowdragmc.esexamples.cinderfall.client;

import com.lowdragmc.entitystudio.client.prefab.UIProviders;
import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.runtime.combat.BarTrack;
import com.lowdragmc.entitystudio.runtime.combat.StatBar;
import com.lowdragmc.entitystudio.runtime.combat.StatBarElement;
import com.lowdragmc.entitystudio.runtime.combat.StatBarElement.VanillaColumn;
import com.lowdragmc.entitystudio.runtime.combat.StatBars;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.Fighters;
import com.lowdragmc.esexamples.cinderfall.Stamina;
import com.lowdragmc.esexamples.cinderfall.StaminaComponent;
import com.lowdragmc.lowdraglib2.gui.texture.ColorBorderTexture;
import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import dev.vfyjxf.taffy.style.TaffyPosition;
import java.util.function.LongConsumer;
import net.minecraft.Util;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * The HUD of whoever carries one of the example's weapons, out of EntityStudio's bars: health and hunger over the
 * hotbar, each where Minecraft has its own, and stamina across the whole of it over them, being what a fight is watched
 * by. The stamina bar shakes in a red frame when a dodge cannot be paid for; while the body is exhausted it is dull and
 * breathes, a mark in it where the body will be itself again.
 */
public final class FighterHud {

    /** Minecraft's hotbar either side of the middle of the screen; its columns of hearts and of food, a pixel overlap. */
    private static final int HOTBAR_HALF = 91;

    private static final int COLUMN = 81;
    /** From the bottom of the screen to the first row over the hotbar and the experience. */
    private static final int ROWS_BOTTOM = 30;

    private static final int ROW = 9;
    private static final int GAP = 1;
    private static final int STAMINA_ROW = 6;

    /** Stamina while the body is exhausted. */
    private static final StatBar SPENT = StatBar.ofAttributes(
            CinderfallExample.NS + ":stamina_spent", 0x8E7A5C, AttributeSets.STAMINA, AttributeSets.MAX_STAMINA);

    private FighterHud() {}

    static void register() {
        StatBars.register(SPENT);
        UIProviders.register(Fighters.HUD, FighterHud::make);
    }

    private static UI make(ESComponent component) {
        UIElement root = new UIElement();
        root.addChildren(
                row(new StatBarElement().setBar(StatBars.HEALTH.id()).setNumbers(true)
                        .setVanillaColumn(VanillaColumn.LEFT), -HOTBAR_HALF, COLUMN, ROWS_BOTTOM, ROW),
                row(new StatBarElement().setBar(StatBars.FOOD.id()).setNumbers(true).setMirrored(true)
                        .setVanillaColumn(VanillaColumn.RIGHT), HOTBAR_HALF - COLUMN, COLUMN, ROWS_BOTTOM, ROW),
                row(new StaminaRow(component.owner().getComponent(StaminaComponent.class)),
                        -HOTBAR_HALF, 2 * HOTBAR_HALF, ROWS_BOTTOM + ROW + GAP, STAMINA_ROW));
        return UI.of(root);
    }

    /** {@code element}, {@code left} of the middle of the screen, as wide and as high over its bottom as said. */
    private static UIElement row(UIElement element, int left, int width, int bottom, int height) {
        element.layout(layout -> {
            layout.positionType(TaffyPosition.ABSOLUTE);
            layout.leftPercent(50);
            layout.marginLeft(left);
            layout.width(width);
            layout.bottom(bottom);
            layout.height(height);
        });
        return element;
    }

    /** The stamina bar and what it says besides how much there is. */
    private static final class StaminaRow extends UIElement {

        /** Seconds it shakes and the frame round it fades over. */
        private static final float REFUSED = 0.45f;

        private static final float SHAKES = 3f;
        /** Radians a second: four times to and fro while it lasts. */
        private static final float SHAKING = 56f;
        /** Radians a second, and how dim it gets, while exhausted. */
        private static final float BREATHING = 9f;

        private static final float DIMMED = 0.55f;
        /** How much of the bar the trail covers at most while running. */
        private static final float RUN_TRAIL = 0.04f;

        private final StatBarElement bar = new StatBarElement()
                .setBar(StatBars.STAMINA.id())
                .setVanillaColumn(VanillaColumn.BOTH);
        private final UIElement frame = new UIElement();
        private final UIElement mark = new UIElement();
        private final LongConsumer onFrame = nanos -> frame();

        @Nullable
        private final StaminaComponent stamina;

        @Nullable
        private ModularUI followed;

        private boolean shaken;

        StaminaRow(@Nullable StaminaComponent stamina) {
            this.stamina = stamina;
            bar.layout(layout -> {
                layout.widthPercent(100);
                layout.heightPercent(100);
            });
            over(frame, 0f, 100f);
            frame.style(style -> style.overlayTexture(new ColorBorderTexture(-1, 0xFFFF5040)));
            over(mark, Stamina.RECOVERED / Stamina.MAX * 100f, 0f);
            mark.layout(layout -> layout.width(1));
            mark.style(style -> style.background(new ColorRectTexture(0xFFF2E6C8)));
            frame.setDisplay(false);
            mark.setDisplay(false);
            addChildren(bar, mark, frame);
            addEventListener(UIEvents.MUI_CHANGED, event -> follow(getModularUI()));
        }

        private static void over(UIElement element, float left, float width) {
            element.layout(layout -> {
                layout.positionType(TaffyPosition.ABSOLUTE);
                layout.leftPercent(left);
                layout.widthPercent(width);
                layout.heightPercent(100);
            });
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
            if (stamina == null) {
                return;
            }
            boolean shown = bar.isDisplayed();
            boolean exhausted = stamina.isExhausted();
            bar.setBar(exhausted ? SPENT.id() : StatBars.STAMINA.id());
            BarTrack track = bar.track();
            if (track != null && stamina.isRunning() && track.trail() - track.fill() > RUN_TRAIL) {
                // spent bit by bit, each bit holding the trail anew: it would stand where the run began
                bar.restart(track.fill() * track.max());
            }
            float breath = 0.5f + 0.5f * Mth.sin(Util.getMillis() / 1000f * BREATHING);
            bar.setFade(exhausted ? Mth.lerp(breath, DIMMED, 1f) : 1f);
            mark.setDisplay(shown && exhausted);

            float left = 1f - stamina.sinceRefused() / REFUSED;
            boolean shaking = shown && left > 0f;
            frame.setDisplay(shaking);
            if (shaking) {
                frame.style(style -> style.opacity(left));
                float to = SHAKES * left * Mth.sin(stamina.sinceRefused() * SHAKING);
                transform(transform -> transform.translate(to, 0f));
            } else if (shaken) {
                transform(transform -> transform.translate(0f, 0f));
            }
            shaken = shaking;
        }
    }
}
