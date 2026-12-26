package com.lowdragmc.esexamples.ai_playground.shop.client;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.FrameTime;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.shop.Customer;
import com.lowdragmc.esexamples.ai_playground.shop.Deal;
import com.lowdragmc.esexamples.ai_playground.shop.Keeper;
import com.lowdragmc.esexamples.ai_playground.shop.Place;
import com.lowdragmc.esexamples.ai_playground.shop.ShopAct;
import com.lowdragmc.esexamples.ai_playground.shop.ShopComponent;
import com.lowdragmc.esexamples.ai_playground.shop.ShopLook;
import com.lowdragmc.esexamples.ai_playground.shop.ShopRoom;
import com.lowdragmc.esexamples.ai_playground.shop.Stock;
import com.lowdragmc.esexamples.ai_playground.shop.Stock.Where;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Good;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Haggle.Answer;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Shopping;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A shop as this client shows it: the keeper, the goods in whose hands they are, what is heard, and this player's eye in it. */
public final class ShopStage implements ShopComponent.View {

    /** The shops that are shown here now. */
    static final List<ShopStage> ALL = new ArrayList<>();

    /** How far round and how far up a good is lifted off the counter to be looked at. */
    private static final float LIFTS = 0.30f;
    /** The middle of a good over its foot. */
    private static final float MIDDLE = 0.20f;
    private static final float SPLASHES = 2.4f;
    /** How far the sign beside the door is turned round when the shop is shut. */
    private static final float SHUT = (float) Math.PI;

    private final ShopComponent shop;
    private final Level level;
    private final Place place;
    private final Effects effects;
    private final ShopCamera camera;
    private final Owl owl;
    private final Bubble bubble;
    private final Words words = new Words();
    private final Map<Good, Ware> wares = new EnumMap<>(Good.class);
    private final Tune ambience = new Tune("ambience", SoundSource.AMBIENT);
    private final Tune music = new Tune("music_shop", SoundSource.MUSIC);
    private final Tune chase = new Tune("music_chase", SoundSource.MUSIC);

    private final ESObject bell;
    private final ESObject candle;
    private final ESObject flame;
    private final ESObject sign;
    private final List<MeshRendererBase> water = new ArrayList<>();

    private int rings;
    private float swings;
    private float splash = SPLASHES;
    private int falls = -1;
    private float candleHigh = 1f;
    private float signTurned;
    private int carried = -1;
    private Keeper.Dive dive = Keeper.Dive.NONE;
    private int answers;

    // what this player has on the counter before them: turned by hand
    private float turnedBy;
    private float tippedBy;
    private float lifted;
    private boolean turns;

    /** This player's errand as it was a tick ago. */
    @Nullable
    private Shopping.State state;
    private int strikes;
    private float suspected;
    private int time;

    ShopStage(ShopComponent shop) {
        this.shop = shop;
        PrefabInstance house = shop.owner().root().tree();
        level = shop.level();
        place = shop.place();
        effects = new Effects(house, level);
        camera = new ShopCamera(level, place);
        owl = new Owl(level, place, shop.keeper(), effects);
        bubble = new Bubble(owl.bubble());
        for (Good good : Good.values()) {
            wares.put(good, new Ware(level, place, good, shop.stock().where(good), shop.stock().holder(good)));
        }
        bell = house.root().findByName("bell");
        candle = house.root().findByName("candle");
        flame = house.root().findByName("Flame");
        sign = house.root().findByName("sign");
        house.root().findByName("water").getComponentsInChildren(MeshRendererBase.class, water);
        // all that has been before is no news
        rings = shop.rings();
        words.skip(shop.keeper().speech());
        answers = shop.deal() == null ? 0 : shop.deal().count();
        carried = shop.keeper().carried();
        dive = shop.keeper().dive();
        Customer me = me();
        Shopping shopping = me == null ? null : me.shopping();
        state = shopping == null ? null : shopping.state();
        strikes = shopping == null ? 0 : shopping.strikes();
        suspected = me == null ? 0f : me.suspected();
        candleHigh = candle(shopping);
        // turned at the first frame
        signTurned = isShut(state) ? SHUT - 1e-3f : 0f;
        ALL.add(this);
    }

