package com.lowdragmc.esexamples.ai_playground.shop.client;

import com.lowdragmc.entitystudio.client.prefab.ComponentIcons;
import com.lowdragmc.entitystudio.client.prefab.UIProviders;
import com.lowdragmc.esexamples.ai_playground.shop.Customer;
import com.lowdragmc.esexamples.ai_playground.shop.ShopAct;
import com.lowdragmc.esexamples.ai_playground.shop.ShopComponent;
import com.lowdragmc.esexamples.ai_playground.shop.ShopExample;
import com.lowdragmc.esexamples.ai_playground.shop.ShopRoom;
import com.lowdragmc.esexamples.ai_playground.shop.Stock.Where;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Good;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * What a customer does with the keys while they walk about the shop: the using key asks for what the crosshair is on, or
 * steps up to the counter; sneaking and holding it takes a good off its shelf.
 */
public final class ShopClient {

    /** How far off one asks for something, talks to the keeper, or strikes at it. */
    private static final float ASKS = 8f;
    private static final float TALKS = 5f;
    private static final float STRIKES = 3.6f;
    /** Within this one belongs to a shop. */
    private static final double KNOWN = 24;
    /** How long after an errand its receipt is handed over, in ticks, to who is not at the counter. */
    private static final int HANDED = 36;

    enum Kind {
        GOOD,
        /** Where what one has under the arm stood. */
        PLACE,
        BELL,
        KEEPER
    }

    /** What is under the crosshair in a shop. */
    record Aim(ShopStage stage, Kind kind, @Nullable Good good, float far) {}

    @Nullable
    private static Aim aimed;
    /** The using key does one thing for each time it goes down. */
    private static boolean pressed;
    @Nullable
    private static Good reaching;
    private static int ended;

    private ShopClient() {}

    public static void init(IEventBus modBus) {
        ShopComponent.views = ShopStage::new;
        // after common setup, which registered the type the icon is for
        modBus.addListener(FMLClientSetupEvent.class, event -> event.enqueueWork(() -> {
            ComponentIcons.register(ShopExample.shop(), Parts.picture("owl"));
            UIProviders.register(ShopRoom.LIST, ShopHud::build);
            UIProviders.register(ShopRoom.BUBBLE, Bubble::build);
        }));
        NeoForge.EVENT_BUS.addListener(InputEvent.InteractionKeyMappingTriggered.class, ShopClient::onKey);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> onTick());
        // the camera at the counter stands where the customer does
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, RenderLivingEvent.Pre.class, event -> {
            LivingEntity body = event.getEntity();
            boolean own = body == Minecraft.getInstance().player;
            if (body instanceof Player && ShopStage.ALL.stream().anyMatch(stage -> stage.camera().hides(body, own))) {
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(RenderNameTagEvent.class, event -> {
            if (event.getEntity() == Minecraft.getInstance().player && ShopStage.ALL.stream().anyMatch(stage -> stage.camera().isSeen())) {
                event.setCanRender(TriState.FALSE);
            }
        });
    }

    /** The shop this player is in, or on an errand of; null when there is none near. */
    @Nullable
    static ShopStage nearest() {
        LocalPlayer player = Minecraft.getInstance().player;
        ShopStage best = null;
        double least = KNOWN;
        for (ShopStage stage : ShopStage.ALL) {
            Customer me = stage.me();
            double far = player == null ? KNOWN : stage.place().origin().distanceTo(player.position());
            if (me != null && me.shopping() != null && far < 3 * KNOWN) {
                return stage;
            }
            if (far < least) {
                least = far;
                best = stage;
            }
        }
        return best;
    }

    /** What this player has under the arm. */
    @Nullable
    static Good held(ShopStage stage) {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? null : stage.shop().stock().heldBy(player.getId());
    }

    @Nullable
    private static Aim aim() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ShopStage stage = nearest();
        if (player == null || stage == null || mc.screen != null || player.isSpectator() || player.isPassenger()) {
            return null;
        }
        Vec3 look = player.getEyePosition(1f);
        Vector3f eye = stage.place().local(look);
        Vector3f way = stage.place().local(look.add(player.getViewVector(1f))).sub(eye);
        float free = mc.hitResult == null || mc.hitResult.getType() != HitResult.Type.BLOCK
                ? Float.MAX_VALUE
                : (float) mc.hitResult.getLocation().distanceTo(look) + 0.2f;
        Aim best = null;
        Good held = held(stage);
        for (Good good : Good.values()) {
            Where where = stage.shop().stock().where(good);
            Vector3f at = switch (where) {
                case SHELF -> ShopRoom.shelf(good).at();
                case COUNTER -> ShopRoom.ON_COUNTER;
                default -> good == held ? ShopRoom.shelf(good).at() : null;
            };
            if (at != null) {
                Kind kind = good == held ? Kind.PLACE : where == Where.COUNTER ? Kind.KEEPER : Kind.GOOD;
                best = nearer(best, stage, kind, good, hit(eye, way, new Vector3f(at).add(0f, 0.2f, 0f), 0.36f), Math.min(free, ASKS));
            }
        }
        best = nearer(best, stage, Kind.BELL, null, hit(eye, way, new Vector3f(ShopRoom.BELL).add(0f, 0.1f, 0f), 0.2f), Math.min(free, TALKS));
        for (float high : new float[] {0.6f, 1.2f, 1.8f}) {
            best = nearer(best, stage, Kind.KEEPER, null, hit(eye, way, new Vector3f(stage.owl().at()).add(0f, high, 0f), 0.62f),
                    Math.min(free, TALKS));
        }
        if (best != null && !ShopRoom.isOpenBetween(eye, new Vector3f(eye).fma(best.far, way))) {
            return null;
        }
        return best;
    }

