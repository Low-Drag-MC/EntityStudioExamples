package com.lowdragmc.esexamples.ai_playground.shop.client;

import static com.lowdragmc.esexamples.ai_playground.shop.client.Parts.box;
import static com.lowdragmc.esexamples.ai_playground.shop.client.Parts.label;

import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.esexamples.ai_playground.shop.Customer;
import com.lowdragmc.esexamples.ai_playground.shop.ShopComponent;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.style.Stylesheet;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * What a customer sees while they walk about: their list, what the keys do with what they look at, and over the crosshair
 * the owl's eye, that opens as it grows suspicious.
 */
final class ShopHud {

    private static final int EYES = 10;
    private static final int RINGS = 17;

    private final ListCard list = new ListCard();
    private final UIElement eye = box("eye");
    private final UIElement ring = box("ring");
    private final Label warns = label("warns");
    private final UIElement warnsBox = box("warns_box", warns);
    private final Label prompt = label("prompt");
    private final UIElement promptBox = box("prompt_box", prompt);
    private int opens = -1;
    private int closes = -1;
    private int reached;
    private String told = "";
    private String warned = "";

    static UI build(ESComponent on) {
        ShopHud hud = new ShopHud();
        List.of(hud.eye, hud.ring, hud.warnsBox, hud.promptBox).forEach(part -> Parts.show(part, false));
        UIElement root = box("hud", box("corner", hud.list.card), box("middle", hud.warnsBox, hud.eye, hud.ring),
                box("under", hud.promptBox));
        root.layout(layout -> layout.widthPercent(100).heightPercent(100));
        root.addEventListener(UIEvents.TICK, event -> hud.tick());
        hud.tick();
        return UI.of(root, Stylesheet.parse(Parts.LSS + LSS));
    }

    private void tick() {
        ShopStage stage = ShopClient.nearest();
        Customer me = stage == null ? null : stage.me();
        list.show(me == null ? null : me.shopping());
        LocalPlayer player = Minecraft.getInstance().player;
        boolean hunted = stage != null && player != null && stage.shop().keeper().hunted() == player.getId();
        boolean carried = stage != null && player != null && stage.shop().keeper().carried() == player.getId();
        looks(me, hunted && !carried);
        reaches(me);
        says(stage, me, hunted, carried);
    }

    /** The eye: hidden while the owl thinks nothing of it. */
    private void looks(@Nullable Customer me, boolean hunted) {
        float level = me == null ? 0f : hunted ? 1f : me.suspected();
        boolean sneaks = me != null && me.isOnErrand() && Minecraft.getInstance().player.isShiftKeyDown();
        int now = level > 0.02f ? Math.clamp(Math.round(level * (EYES - 1)), 1, EYES - 1) : sneaks ? 0 : -1;
        if (now == opens) {
            return;
        }
        if (now > opens && opens >= 0 && now > 0 && (opens == 0 || now == EYES - 1)) {
            ListCard.pop(eye);
        }
        opens = now;
        if (Parts.show(eye, now >= 0)) {
            eye.style(style -> style.backgroundTexture(frame("eye", now, 128, 96)));
            Parts.toggle(eye, "asleep", now == 0);
        }
    }

    private void reaches(@Nullable Customer me) {
        reached = me != null && me.reaching() != null ? reached + 1 : 0;
        int now = reached == 0 ? -1 : Math.min(RINGS - 1, reached * (RINGS - 1) / ShopComponent.REACH_TICKS);
        if (now != closes) {
            closes = now;
            if (Parts.show(ring, now >= 0)) {
                ring.style(style -> style.backgroundTexture(frame("ring", now, 48, 48)));
            }
        }
    }

    private static SpriteTexture frame(String name, int number, int width, int height) {
        return Parts.picture(name).setSprite(number * width, 0, width, height);
    }

    private void says(@Nullable ShopStage stage, @Nullable Customer me, boolean hunted, boolean carried) {
        Component text = stage == null ? null : ShopClient.prompt(stage);
        String now = text == null ? "" : text.getString();
        if (!now.equals(told)) {
            told = now;
            Parts.show(promptBox, text != null);
            prompt.setValue(text == null ? Component.empty() : text);
        }
        String key = carried ? "" : hunted ? "run" : stage != null && ShopClient.held(stage) != null && me != null ? "get_out" : "";
        if (!key.equals(warned)) {
            warned = key;
            Parts.show(warnsBox, !key.isEmpty());
            Parts.toggle(warnsBox, "run", hunted);
            warns.setValue(key.isEmpty() ? Component.empty() : Parts.say(key));
        }
    }

    private static final String LSS = """
            .hud { width: 100%; height: 100%; }
            .corner { position: absolute; left: 5; top: 5; }
            .middle { position: absolute; left: 0; right: 0; top: 0; bottom: 50%; align-items: center; justify-content: flex-end; }
            .eye { width: 44; height: 33; margin-bottom: 14; }
            .eye.asleep { opacity: 0.55; }
            .ring { position: absolute; width: 24; height: 24; left: 50%; margin-left: -12; bottom: -12; }
            .warns_box { background: sdf(#c0221208, 6); height: 13; padding-horizontal: 8; justify-content: center; margin-bottom: 3; }
            .warns_box.run { background: sdf(#e0a02010, 6, 1, #ffffc860); height: 16; }
            .warns { text-color: #f6e4bc; adaptive-width: true; }
            .run .warns { font-size: 10; text-color: #fff6da; }
            .under { position: absolute; left: 0; right: 0; bottom: 50; align-items: center; }
            .prompt_box { background: sdf(#d0f3e6c6, 6, 1, #c07a5230); height: 15; padding-horizontal: 9; justify-content: center; }
            .prompt { adaptive-width: true; }
            """;
}