    /** How high the candle on the counter is, as a part of a new one. */
    private static float candle(@Nullable Shopping shopping) {
        return shopping == null ? 1f : Math.max(0.04f, shopping.candle());
    }

    private static boolean isShut(@Nullable Shopping.State state) {
        return state == Shopping.State.CLOSED || state == Shopping.State.BARRED;
    }

    /** The shops shown here now. */
    public static List<ShopStage> shown() {
        return List.copyOf(ALL);
    }

    public ShopComponent shop() {
        return shop;
    }

    Place place() {
        return place;
    }

    Effects effects() {
        return effects;
    }

    ShopCamera camera() {
        return camera;
    }

    Owl owl() {
        return owl;
    }

    Words words() {
        return words;
    }

    Ware ware(Good good) {
        return wares.get(good);
    }

    /** Where the place of {@code good} that may be flawed is now, or null. */
    @Nullable
    public Vec3 spot(Good good, int spot) {
        return wares.get(good).spot(spot);
    }

    @Nullable
    static LocalPlayer self() {
        return Minecraft.getInstance().player;
    }

    /** What the shop knows of this player, or null. */
    @Nullable
    Customer me() {
        LocalPlayer player = self();
        return player == null ? null : shop.customer(player);
    }

    /** This player's haggling, or null. */
    @Nullable
    Deal deal() {
        Deal deal = shop.deal();
        LocalPlayer player = self();
        return deal != null && player != null && deal.customer() == player.getId() ? deal : null;
    }

    /** Asks the server for something. */
    void ask(ShopAct.Action action, int number) {
        Entity host = shop.hostEntity();
        // the counter says goodbye as it closes, also when it closes because the shop or the world is gone
        if (host != null && Minecraft.getInstance().getConnection() != null) {
            PacketDistributor.sendToServer(new ShopAct(host.getId(), action, number));
        }
    }

    void ask(ShopAct.Action action) {
        ask(action, 0);
    }

    /** Whether the good on the counter is turned over in this player's hands. */
    void turns(boolean turns) {
        this.turns = turns;
        camera.closeUp(turns);
        if (turns) {
            effects.tell("goods_turn", 0.5f);
        }
    }

    /** Where the middle of what is on the counter is now, in the shop. */
    Vector3f middle() {
        return new Vector3f(ShopRoom.ON_COUNTER).add(0f, MIDDLE + LIFTS * lifted, 0.12f * lifted);
    }

    void turnBy(float round, float over) {
        turnedBy += round;
        tippedBy = Math.clamp(tippedBy + over, -1.3f, 1.3f);
    }

    // ---- every tick

    @Override
    public void tick() {
        time++;
        owl.tick();
        goods();
        speaks();
        haggles();
        if (rings != shop.rings()) {
            rings = shop.rings();
            swings = 1f;
            effects.sound("counter_bell", place.world(ShopRoom.BELL), 1f);
        }
        hunts();
        mine();
        hears();
        owl.world(0f);
    }

    private void goods() {
        Stock stock = shop.stock();
        boolean carries = false;
        for (Ware ware : wares.values()) {
            Where to = stock.where(ware.good);
            int holder = stock.holder(ware.good);
            carries |= to == Where.KEEPER;
            if (to != ware.where() || holder != ware.holder()) {
                goes(ware, ware.where(), to, holder);
                ware.moves(to, holder);
            }
            ware.flawed(stock.flaw(ware.good));
        }
        owl.carries(carries);
    }

