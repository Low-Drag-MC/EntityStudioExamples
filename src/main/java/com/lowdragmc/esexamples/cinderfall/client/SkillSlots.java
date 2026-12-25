package com.lowdragmc.esexamples.cinderfall.client;

import com.lowdragmc.entitystudio.client.prefab.UIProviders;
import com.lowdragmc.entitystudio.core.ability.AbilitySpec;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent.EffectTime;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.esexamples.cinderfall.BladeEclipse;
import com.lowdragmc.esexamples.cinderfall.BladeMoves;
import com.lowdragmc.esexamples.cinderfall.BowMoves;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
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
import java.util.Locale;
import java.util.function.LongConsumer;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * A weapon's skills beside the hotbar, a slot each: its picture, its key, a shade that sinks as its cooldown runs out
 * with the seconds left on it, and a flash as it is ready again. One that cannot be paid for is dimmed.
 */
final class SkillSlots extends UIElement {

    private static final int SIZE = 22;
    private static final int GAP = 4;
    /** From the middle of the screen: past the hotbar, and where Minecraft shows what the other hand holds. */
    private static final int LEFT = 91 + 38;

    private static final int BOTTOM = 3;
    private static final float FLASH = 0.45f;

    private static final int FRAME_COOLING = 0x80788099;
    private static final int SHADE = 0xB0080A16;

    /** Its picture's name, the ability, and the key, as the screen names it. */
    private record Skill(String picture, String ability, String key) {}

    /** The colours of a weapon: the frames, what is flashed over them, and the letters. */
    private record Look(int frame, int flash, int letter) {}

    private static final Look COLD = new Look(0xFFB9C8F2, 0xFFE6EEFF, 0xFFDDE6FF);
    private static final Look CRIMSON = new Look(0xFFE58A84, 0xFFFFE4DC, 0xFFFFE2DC);

    private final ESComponent host;
    private final Slot[] slots;
    private final LongConsumer onFrame = nanos -> frame();

    @Nullable
    private ModularUI followed;

    private SkillSlots(ESComponent host, Look look, Skill... skills) {
        this.host = host;
        layout(layout -> {
            layout.widthPercent(100);
            layout.heightPercent(100);
        });
        slots = new Slot[skills.length];
        for (int i = 0; i < slots.length; i++) {
            slots[i] = new Slot(skills[i], look, i);
        }
        addChildren(slots);
        addEventListener(UIEvents.MUI_CHANGED, event -> follow(getModularUI()));
        addEventListener(UIEvents.TICK, event -> {
            AbilitySystemComponent system = AbilitySystems.of(host.hostEntity());
            for (Slot slot : slots) {
                slot.tick(system);
            }
        });
    }

    static void register() {
        UIProviders.register(BowMoves.SKILLS, component -> UI.of(new SkillSlots(
                component,
                COLD,
                new Skill("xingqi_hunt", BowMoves.HUNT, BowMoves.HUNT_KEY),
                new Skill("xingqi_rain", BowMoves.RAIN, BowMoves.RAIN_KEY))));
        UIProviders.register(BladeMoves.SKILLS, component -> UI.of(new SkillSlots(
                component, CRIMSON, new Skill("zuijin_eclipse", BladeEclipse.ID, BladeEclipse.KEY))));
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
        AbilitySystemComponent system = AbilitySystems.of(host.hostEntity());
        for (Slot slot : slots) {
            slot.frame(system);
        }
    }

    private static final class Slot extends UIElement {
        private final String ability;
        private final int frame;
        private final UIElement picture = new UIElement();
        private final UIElement shade = new UIElement();
        private final UIElement flash = new UIElement();
        private final TextElement seconds = new TextElement();

        private float shaded = -1f;
        private boolean cooling;
        private boolean affordable = true;
        private long readyAt = Long.MIN_VALUE;
        private String shown = "";

