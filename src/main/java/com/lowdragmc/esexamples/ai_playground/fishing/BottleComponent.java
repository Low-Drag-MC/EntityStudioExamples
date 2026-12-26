package com.lowdragmc.esexamples.ai_playground.fishing;

import com.lowdragmc.entitystudio.runtime.entity.Rideable;
import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingAct.Action;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fisher;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The bottle, on whose entity everything in it hangs: the voyage on the server, what is seen of it on a client, and who sits
 * in its boats, who all ride this one entity. What changes seldom is its state ({@link Chart}); what moves is told by
 * {@link SeaNews}.
 */
public final class BottleComponent extends ESComponent implements Rideable {

    public static final String TYPE = "es_examples_fishing:bottle";

    /** From so far away one may go in. */
    private static final double REACH = 48;
    /** How far under one's eyes one's feet are taken to be as one sits. */
    private static final float SITS = 1.62f;

    /** Makes the look of a bottle; there is one on a client only. */
    @Nullable
    public static Function<BottleComponent, View> views;

    private static final Map<BottleComponent, Boolean> ALL = new WeakHashMap<>();

    private String chartText = Chart.NONE.write();
    private transient Chart chart = Chart.NONE;

    @Nullable
    private transient Game game;
    @Nullable
    private transient View view;
    @Nullable
    private transient Place place;
    /** Client: where it was a tick ago. */
    @Nullable
    private transient Place rested;
    @Nullable
    private transient Long seed;

    /** What a client makes of a bottle. */
    public interface View {
        void hear(Report report);

        void tick();

        void frame(float seconds);

        void close();

        /** The eye of who sits there, as this client shows it; null while it does not know. */
        @Nullable
        Vector3f eye(int boat, int seat);

        /** Which way that boat looks, in the rules' way. */
        float yaw(int boat);
    }

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected void defineState(ESStateSchema.Builder<ESComponent> builder) {
        super.defineState(builder);
        builder.as(BottleComponent.class).utf("chart", ESStateField.NET, b -> b.chartText, (b, v) -> {
            b.chartText = v;
            b.chart = Chart.read(v);
        });
    }

    public Chart chart() {
        return chart;
    }

    public Place place() {
        if (place == null) {
            place = Place.of(owner().root());
        }
        return place;
    }

    @Nullable
    public Game game() {
        return game;
    }

    @Nullable
    public View view() {
        return view;
    }

    /** Server: the bottles somebody sails in. */
    static List<BottleComponent> games() {
        return ALL.keySet().stream().filter(bottle -> bottle.game != null).toList();
    }

    /** For tests: the next voyage's dice, so that it can be the same one again. */
    public void setSeed(long seed) {
        this.seed = seed;
    }

    // ---- what players do, on the server

    public void act(ServerPlayer player, Action action, int number, float much) {
        Entity host = hostEntity();
        if (host == null || host.level() != player.level() || level().isClientSide()) {
            return;
        }
        switch (action) {
            case LOOK -> {
                if (game != null) {
                    game.look(player);
                }
                looks.add(player.getUUID());
            }
            case ENTER -> {
                if (host.distanceToSqr(player) < REACH * REACH && player.isAlive() && !player.isSpectator()) {
                    games().forEach(other -> {
                        if (other != this) {
                            other.leave(player, true);
                        }
                    });
                    if (game == null) {
                        begin();
                    }
                    if (!game.enter(player)) {
                        player.displayClientMessage(Component.translatable(FishingExample.NS + ".ui.full", Voyage.FISHERS), true);
                    }
                    write();
                }
            }
            case LEAVE -> leave(player, true);
            case AGAIN -> {
                // not while the others are still at it
                if (game != null && game.who(player.getUUID()) >= 0 && game.voyage().phase == Voyage.Phase.DAWN) {
                    again();
                }
            }
            default -> {
                if (game != null) {
                    game.act(player, action, number, much);
                    write();
                }
            }
        }
    }

    /** @param moves whether {@code player} is put back where they were */
    void leave(ServerPlayer player, boolean moves) {
        if (game != null) {
            game.leave(player, moves);
            endIfEmpty();
        }
    }

    /** Everybody out, each back to where they were. */
    public void sendHome() {
        if (game == null) {
            return;
        }
        for (Chart.Sailor sailor : game.chart().crew()) {
            if (level().getPlayerByUUID(sailor.player()) instanceof ServerPlayer player) {
                game.leave(player, true);
            }
        }
        endIfEmpty();
    }

