package com.lowdragmc.esexamples.shop;

import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.entity.Rideable;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.esexamples.shop.KeeperBody.Gait;
import com.lowdragmc.esexamples.shop.KeeperBody.Mood;
import com.lowdragmc.esexamples.shop.Stock.Where;
import com.lowdragmc.esexamples.shop.rules.Errand;
import com.lowdragmc.esexamples.shop.rules.Good;
import com.lowdragmc.esexamples.shop.rules.Haggle.Topic;
import com.lowdragmc.esexamples.shop.rules.Senses.Noise;
import com.lowdragmc.esexamples.shop.rules.Shopping;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The shop: its goods, its customers and their errands, and its keeper. The server decides; the clients are sent all of it
 * as a few lines, and each shows it by itself ({@link View}).
 */
public final class ShopComponent extends ESComponent implements Rideable {

    public static final String TYPE = ShopExample.NS + ":shop";

    /** What shows the shop on a client. */
    public interface View {
        /** Each client tick, and each frame: {@code seconds} since the last. */
        void tick();

        void frame(float seconds);

        /** The shop is gone from here. */
        void close();
    }

    /** Makes the views; set by the client. */
    @Nullable
    public static Function<ShopComponent, View> views;

    /** How far off a customer still counts as one, and how near one becomes one. */
    private static final double KNOWS = 70;
    private static final double MEETS = 24;
    /** The name under which a customer wears {@link ShopRoom#CUSTOMER}. */
    private static final String WORN = "es_examples_shop_list";
    /** How far one reaches onto a shelf. */
    public static final float REACHES = 3.0f;
    /** How long a hand is on a good before it is under the arm, in ticks. */
    public static final int REACH_TICKS = 16;
    /** How far from the counter one may talk to the keeper. */
    public static final float TALKS = 5f;
    /** After so many ticks what was sold stands on its shelf again. */
    private static final int RESTOCKS = 20 * 30;
    private static final int FORGOTTEN = 20 * 60 * 10;
    /** Of so many the stars are kept: all of them are one line, which is saved and sent as a whole. */
    private static final int REMEMBERS = 100;

    private Stock stock = new Stock();
    private final Map<UUID, Customer> customers = new LinkedHashMap<>();
    private final Keeper keeper = new Keeper();
    @Nullable
    private Deal deal;
    /** Counts how often the bell on the counter was struck. */
    private int rings;

    @Nullable
    private transient View view;
    /** On a client: whether the server has said how things are here. */
    private transient boolean told;
    private transient KeeperMind mind = new KeeperMind(this, keeper);

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected void defineState(ESStateSchema.Builder<ESComponent> builder) {
        super.defineState(builder);
        int net = ESStateField.NET;
        int kept = net | ESStateField.SAVE;
        builder.as(ShopComponent.class)
                .utf("stock", kept, s -> s.stock.save(), ShopComponent::loadStock)
                .utf("customers", kept, ShopComponent::saveCustomers, ShopComponent::loadCustomers)
                .utf("deal", net, s -> Deal.save(s.deal), (s, v) -> s.deal = Deal.load(v))
                .varInt("rings", net, s -> s.rings, (s, v) -> s.rings = v)
                .vec3f("at", net, s -> s.keeper.at)
                .f32("yaw", net, s -> s.keeper.yaw, (s, v) -> s.keeper.yaw = v)
                .varInt("gait", net, s -> s.keeper.gait.ordinal(), (s, v) -> s.keeper.gait = Gait.values()[v])
                .varInt("mood", net, s -> s.keeper.mood.ordinal(), (s, v) -> s.keeper.mood = Mood.values()[v])
                .varInt("lookAt", net, s -> s.keeper.lookAt, (s, v) -> s.keeper.lookAt = v)
                .vec3f("lookPoint", net, s -> s.keeper.lookPoint)
                .varInt("clip", net, s -> s.keeper.clip, (s, v) -> s.keeper.clip = v)
                .varInt("clipAt", net, s -> s.keeper.clipAt, (s, v) -> s.keeper.clipAt = v)
                .varInt("plays", net, s -> s.keeper.plays, (s, v) -> s.keeper.plays = v)
                .utf("speech", net, s -> Speech.save(s.keeper.speech), (s, v) -> s.keeper.speech = Speech.load(v))
                .varInt("carried", net, s -> s.keeper.carried, (s, v) -> s.keeper.carried = v)
                .varInt("hunted", net, s -> s.keeper.hunted, (s, v) -> s.keeper.hunted = v)
                .varInt("dive", net, s -> s.keeper.dive.ordinal(), (s, v) -> s.keeper.dive = Keeper.Dive.values()[v])
                .vec3f("aim", net, s -> s.keeper.aim);
    }