        Slot(Skill skill, Look look, int place) {
            ability = skill.ability();
            frame = look.frame();
            layout(layout -> {
                layout.positionType(TaffyPosition.ABSOLUTE);
                layout.leftPercent(50);
                layout.marginLeft(LEFT + place * (SIZE + GAP));
                layout.bottom(BOTTOM);
                layout.width(SIZE);
                layout.height(SIZE);
            });
            ResourceLocation image = ResourceLocation.fromNamespaceAndPath(
                    CinderfallExample.NS, "textures/gui/" + skill.picture() + ".png");
            within(picture, 1, 1);
            picture.style(style -> style.background(SpriteTexture.of(image)));
            shade.layout(layout -> {
                layout.positionType(TaffyPosition.ABSOLUTE);
                layout.left(1);
                layout.width(SIZE - 2);
                layout.bottom(1);
            });
            shade.style(style -> style.background(new ColorRectTexture(SHADE)));
            within(flash, 0, 0);
            flash.style(style -> style.background(new SDFRectTexture()
                    .setRadius(3f)
                    .setStroke(0f)
                    .setColor(look.flash())
                    .setBorderColor(look.flash())));
            within(seconds, 1, 1);
            seconds.setText("");
            seconds.textStyle(style -> style.textAlignHorizontal(Horizontal.CENTER)
                    .textAlignVertical(Vertical.CENTER)
                    .textShadow(true)
                    .fontSize(9f)
                    .textColor(0xFFFFFFFF));
            TextElement letter = new TextElement();
            letter.setText(InputConstants.getKey(skill.key()).getDisplayName().copy());
            letter.textStyle(style -> style.textAlignHorizontal(Horizontal.CENTER)
                    .textAlignVertical(Vertical.CENTER)
                    .fontSize(6.5f)
                    .textShadow(true)
                    .textColor(look.letter()));
            letter.layout(layout -> {
                layout.positionType(TaffyPosition.ABSOLUTE);
                layout.left(SIZE - 8);
                layout.top(SIZE - 8);
                layout.width(8);
                layout.height(8);
            });
            addChildren(picture, shade, seconds, flash, letter);
            shade.setDisplay(false);
            flash.setDisplay(false);
            framed();
        }

        private static void within(UIElement element, int left, int top) {
            element.layout(layout -> {
                layout.positionType(TaffyPosition.ABSOLUTE);
                layout.left(left);
                layout.top(top);
                layout.width(SIZE - 2 * left);
                layout.height(SIZE - 2 * top);
            });
        }

        private void framed() {
            int colour = cooling ? FRAME_COOLING : frame;
            style(style -> style.background(new SDFRectTexture()
                    .setRadius(3f)
                    .setStroke(1f)
                    .setColor(0xC0101426)
                    .setBorderColor(colour)));
        }

        private void tick(@Nullable AbilitySystemComponent system) {
            AbilitySpec spec = system == null ? null : system.abilityNamed(ability);
            boolean pays = spec == null
                    || system.isLocallyControlled()
                            && system.checkCostEffects(spec, system.costGameplayEffectOf(spec), null);
            if (pays != affordable) {
                affordable = pays;
                picture.style(style -> style.opacity(pays ? 1f : 0.4f));
            }
        }

        private void frame(@Nullable AbilitySystemComponent system) {
            AbilitySpec spec = system == null ? null : system.abilityNamed(ability);
            EffectTime left = spec == null ? EffectTime.NONE : system.cooldownTimeRemaining(spec.handle());
            boolean cools = left.remaining() > 0f && left.duration() > 0f;
            if (cools != cooling) {
                cooling = cools;
                readyAt = cools ? Long.MIN_VALUE : Util.getMillis();
                shade.setDisplay(cools);
                framed();
            }
            float share = cools ? Mth.clamp(left.remaining() / left.duration(), 0f, 1f) : 0f;
            if (cools && Math.abs(share - shaded) * SIZE > 0.05f) {
                shaded = share;
                shade.layout(layout -> layout.height(share * (SIZE - 2)));
            }
            String now = !cools
                    ? ""
                    : left.remaining() < 3f
                            ? String.format(Locale.ROOT, "%.1f", left.remaining())
                            : Integer.toString(Mth.ceil(left.remaining()));
            if (!now.equals(shown)) {
                shown = now;
                seconds.setText(Component.literal(now));
            }

            float t = readyAt == Long.MIN_VALUE ? 1f : (Util.getMillis() - readyAt) / 1000f / FLASH;
            flash.setDisplay(t < 1f);
            if (t < 1f) {
                flash.style(style -> style.opacity(0.75f * (1f - t) * (1f - t)));
            }
        }
    }
}