    private void goes(Ware ware, Where from, Where to, int holder) {
        Vec3 at = ware.world();
        LocalPlayer player = self();
        boolean mine = player != null && (holder == player.getId() || ware.holder() == player.getId());
        switch (to) {
            case KEEPER, THIEF -> effects.sound("goods_take", at, to == Where.THIEF ? 0.4f : 0.9f);
            case COUNTER -> {
                effects.sound("goods_put", place.world(ShopRoom.ON_COUNTER), 1f);
                turnedBy = 0f;
                tippedBy = 0f;
            }
            case SHELF -> {
                effects.sound("goods_put", place.world(ShopRoom.shelf(ware.good).at()), 0.7f);
                if (from == Where.GONE) {
                    effects.play("poof", place.world(new Vector3f(ShopRoom.shelf(ware.good).at()).add(0f, 0.2f, 0f)), 0.7f);
                }
            }
            case GONE -> {
                effects.play("poof", at);
                if (from == Where.THIEF && mine) {
                    effects.tell("got_one", 0.9f);
                    effects.tell("safe", 0.6f);
                }
            }
        }
    }

    private void speaks() {
        if (words.hear(shop.keeper().speech())) {
            owl.talk(words.seconds());
        }
        words.tick();
        if (words.isSpoken() && time % 3 == 0) {
            effects.sound("talk", owl.world(1.6f), 0.55f, 0.92f + 0.22f * effects.random().nextFloat());
        }
        bubble.show(words, !CounterScreen.isOpenAt(this));
    }

    private void haggles() {
        Deal deal = shop.deal();
        if (deal == null) {
            answers = 0;
            return;
        }
        if (deal.count() == answers) {
            return;
        }
        answers = deal.count();
        Vec3 over = place.world(new Vector3f(ShopRoom.ON_COUNTER).add(0f, 0.45f, 0f));
        if (deal.answer() == Answer.SOLD) {
            effects.sound(deal.ask() >= 24 ? "coins_big" : "coins", place.world(ShopRoom.COINS), 1f);
            effects.play("sold", over);
            if (deal() != null) {
                effects.tell("got_one", 0.8f);
            }
        } else if (deal.answer() == Answer.FLATTERED) {
            effects.play("flattered", owl.world(1.9f));
        }
    }

    /** The owl on the wing after somebody, and what becomes of them. */
    private void hunts() {
        Keeper keeper = shop.keeper();
        LocalPlayer player = self();
        if (keeper.dive() != dive) {
            dive = keeper.dive();
            if (dive == Keeper.Dive.AIMS) {
                effects.play("aim", place.world(new Vector3f(keeper.aim()).add(0f, 0.06f, 0f)));
                effects.sound("screech", owl.world(1f), 0.8f, 1.15f);
            } else if (dive == Keeper.Dive.COMES) {
                effects.sound("whoosh_dive", owl.world(0.5f), 1f);
            }
        }
        if (keeper.carried() != carried) {
            // it may have lost them on the way
            boolean lands = keeper.carried() < 0 && Math.hypot(owl.at().x - ShopRoom.TROUGH.x, owl.at().z - ShopRoom.TROUGH.z) < 3.5f;
            if (keeper.carried() >= 0) {
                effects.sound("grab", owl.world(0f), 1f);
                effects.play("feathers", owl.world(0.2f), 1.2f);
                effects.shake(owl.world(0f), 1f);
            } else if (lands) {
                // it takes them so long to fall
                falls = 9;
            }
            if (player != null && (keeper.carried() == player.getId() || carried == player.getId())) {
                camera.follow(keeper.carried() < 0 ? null : owl.at(), lands);
            }
            carried = keeper.carried();
        }
        if (falls >= 0 && falls-- == 0) {
            Vec3 in = place.world(ShopRoom.TROUGH);
            splash = 0f;
            effects.play("splash", in);
            effects.sound("trough_splash", in, 1f);
            effects.shake(in, 0.8f);
        }
        if (splash > 0.6f && splash < SPLASHES && time % 9 == 0) {
            effects.sound("drip", place.world(ShopRoom.TROUGH), 0.5f);
        }
        if (player != null && keeper.hunted() == player.getId() && keeper.carried() < 0 && time % 16 == 0) {
            effects.tell("heart_beat", 0.6f);
        }
    }