    private void loadStock(String text) {
        stock = Stock.load(text);
        if (level() != null && !level().isClientSide()) {
            // the shop was saved in the middle of something, and of that nothing goes on
            stock.settle(RESTOCKS);
        }
    }

    @Override
    protected void onStateReceived(long frame) {
        told = true;
    }

    private String saveCustomers() {
        StringBuilder out = new StringBuilder();
        for (Customer customer : customers.values()) {
            out.append(out.isEmpty() ? "" : ";").append(customer.save());
        }
        return out.toString();
    }

    private void loadCustomers(String text) {
        customers.clear();
        if (text.isEmpty()) {
            return;
        }
        for (String line : text.split(";")) {
            try {
                Customer customer = Customer.load(line);
                customers.put(customer.id(), customer);
            } catch (IllegalArgumentException e) {
                // of another version: they begin anew
            }
        }
    }

    // ---- what is so, on both sides

    public Stock stock() {
        return stock;
    }

    public Keeper keeper() {
        return keeper;
    }

    public Collection<Customer> customers() {
        return customers.values();
    }

    @Nullable
    public Customer customer(Player player) {
        return customers.get(player.getUUID());
    }

    @Nullable
    Customer customerOf(int entity) {
        for (Customer customer : customers.values()) {
            if (customer.entity == entity && entity >= 0) {
                return customer;
            }
        }
        return null;
    }

    /** The haggling that goes on, or null. */
    @Nullable
    public Deal deal() {
        return deal;
    }

    public int rings() {
        return rings;
    }

    /** What stands on the counter, or null. */
    @Nullable
    public Good onCounter() {
        for (Good good : Good.values()) {
            if (stock.where(good) == Where.COUNTER) {
                return good;
            }
        }
        return null;
    }

    public Place place() {
        return Place.of(owner().root().tree());
    }

    /** Whether {@code player} may put a hand on {@code good} now: near enough, and with nothing under the arm. */
    public boolean canReach(Player player, Good good) {
        Vector3f at = switch (stock.where(good)) {
            case SHELF -> ShopRoom.shelf(good).at();
            case COUNTER -> ShopRoom.ON_COUNTER;
            default -> null;
        };
        Customer customer = customer(player);
        return at != null && customer != null && customer.isOnErrand() && stock.heldBy(player.getId()) == null
                && player.getEyePosition().distanceTo(place().world(at)) < REACHES;
    }

    /** Whether {@code player} stands before the place of what they have under the arm. */
    public boolean canPutBack(Player player) {
        Good held = stock.heldBy(player.getId());
        return held != null && player.getEyePosition().distanceTo(place().world(ShopRoom.shelf(held).at())) < REACHES;
    }

    // ---- what customers do, on the server