    /** Nobody is left: the voyage is over, and the next one has the next number. */
    private void endIfEmpty() {
        if (game.isEmpty()) {
            game = null;
            show(new Chart(chart.number(), Chart.NONE.phase(), 0, Chart.NONE.weather(), 0, Chart.NONE.wares(), Chart.NONE.planks(),
                    Chart.NONE.album(), List.of(), 0, 0, null, 0f, 0));
        } else {
            write();
        }
    }

    /** What the hands of {@code player} do this tick. */
    public void hands(ServerPlayer player, Hands hands) {
        if (game != null) {
            game.hands(player, hands);
        }
    }

    /** Those who said they see the bottle, for the voyage that begins later. */
    private final transient Set<UUID> looks = new HashSet<>();

    private void begin() {
        // it may have been moved since the last one
        place = null;
        game = new Game(this, place(), chart.number() + 1, seed != null ? seed : level().getRandom().nextLong());
        seed = null;
        ALL.put(this, true);
        for (UUID one : looks) {
            if (level().getPlayerByUUID(one) instanceof ServerPlayer player) {
                game.look(player);
            }
        }
        looks.clear();
    }

    /** The same crew, from the beginning. */
    private void again() {
        List<ServerPlayer> crew = new ArrayList<>();
        for (Chart.Sailor sailor : chart.crew()) {
            if (level().getPlayerByUUID(sailor.player()) instanceof ServerPlayer player) {
                crew.add(player);
            }
        }
        for (ServerPlayer player : crew) {
            game.voyage().goAshore(game.who(player.getUUID()));
            player.stopRiding();
        }
        begin();
        crew.forEach(game::enter);
        write();
    }

    private void write() {
        if (game != null) {
            show(game.chart());
        }
    }

    private void show(Chart now) {
        if (!now.equals(chart)) {
            chart = now;
            chartText = now.write();
            markStateDirty();
        }
    }

    // ---- every tick

    @Override
    public void updateTick(float deltaSeconds) {
        if (level() == null || isEditorTree()) {
            return;
        }
        if (level().isClientSide()) {
            moved();
            if (view == null && views != null) {
                view = views.apply(this);
            }
            if (view != null) {
                view.tick();
            }
            return;
        }
        if (game != null) {
            game.tick();
            endIfEmpty();
        }
    }

    /** Client: while nobody sails, a bottle that was moved and has come to rest is shown anew where it is. */
    private void moved() {
        Place now = Place.of(owner().root());
        if (place != null && !now.isLike(place) && now.isLike(rested) && chart.crew().isEmpty()) {
            place = now;
            if (view != null) {
                view.close();
                view = null;
            }
        }
        rested = now;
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
        if (game != null) {
            // the bottle is taken away with people in it
            sendHome();
            game = null;
        }
        if (view != null) {
            view.close();
            view = null;
        }
    }

    // ---- those in the boats

    /** Server: whether {@code rider} is to stay in the boat. */
    boolean holds(Entity rider) {
        int who = game == null ? -1 : game.who(rider.getUUID());
        return who >= 0 && game.voyage().fishers[who].boat >= 0;
    }

    @Override
    public Boolean canAddPassenger(Entity vehicle, Entity passenger) {
        return passenger instanceof Player;
    }

    @Override
    public LivingEntity controllingPassenger(Entity vehicle) {
        return null;
    }

    @Override
    public boolean positionRider(Entity vehicle, Entity passenger, Entity.MoveFunction to) {
        if (!(passenger instanceof Player player)) {
            return true;
        }
        Vector3f eye = null;
        float yaw = 0f;
        if (game != null) {
            int who = game.who(player.getUUID());
            Fisher one = who < 0 ? null : game.voyage().fishers[who];
            if (one != null && one.boat >= 0) {
                game.voyage().place(one);
                eye = one.eye;
                yaw = game.voyage().boats[one.boat].yaw;
            }
        } else if (view != null) {
            Chart.Sailor sailor = chart.sailor(player);
            if (sailor != null && sailor.boat() >= 0) {
                eye = view.eye(sailor.boat(), sailor.seat());
                yaw = view.yaw(sailor.boat());
            }
        }
        if (eye != null) {
            Vec3 at = place().level(eye);
            to.accept(passenger, at.x, at.y - SITS, at.z);
            // he sits as his seat does; the first one rows and sits with his back to the bow
            player.setYBodyRot(place().yaw(yaw));
        }
        return true;
    }

    @Override
    public Vec3 dismountLocation(Entity vehicle, LivingEntity passenger) {
        return passenger.position();
    }

    /** What they sit in is the bottle itself. */
    @Override
    public boolean savedWithPlayer(Entity vehicle) {
        return false;
    }

    /** Server, for tests. */
    @Nullable
    public Voyage voyage() {
        return game == null ? null : game.voyage();
    }
}