    /** What happens to this player's own errand. */
    private void mine() {
        Customer me = me();
        Shopping shopping = me == null ? null : me.shopping();
        Shopping.State now = shopping == null ? null : shopping.state();
        if (now != state) {
            if (now == Shopping.State.RUNNING) {
                effects.tell("errand_begin", 0.8f);
            } else if (now == Shopping.State.WON) {
                effects.tell("errand_won", 0.9f);
                effects.play("won", place.world(new Vector3f(0f, 2.6f, -1.4f)));
            } else if (now != null) {
                effects.tell("errand_lost", 0.9f);
                if (now == Shopping.State.CLOSED) {
                    effects.sound("candle_out", place.world(ShopRoom.CANDLE), 1f);
                }
            }
            if (isShut(now) != isShut(state)) {
                effects.sound("sign_flip", place.world(new Vector3f(0f, 3.4f, 6.4f)), 0.9f);
            }
            state = now;
        }
        int struck = shopping == null ? 0 : shopping.strikes();
        if (struck > strikes) {
            effects.tell("stamp", 0.9f);
        }
        strikes = struck;
        float level = me == null ? 0f : me.suspected();
        if (level > 0.05f && suspected <= 0.05f) {
            effects.tell("noticed", 0.6f);
        } else if (level <= 0.05f && suspected > 0.05f && shop.keeper().hunted() < 0) {
            effects.tell("safe", 0.5f);
        }
        suspected = level;
    }

    private void hears() {
        LocalPlayer player = self();
        if (player == null) {
            return;
        }
        Vector3f at = place.local(player.position());
        float far = (float) Math.hypot(at.x, at.z);
        boolean hunted = shop.keeper().hunted() == player.getId();
        float in = Math.clamp((ShopRoom.OUTSIDE + 5f - far) / 5f, 0f, 1f);
        ambience.loud(0.6f * Math.clamp((26f - far) / 14f, 0f, 1f));
        music.loud(hunted || state != null && state != Shopping.State.RUNNING ? 0f : 0.42f * in);
        chase.loud(hunted ? 0.6f : 0f);
    }

    // ---- every frame

    @Override
    public void frame(float seconds) {
        owl.frame(seconds);
        lifted += Math.clamp((turns ? 1f : 0f) - lifted, -3.5f * seconds, 3.5f * seconds);
        if (!turns) {
            turnedBy -= turnedBy * Math.min(1f, 6f * seconds);
            tippedBy -= tippedBy * Math.min(1f, 6f * seconds);
        }
        for (Ware ware : wares.values()) {
            ware.frame(seconds, pose(ware));
        }
        moves(seconds);
        LocalPlayer player = self();
        if (player != null && carried == player.getId()) {
            camera.follow(owl.at(), false);
        }
        camera.watch(owl.at(), seconds);
        camera.frame(seconds);
    }

    @Nullable
    private Ware.Pose pose(Ware ware) {
        return switch (ware.where()) {
            case SHELF -> {
                ShopRoom.Spot spot = ShopRoom.shelf(ware.good);
                yield new Ware.Pose(spot.at(), new Quaternionf().rotationY(spot.yaw()), 1f);
            }
            case KEEPER -> new Ware.Pose(owl.load(), new Quaternionf().rotationY(owl.yaw()), 1f);
            case COUNTER -> onCounter();
            case THIEF -> underArm(ware.holder());
            case GONE -> null;
        };
    }