    /** Does what {@code player} asks for, if they may. The number's meaning is the action's: see {@link ShopAct}. */
    public void act(ServerPlayer player, ShopAct.Action action, int number) {
        Entity host = hostEntity();
        if (host == null || host.level() != player.level() || host.distanceToSqr(player) > KNOWS * KNOWS || player.isSpectator()) {
            return;
        }
        Customer customer = know(player);
        boolean near = customer.at.distance(ShopRoom.ON_COUNTER) < TALKS;
        Good good = number >= 0 && number < Good.values().length ? Good.values()[number] : null;
        switch (action) {
            case TALK -> {
                if (near) {
                    customer.atCounter = true;
                    mind.approached(customer);
                }
            }
            case LEAVE -> customer.atCounter = false;
            case RING -> {
                if (near) {
                    rings++;
                    mind.rung(customer);
                }
            }
            case BEGIN -> {
                if (near && number >= 0 && number < Errand.values().length && !customer.isOnErrand()) {
                    begin(customer, Errand.values()[number]);
                }
            }
            case GIVE_UP -> {
                if (customer.isOnErrand()) {
                    returnHeld(player.getId());
                    customer.shopping.giveUp();
                    mind.ended(customer);
                }
            }
            case DONE -> {
                if (customer.shopping != null && !customer.isOnErrand()) {
                    customer.shopping = null;
                }
            }
            case ASK -> {
                if (good != null && customer.isOnErrand() && (near || customer.inside)) {
                    mind.order(customer, good);
                }
            }
            case REACH -> {
                customer.reaching = good != null && canReach(player, good) && player.isShiftKeyDown() ? good : null;
                customer.reached = 0;
            }
            case PUT_BACK -> {
                if (canPutBack(player)) {
                    returnHeld(player.getId());
                    customer.suspicion.forget();
                }
            }
            case OFFER -> mind.offer(customer, number);
            case ACCEPT -> mind.accept(customer);
            case PRAISE -> {
                if (number >= 0 && number < Topic.values().length) {
                    mind.praise(customer, Topic.values()[number]);
                }
            }
            case POINT -> mind.point(customer, number);
            case WALK_AWAY -> mind.walkAway(customer);
            case STRIKE -> {
                if (customer.at.distance(keeper.at) < 5f) {
                    mind.struck(customer);
                }
            }
        }
        changed();
    }

    private void begin(Customer customer, Errand errand) {
        boolean others = customers.values().stream().anyMatch(other -> other != customer && other.isOnErrand());
        customer.shopping = new Shopping(errand);
        customer.suspicion.forget();
        customer.mood = 0;
        if (!others) {
            stock.renew(random()::nextLong);
        } else {
            for (Good good : errand.list()) {
                if (stock.where(good) == Where.GONE) {
                    stock.restockIn(good, 1);
                }
            }
        }
        mind.begins(customer, errand);
    }

    private Customer know(Player player) {
        Customer customer = customers.computeIfAbsent(player.getUUID(), Customer::new);
        meets(customer, player);
        return customer;
    }

    /** {@code customer} is here as {@code player}: under another number than before when they have left the world and are back. */
    private void meets(Customer customer, Player player) {
        if (customer.entity != player.getId()) {
            leaves(customer);
            customer.entity = player.getId();
            customer.at.set(place().local(player.position()));
            customer.was.set(customer.at);
        }
    }

    /** {@code customer} is not here any more, and has let go of everything. */
    private void leaves(Customer customer) {
        if (customer.entity >= 0) {
            returnHeld(customer.entity);
            customer.reaching = null;
            customer.atCounter = false;
            customer.entity = -1;
        }
    }

    private void returnHeld(int entity) {
        Good held = stock.heldBy(entity);
        if (held != null) {
            stock.put(held, Where.SHELF);
        }
    }

    // ---- for the keeper's mind

    RandomSource random() {
        return level().getRandom();
    }

    long time() {
        return level().getGameTime();
    }

    void changed() {
        markStateDirty();
    }

    void setDeal(@Nullable Deal deal) {
        this.deal = deal;
        changed();
    }

    @Nullable
    Vector3f eyesOf(int entity) {
        Entity of = level().getEntity(entity);
        return of == null ? null : place().local(of.getEyePosition());
    }