    @Nullable
    private static Aim nearer(@Nullable Aim best, ShopStage stage, Kind kind, @Nullable Good good, float far, float most) {
        return far < most && (best == null || far < best.far) ? new Aim(stage, kind, good, far) : best;
    }

    /** How far along a look it comes to a ball, or infinitely far. */
    private static float hit(Vector3f eye, Vector3f way, Vector3f middle, float radius) {
        Vector3f to = middle.sub(eye);
        float along = to.dot(way);
        float off = to.lengthSquared() - along * along;
        return along <= 0f || off > radius * radius ? Float.POSITIVE_INFINITY : along - (float) Math.sqrt(radius * radius - off);
    }

    private static void onKey(InputEvent.InteractionKeyMappingTriggered event) {
        Aim aim = aim();
        if (aim == null) {
            return;
        }
        if (event.isAttack()) {
            if (aim.kind == Kind.KEEPER && aim.good == null && aim.far < STRIKES) {
                event.setCanceled(true);
                event.setSwingHand(true);
                aim.stage.ask(ShopAct.Action.STRIKE);
            }
            return;
        }
        if (!event.isUseItem()) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        if (event.getHand() != InteractionHand.MAIN_HAND || pressed) {
            return;
        }
        pressed = true;
        event.setSwingHand(!use(aim));
    }

    /** Returns whether a hand is stretched out for as long as the key is held. */
    private static boolean use(Aim aim) {
        LocalPlayer player = Minecraft.getInstance().player;
        ShopStage stage = aim.stage;
        Customer me = stage.me();
        switch (aim.kind) {
            case PLACE -> {
                if (stage.shop().canPutBack(player)) {
                    stage.ask(ShopAct.Action.PUT_BACK);
                }
            }
            case BELL -> {
                stage.ask(ShopAct.Action.RING);
                CounterScreen.open(stage);
            }
            case KEEPER -> CounterScreen.open(stage);
            case GOOD -> {
                if (me == null || !me.isOnErrand()) {
                    CounterScreen.open(stage);
                } else if (player.isShiftKeyDown()) {
                    if (stage.shop().canReach(player, aim.good)) {
                        reaching = aim.good;
                        stage.ask(ShopAct.Action.REACH, aim.good.ordinal());
                        return true;
                    }
                } else {
                    stage.ask(ShopAct.Action.ASK, aim.good.ordinal());
                }
            }
        }
        return false;
    }

    private static void onTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || ShopStage.ALL.isEmpty()) {
            aimed = null;
            reaching = null;
            return;
        }
        aimed = aim();
        boolean down = mc.options.keyUse.isDown();
        pressed &= down;
        ShopStage stage = nearest();
        Customer me = stage == null ? null : stage.me();
        if (reaching != null) {
            boolean lets = !down || !mc.player.isShiftKeyDown() || aimed == null || aimed.good != reaching;
            if (stage == null || lets) {
                if (stage != null) {
                    stage.ask(ShopAct.Action.REACH, -1);
                }
                reaching = null;
            } else if (held(stage) == reaching) {
                reaching = null;
            }
        }
        for (ShopStage every : ShopStage.ALL) {
            for (Good good : Good.values()) {
                boolean on = aimed != null && aimed.stage == every && aimed.good == good;
                boolean wanted = every == stage && me != null && me.shopping() != null && me.shopping().wants(good)
                        && every.shop().stock().isOnShelf(good);
                every.ware(good).rim(on ? 1f : wanted ? 0.32f : 0f);
            }
        }
        // the errand is over: its receipt comes to where one is
        boolean over = me != null && me.shopping() != null && !me.shopping().isRunning();
        boolean busy = stage != null && (stage.shop().keeper().carried() == mc.player.getId() || stage.camera().isSeen());
        ended = over && !busy && mc.screen == null ? ended + 1 : 0;
        if (ended == HANDED) {
            CounterScreen.receipt(stage);
        }
    }

    /** What the keys do now, or null when nothing. */
    @Nullable
    static Component prompt(ShopStage stage) {
        Minecraft mc = Minecraft.getInstance();
        Aim aim = aimed;
        LocalPlayer player = mc.player;
        Customer me = stage.me();
        if (aim == null || aim.stage != stage || player == null || stage.shop().keeper().hunted() == player.getId()) {
            return null;
        }
        Component use = key("key.use");
        return switch (aim.kind) {
            case PLACE -> stage.shop().canPutBack(player) ? Parts.say("put_back", use) : null;
            case BELL, KEEPER -> Parts.say("talk", use);
            case GOOD -> {
                Component name = Words.good(aim.good.id());
                if (me == null || !me.isOnErrand()) {
                    yield Parts.say("only_looks", name, aim.good.price());
                }
                boolean reaches = stage.shop().canReach(player, aim.good);
                yield player.isShiftKeyDown()
                        ? reaches ? Parts.say("take", use, name) : null
                        : reaches ? Parts.say("ask_or_take", use, name, key("key.sneak")) : Parts.say("ask", use, name);
            }
        };
    }

    private static Component key(String name) {
        return Component.literal("[").append(Component.keybind(name)).append("]").withColor(0xA03A1C);
    }
}
