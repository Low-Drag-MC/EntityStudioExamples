package com.lowdragmc.esexamples.cinderfall.test.mp;

import com.lowdragmc.entitystudio.client.input.ClientKeys;
import com.lowdragmc.entitystudio.client.sequence.SequenceEye;
import com.lowdragmc.entitystudio.core.montage.MontageInstance;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.StudioLivingEntity;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.movement.BodyFacing;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.script.MontagePlays;
import com.lowdragmc.esexamples.cinderfall.BurnsAwayComponent;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.EclipseComponent;
import com.lowdragmc.esexamples.cinderfall.test.FxSeen;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * A client's reach into its own game for the blade's multi-process scenario: its player, the players it holds, its
 * keys, and a watch over a wielder's moves. Apart from the scenario because a scenario class is loaded by the dedicated
 * server too; nothing here hands a client type back.
 */
public final class BladeMpClient {

    private BladeMpClient() {}

    /** This client's own player. */
    @Nullable
    public static Player self(TestContext ctx) {
        return ctx.mc().player;
    }

    /** A player this client holds, by username; null when it holds none by that name. */
    @Nullable
    public static Player playerNamed(TestContext ctx, String username) {
        var level = ctx.mc().level;
        if (level == null) {
            return null;
        }
        for (var player : level.players()) {
            if (username.equals(player.getGameProfile().getName())) {
                return player;
            }
        }
        return null;
    }

    public static void press(KeySpec key, boolean down) {
        ClientKeys.hold(key, down ? 1f : 0f);
    }

    /** The view's right, as Minecraft's own movement key. */
    public static void holdRight(TestContext ctx, boolean down) {
        ctx.mc().options.keyRight.setDown(down);
    }

    /** Minecraft's own jump key. */
    public static void holdJump(TestContext ctx, boolean down) {
        ctx.mc().options.keyJump.setDown(down);
    }

    public static void letGoOfEverything(TestContext ctx) {
        ClientKeys.clearOverrides();
        ctx.mc().options.keyRight.setDown(false);
        ctx.mc().options.keyJump.setDown(false);
    }

    public static void select(TestContext ctx, int slot) {
        ctx.mc().player.getInventory().selected = slot;
    }

    /** From behind, or back to the player's own eyes. */
    public static void fromBehind(TestContext ctx, boolean behind) {
        ctx.mc().options.setCameraType(behind ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
    }

    /** The montage a body plays on this client, not blending out; "" for none. */
    public static String playing(@Nullable Entity body) {
        MontageInstance playing = montageOf(body);
        return playing == null ? "" : playing.assetRef();
    }

    /** Where in it, seconds; -1 for none. */
    public static float playingAt(@Nullable Entity body) {
        MontageInstance playing = montageOf(body);
        return playing == null ? -1f : playing.position();
    }

    @Nullable
    private static MontageInstance montageOf(@Nullable Entity body) {
        PrefabInstance tree = body == null ? null : ESEntityRuntime.instance(body, ESMount.BODY);
        AnimationBlueprintComponent animation = tree == null ? null : MontagePlays.blueprintOf(tree.root());
        if (animation == null) {
            return null;
        }
        for (MontageInstance each : animation.montages().instances()) {
            if (each.isActive()) {
                return each;
            }
        }
        return null;
    }

    // ---- the dragon

    /** Whether what this client looks through is a sequence's. */
    public static boolean viewIsTheSequences() {
        return SequenceEye.isHeld();
    }

    /** The one dragon here; null for none. */
    @Nullable
    public static Entity dragon(TestContext ctx) {
        var level = ctx.mc().level;
        if (level == null) {
            return null;
        }
        for (Entity each : level.entitiesForRendering()) {
            if (each instanceof StudioLivingEntity living && DragonMoves.DREADMAW.equals(living.prefabRef())) {
                return living;
            }
        }
        return null;
    }

    /** Whether it is here with its body built. */
    public static boolean dragonIsHere(TestContext ctx) {
        return burning(dragon(ctx)) != null;
    }

    @Nullable
    private static BurnsAwayComponent burning(@Nullable Entity dragon) {
        return dragon == null ? null : ESEntityRuntime.find(dragon, BurnsAwayComponent.class);
    }

    /** Whether as much of it is burnt away here as it has burnt for on the server, since the game tick {@code since}. */
    public static boolean dragonHasBurnt(TestContext ctx, long since) {
        Entity dragon = dragon(ctx);
        BurnsAwayComponent burns = burning(dragon);
        if (burns == null || burns.gone() == 0f) {
            return false;
        }
        float seen = burns.gone() * burns.seconds();
        float burnt = Math.min(burns.seconds(), (dragon.level().getGameTime() - since) / 20f);
        ctx.log("seen to have burnt for " + seen + " of " + burnt);
        return Math.abs(seen - burnt) < 0.35f;
    }

    // ---- the watch

    /**
     * What this client saw of a wielder from {@link #watch} on: each montage its body went on to, where it was, which
     * way its body faced and where in a montage it was at the end of each client tick, and the FX that came alive on
     * it and on the body it struck (looked at every tick and every frame, so a short one is not missed).
     */
    private static final class Watch {
        final String wielder;
        final String struck;
        final FxSeen fx = new FxSeen();
        final List<String> montages = new ArrayList<>();
        final List<double[]> path = new ArrayList<>();
        final Set<ESComponent> crescents = Collections.newSetFromMap(new IdentityHashMap<>());
        final List<Consumer<?>> listeners = new ArrayList<>();

        Watch(String wielder, String struck) {
            this.wielder = wielder;
            this.struck = struck;
        }
    }

    private static final List<Watch> WATCHING = new ArrayList<>();

    /** Starts watching the player named {@code wielder}, and the blows' FX on the one named {@code struck}. */
    public static void watch(TestContext ctx, String key, String wielder, String struck) {
        Watch watch = new Watch(wielder, struck);
        Consumer<ClientTickEvent.Post> eachTick = event -> {
            Player body = playerNamed(ctx, wielder);
            look(ctx, watch);
            if (body == null) {
                return;
            }
            watch.path.add(new double[] {
                body.getX(), body.getY(), body.getZ(), BodyFacing.actorYaw(body), playingAt(body)
            });
            String now = playing(body);
            if (!now.isEmpty() && (watch.montages.isEmpty() || !watch.montages.getLast().equals(now))) {
                watch.montages.add(now);
            }
        };
        Consumer<RenderFrameEvent.Post> eachFrame = event -> look(ctx, watch);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ClientTickEvent.Post.class, eachTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, RenderFrameEvent.Post.class, eachFrame);
        watch.listeners.add(eachTick);
        watch.listeners.add(eachFrame);
        WATCHING.add(watch);
        ctx.put(key, watch);
    }