    boolean isSneaking(Customer customer) {
        Entity of = level().getEntity(customer.entity);
        return of != null && of.isShiftKeyDown();
    }

    Noise noiseOf(Customer customer) {
        if (!(level().getEntity(customer.entity) instanceof Player player) || player.isPassenger()) {
            return Noise.NONE;
        }
        float gone = (float) Math.hypot(customer.at.x - customer.was.x, customer.at.z - customer.was.z);
        if (player.isSprinting() && gone > 0.1f || customer.at.y - customer.was.y > 0.3f) {
            return Noise.LOUD;
        }
        return gone > 0.09f && !player.isShiftKeyDown() ? Noise.WALK : Noise.NONE;
    }

    /** Whether no block is between two places of the shop. */
    boolean isClear(Vector3f from, Vector3f to) {
        Place place = place();
        return level().clip(new ClipContext(
                        place.world(from), place.world(to), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, hostEntity()))
                .getType() == HitResult.Type.MISS;
    }

    /** How high the ground is under a place of the shop, over the shop's own. */
    float groundAt(Vector3f at) {
        Vec3 world = place().world(at);
        int top = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(world.x), (int) Math.floor(world.z));
        return (float) (top - place().origin().y);
    }

    /** {@code customer} takes their hand off. */
    void lets(Customer customer) {
        customer.reaching = null;
        changed();
    }

    void sold(Customer to, Good good, int price) {
        if (to.shopping != null && to.shopping.buy(good, price) && !to.isOnErrand()) {
            mind.ended(to);
        }
    }

    void restock(Good good) {
        stock.restockIn(good, RESTOCKS);
    }

    /** {@code thief} has got away with what they have. */
    void stolen(Customer thief) {
        Good good = stock.heldBy(thief.entity);
        if (good != null) {
            stock.put(good, Where.GONE);
            restock(good);
            thief.suspicion.forget();
            if (thief.isOnErrand()) {
                thief.shopping.steal(good);
                if (!thief.isOnErrand()) {
                    mind.ended(thief);
                }
            }
        }
        changed();
    }

    /** The keeper has {@code thief} in its talons; false when that cannot be. */
    boolean lift(Customer thief) {
        Entity body = hostEntity();
        if (!(level().getEntity(thief.entity) instanceof ServerPlayer player)) {
            return false;
        }
        player.stopRiding();
        keeper.carried = player.getId();
        if (!player.startRiding(body, true)) {
            keeper.carried = -1;
            return false;
        }
        thief.atCounter = false;
        changed();
        return true;
    }

    /** Whoever hangs from the keeper falls. */
    void drop() {
        keeper.carried = -1;
        for (Entity rider : List.copyOf(hostEntity().getPassengers())) {
            rider.stopRiding();
            // into the water, not onto the stones
            rider.fallDistance = -8f;
        }
        changed();
    }

    /** Whether who the keeper carries is not in its talons any more, or not alive. */
    boolean hasLost() {
        return keeper.carried >= 0 && hostEntity().getPassengers().stream().noneMatch(
                rider -> rider.getId() == keeper.carried && rider.isAlive() && rider.level() == level());
    }

    /**
     * Takes {@code player} out of an owl's talons before they are saved. Minecraft saves what a single player rides with that
     * player and not with its chunk, and here that is the shop: it would leave the world with them.
     */
    static void setFree(Player player) {
        Entity vehicle = player.getVehicle();
        ShopComponent shop = vehicle == null ? null : ESEntityRuntime.find(vehicle, ShopComponent.class);
        if (shop != null) {
            shop.mind.robbed();
        }
    }

    /** Sets those before the door who sit here and are not carried: a server that broke down had saved them in the owl's talons. */
    private void putOut(List<Entity> riders) {
        Vec3 at = place().world(ShopRoom.BEFORE_DOOR);
        for (Entity rider : List.copyOf(riders)) {
            rider.stopRiding();
            rider.teleportTo(at.x, at.y, at.z);
        }
    }

    /** A strike and a fine for {@code thief}. */
    void strike(Customer thief) {
        thief.suspicion.forget();
        thief.mood = Math.max(-3, thief.mood - 2);
        if (thief.isOnErrand()) {
            thief.shopping.caught();
            if (!thief.isOnErrand()) {
                mind.ended(thief);
            }
        }
        changed();
    }

    // ---- carried off

    @Override
    public Boolean canAddPassenger(Entity vehicle, Entity passenger) {
        return passenger.getId() == keeper.carried;
    }

    @Override
    public boolean positionRider(Entity vehicle, Entity passenger, Entity.MoveFunction place) {
        Vec3 at = place().world(keeper.load());
        place.accept(passenger, at.x, at.y, at.z);
        return true;
    }

    @Override
    public Vec3 dismountLocation(Entity vehicle, LivingEntity passenger) {
        if (passenger.level() != vehicle.level()) {
            // called away to another dimension, and there already
            return passenger.position();
        }
        Vector3f at = keeper.load();
        // as it takes one off, it is so low that one hangs in the ground
        float ground = groundAt(at) + ShopRoom.FLOOR;
        if (at.y < ground && at.y > ground - 2f) {
            at.y = ground;
        }
        return place().world(at);
    }

    /**
     * One does not get out of an owl's talons by oneself, by sneaking; what calls one away may. The server alone holds one:
     * a client told that somebody is off may not have read yet that the owl let go, and would keep them on for ever.
     */
    static void holdsFast(EntityMountEvent event) {
        Entity rider = event.getEntityMounting();
        Entity vehicle = event.getEntityBeingMounted();
        if (event.isDismounting() && !event.getLevel().isClientSide() && rider.isShiftKeyDown() && rider.isAlive()
                && vehicle != null && !vehicle.isRemoved()) {
            ShopComponent shop = ESEntityRuntime.find(vehicle, ShopComponent.class);
            if (shop != null && shop.keeper.carried == rider.getId()) {
                event.setCanceled(true);
            }
        }
    }

    // ---- every tick

    @Override
    public void updateTick(float deltaSeconds) {
        if (level() == null || isEditorTree()) {
            return;
        }
        if (level().isClientSide()) {
            customers.values().forEach(customer -> {
                if (customer.shopping != null) {
                    // the server says how long it is each second, and here it goes on
                    customer.shopping.tick();
                }
            });
            // the first tick comes before the server's word: a view made then would take all that has been for news
            if (view == null && views != null && told) {
                view = views.apply(this);
            }
            if (view != null) {
                view.tick();
            }
            return;
        }
        follow();
        mind.tick(1f / 20);
        if (stock.tick(random()::nextLong)) {
            changed();
        }
        // its place changes nearly every tick
        changed();
    }

    /** What the customers have done since the last tick. */
    private void follow() {
        Entity host = hostEntity();
        Place place = place();
        if (keeper.carried < 0 && host.isVehicle()) {
            putOut(host.getPassengers());
        }
        for (Player player : level().players()) {
            if (!player.isSpectator() && player.distanceToSqr(host) < MEETS * MEETS) {
                know(player);
            }
        }
        for (Customer customer : customers.values()) {
            Player player = level().getPlayerByUUID(customer.id());
            boolean there = player != null && player.isAlive() && !player.isSpectator() && player.distanceToSqr(host) < KNOWS * KNOWS;
            if (!there) {
                leaves(customer);
                customer.inside = false;
                customer.away++;
                wears(customer, player, false);
                continue;
            }
            customer.away = 0;
            meets(customer, player);
            wears(customer, player, customer.shopping != null || player.distanceToSqr(host) < 1.3 * MEETS * MEETS);
            customer.was.set(customer.at);
            customer.at.set(place.local(player.position()));
            visits(customer, player);
            reach(customer, player);
            if (customer.atCounter && customer.at.distance(ShopRoom.ON_COUNTER) > TALKS + 1f) {
                customer.atCounter = false;
            }
            shops(customer, player);
            customer.suspect();
        }
        for (Customer customer : customers.values()) {
            if (customer.away > FORGOTTEN) {
                customer.shopping = null;
            }
        }
        customers.values().removeIf(customer -> customer.away > 100 && customer.shopping == null && !customer.hasStars());
        Customer.forget(customers.values(), REMEMBERS);
    }

    /** Puts the list on a customer's screen, or takes it off. */
    private static void wears(Customer customer, @Nullable Player player, boolean on) {
        if (player == null) {
            return;
        }
        IESEntity body = IESEntity.of(player);
        // looked for on the player: it comes off as they log in, and another shop may have taken it off
        if (on && body.esMount(WORN) == null) {
            body.addESMount(new ESMount(WORN, ShopRoom.CUSTOMER, ESMountFlags.ADDITIVE));
        } else if (!on && customer.wears) {
            body.removeESMount(WORN);
        }
        customer.wears = on;
    }

    /** One comes back to the world with what one wore as one left it, and the shop may be gone. */
    static void takesOff(Player player) {
        IESEntity.of(player).removeESMount(WORN);
    }

    private void visits(Customer customer, Player player) {
        boolean in = Math.hypot(customer.at.x, customer.at.z) < (customer.inside ? ShopRoom.OUTSIDE + 0.4f : ShopRoom.INSIDE)
                && ShopRoom.isInside(customer.at) && !player.isPassenger();
        if (in && !customer.inside) {
            // whoever creeps in does not touch the chime
            boolean chimes = !player.isShiftKeyDown();
            customer.inside = true;
            if (chimes) {
                chime();
                if (customer.outsideFor > 20 * 15 && stock.heldBy(customer.entity) == null) {
                    mind.entered(customer, true);
                }
            }
        } else if (!in && customer.inside) {
            customer.inside = false;
            if (!player.isShiftKeyDown() && !player.isPassenger()) {
                chime();
                mind.left(customer);
            }
        }
        customer.outsideFor = in ? 0 : customer.outsideFor + 1;
    }

    private void chime() {
        Vec3 at = place().world(new Vector3f(ShopRoom.DOOR).add(0f, 3.2f, 0f));
        level().playSound(
                null, at.x, at.y, at.z, ShopSounds.of("door_chime"), SoundSource.BLOCKS, 0.8f,
                0.97f + 0.06f * random().nextFloat());
    }

    private void reach(Customer customer, Player player) {
        if (customer.reaching == null) {
            return;
        }
        if (!player.isShiftKeyDown() || !canReach(player, customer.reaching)) {
            customer.reaching = null;
            return;
        }
        if (++customer.reached >= REACH_TICKS) {
            stock.give(customer.reaching, player.getId());
            customer.reaching = null;
        }
    }

    private void shops(Customer customer, Player player) {
        Good held = stock.heldBy(player.getId());
        if (held != null && keeper.hunted != player.getId() && Math.hypot(customer.at.x, customer.at.z) > ShopRoom.AWAY) {
            // out and away, and nobody has seen it
            stolen(customer);
        }
        if (customer.isOnErrand()) {
            customer.shopping.tick();
            if (customer.shopping.ticksLeft() == 20 * 60) {
                mind.lastMinute(customer);
            }
            if (!customer.isOnErrand()) {
                returnHeld(player.getId());
                mind.ended(customer);
            }
        }
    }

    KeeperMind mind() {
        return mind;
    }

    @Override
    public void updateFrame(float deltaSeconds) {
        if (view != null) {
            view.frame(deltaSeconds);
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (level() != null && !level().isClientSide()) {
            customers.values().forEach(customer -> wears(customer, level().getPlayerByUUID(customer.id()), false));
        }
        if (view != null) {
            view.close();
            view = null;
        }
    }

    @Nullable
    public View view() {
        return view;
    }
}