    /** It faces the customer, turned over by their hand about its middle. */
    private Ware.Pose onCounter() {
        boolean own = deal() != null;
        float up = own ? lifted * lifted * (3f - 2f * lifted) : 0f;
        Quaternionf round = new Quaternionf();
        if (own) {
            round.rotateX(tippedBy).rotateY(turnedBy);
        }
        round.rotateY((float) Math.PI);
        Vector3f middle = new Vector3f(ShopRoom.ON_COUNTER).add(0f, MIDDLE + LIFTS * up, 0.12f * up);
        return new Ware.Pose(middle.sub(round.transform(new Vector3f(0f, MIDDLE, 0f))), round, 1f);
    }

    @Nullable
    private Ware.Pose underArm(int holder) {
        if (!(level.getEntity(holder) instanceof LivingEntity thief)) {
            return null;
        }
        float partial = FrameTime.partialTicks();
        boolean own = thief == self() && Minecraft.getInstance().options.getCameraType().isFirstPerson() && !camera.isSeen();
        Quaternionf turned;
        Vec3 at;
        float scale;
        if (own) {
            // carried low before one's own eyes
            turned = new Quaternionf()
                    .rotateY((float) Math.PI - thief.getViewYRot(partial) * Mth.DEG_TO_RAD)
                    .rotateX(-thief.getViewXRot(partial) * Mth.DEG_TO_RAD);
            Vector3f before = turned.transform(new Vector3f(0.40f, -0.46f, -0.78f));
            at = thief.getEyePosition(partial).add(before.x, before.y, before.z);
            // its label towards them
            turned.rotateY((float) Math.PI + 0.5f);
            scale = 0.62f;
        } else {
            turned = new Quaternionf().rotateY((float) Math.PI - Mth.rotLerp(partial, thief.yBodyRotO, thief.yBodyRot) * Mth.DEG_TO_RAD);
            float high = thief.isCrouching() ? 0.62f : 0.80f;
            Vector3f beside = turned.transform(new Vector3f(0.36f, high, -0.22f));
            at = thief.getPosition(partial).add(beside.x, beside.y, beside.z);
            scale = 0.8f;
        }
        return new Ware.Pose(place.local(at), new Quaternionf(place.turned()).conjugate().mul(turned), scale);
    }

    /** The bell, the candle, the sign and the water. */
    private void moves(float seconds) {
        if (swings > 0f) {
            swings = Math.max(0f, swings - 0.9f * seconds);
            float now = swings * swings * 13f * (float) Math.sin(swings * 42f);
            bell.transform().localRotation(new Quaternionf().rotationXYZ(
                    (float) Math.toRadians(now), 0f, (float) Math.toRadians(now * 0.6f)));
        }
        Customer me = me();
        Shopping shopping = me == null ? null : me.shopping();
        candleHigh += (candle(shopping) - candleHigh) * Math.min(1f, 3f * seconds);
        candle.transform().localScale(1f, candleHigh, 1f);
        flame.transform().localPosition(ShopRoom.CANDLE.x, ShopRoom.CANDLE.y + ShopRoom.CANDLE_HIGH * candleHigh, ShopRoom.CANDLE.z);
        boolean burns = shopping == null || shopping.ticksLeft() > 0;
        if (flame.isVisible() != burns) {
            flame.setVisible(burns);
        }
        float turned = isShut(state) ? SHUT : 0f;
        if (signTurned != turned) {
            signTurned += Math.clamp(turned - signTurned, -7f * seconds, 7f * seconds);
            sign.transform().localRotation(new Quaternionf().rotationY(signTurned));
        }
        if (splash < SPLASHES) {
            splash = Math.min(SPLASHES, splash + seconds);
            float part = splash / SPLASHES;
            water.forEach(mesh -> mesh.setScalarParameterValueOnMaterials(ShopLook.SPLASH, part));
        }
    }

    @Override
    public void close() {
        ALL.remove(this);
        camera.drop();
        owl.remove();
        wares.values().forEach(Ware::remove);
        ambience.end();
        music.end();
        chase.end();
    }
}