    private static void look(TestContext ctx, Watch watch) {
        watch.fx.look(playerNamed(ctx, watch.wielder), playerNamed(ctx, watch.struck));
        watch.crescents.addAll(crescents(ctx));
    }

    private static List<ESComponent> crescents(TestContext ctx) {
        List<ESComponent> found = new ArrayList<>();
        if (ctx.mc().level != null) {
            for (PrefabInstance tree : LocalPrefabs.in(ctx.mc().level)) {
                EclipseComponent each = tree.root() == null ? null : tree.root().getComponent(EclipseComponent.class);
                if (each != null) {
                    found.add(each);
                }
            }
        }
        return found;
    }

    /** How many crescents flew here since the watch began, whoever sent them. */
    public static int crescents(TestContext ctx, String key) {
        return ctx.<Watch>get(key).crescents.size();
    }

    public static boolean noCrescentsLeft(TestContext ctx) {
        return crescents(ctx).isEmpty();
    }

    public static void stopWatching(TestContext ctx, String key) {
        Watch watch = ctx.get(key);
        if (watch != null) {
            watch.listeners.forEach(NeoForge.EVENT_BUS::unregister);
            WATCHING.remove(watch);
        }
    }

    /** Lets go of every watch still running: a scenario that failed first. */
    public static void stopAll() {
        for (Watch watch : WATCHING) {
            watch.listeners.forEach(NeoForge.EVENT_BUS::unregister);
        }
        WATCHING.clear();
    }

    /** Each montage the wielder went on to, in order. */
    public static List<String> montages(TestContext ctx, String key) {
        return List.copyOf(ctx.<Watch>get(key).montages);
    }

    public static int fx(TestContext ctx, String key, String label) {
        return ctx.<Watch>get(key).fx.count(label);
    }

    /** How many times {@code cue} was seen on the body struck. */
    public static int onStruck(TestContext ctx, String key, GameplayTag cue) {
        return ctx.<Watch>get(key).fx.onStruck(cue);
    }

    public static String fxSeen(TestContext ctx, String key) {
        return ctx.<Watch>get(key).fx.toString();
    }

    /**
     * Over the watch, along the way {@code (x, z)} (a unit vector): {@code [how far it went from first to last, the
     * most one tick took it back against that way, the longest one tick took it at all]}, blocks; from as many ticks.
     */
    public static double[] went(TestContext ctx, String key, double x, double z) {
        List<double[]> path = ctx.<Watch>get(key).path;
        if (path.size() < 2) {
            return new double[] {0, 0, 0, path.size()};
        }
        double[] first = path.getFirst();
        double[] last = path.getLast();
        double back = 0;
        double longest = 0;
        for (int i = 1; i < path.size(); i++) {
            double dx = path.get(i)[0] - path.get(i - 1)[0];
            double dz = path.get(i)[2] - path.get(i - 1)[2];
            back = Math.max(back, -(dx * x + dz * z));
            longest = Math.max(longest, Math.sqrt(dx * dx + dz * dz));
        }
        return new double[] {(last[0] - first[0]) * x + (last[2] - first[2]) * z, back, longest, path.size()};
    }

    /**
     * Over the ticks a montage played on the wielder's body: {@code [the most it faced away from yaw, degrees, either
     * way; on how many ticks by more than off; of how many; the first such tick, from the montage's first]}.
     */
    public static float[] facedAway(TestContext ctx, String key, float yaw, float off) {
        return facedAway(ctx, key, yaw, off, 0f);
    }

    /** {@link #facedAway}, over the ticks from {@code from} seconds into the montage on. */
    public static float[] facedAway(TestContext ctx, String key, float yaw, float off, float from) {
        float most = 0f;
        int away = 0;
        int played = 0;
        int first = -1;
        for (double[] each : ctx.<Watch>get(key).path) {
            if (each[4] < from) {
                continue;
            }
            float by = Mth.wrapDegrees((float) each[3] - yaw);
            if (Math.abs(by) > Math.abs(most)) {
                most = by;
            }
            if (Math.abs(by) > off) {
                away++;
                if (first < 0) {
                    first = played;
                }
            }
            played++;
        }
        return new float[] {most, away, played, first};
    }
}
