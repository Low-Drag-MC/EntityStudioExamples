package com.lowdragmc.esexamples.cinderfall.test.mp;

import com.lowdragmc.entitystudio.core.montage.MontageInstance;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.script.MontagePlays;
import com.lowdragmc.esexamples.cinderfall.StarArrowComponent;
import com.lowdragmc.esexamples.cinderfall.StarBowComponent;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * The client half of {@link BowMpScenario}, in a class of its own as a scenario's is loaded by the dedicated server too:
 * the takes a wielder's body played on this client and what the bow sent out here, looked at every frame. The keys, the
 * way it went and the rest are {@link BladeMpClient}'s.
 */
public final class BowMpClient {
    private BowMpClient() {}

    private static final class Watch implements Consumer<RenderFrameEvent.Post> {
        private final TestContext ctx;
        private final String wielder;
        private final Set<MontageInstance> known = Collections.newSetFromMap(new IdentityHashMap<>());
        private final List<String> takes = new ArrayList<>();
        private final Map<ESComponent, Vec3> sent = new IdentityHashMap<>();
        private final Set<ESComponent> before = Collections.newSetFromMap(new IdentityHashMap<>());

        Watch(TestContext ctx, String wielder) {
            this.ctx = ctx;
            this.wielder = wielder;
            before.addAll(there().keySet());
            for (MontageInstance each : playing(BladeMpClient.playerNamed(ctx, wielder))) {
                known.add(each);
            }
        }

        @Override
        public void accept(RenderFrameEvent.Post event) {
            for (MontageInstance each : playing(BladeMpClient.playerNamed(ctx, wielder))) {
                if (known.add(each)) {
                    takes.add(each.assetRef());
                }
            }
            there().forEach((each, at) -> {
                if (!before.contains(each)) {
                    sent.put(each, at);
                }
            });
        }

        /** What this client has standing in the level of its own, each by its first component, and where it is. */
        private Map<ESComponent, Vec3> there() {
            Map<ESComponent, Vec3> found = new IdentityHashMap<>();
            for (PrefabInstance tree : List.copyOf(LocalPrefabs.in(ctx.mc().level))) {
                if (tree.root() == null) {
                    continue;
                }
                for (ESComponent each : tree.root().components()) {
                    var moves = each instanceof StarArrowComponent
                            ? tree.root().findByName(StarArrowComponent.FLYING) : tree.root();
                    found.put(each, moves.levelPosition(1f));
                }
            }
            return found;
        }
    }

    private static final List<Watch> WATCHING = new ArrayList<>();

    private static List<MontageInstance> playing(@Nullable Player body) {
        PrefabInstance tree = body == null ? null : ESEntityRuntime.instance(body, ESMount.BODY);
        AnimationBlueprintComponent animation = tree == null ? null : MontagePlays.blueprintOf(tree.root());
        return animation == null
                ? List.of()
                : animation.montages().instances().stream().filter(each -> each.isActive() && !each.isAside()).toList();
    }

    /** Watches the player named {@code wielder} from here on. */
    public static void watch(TestContext ctx, String key, String wielder) {
        Watch watch = new Watch(ctx, wielder);
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, watch);
        WATCHING.add(watch);
        ctx.put(key, watch);
    }

    /** Lets go of every watch still running. */
    public static void stopAll() {
        WATCHING.forEach(NeoForge.EVENT_BUS::unregister);
        WATCHING.clear();
    }

    /** Each take the wielder's body began, in order. */
    public static List<String> takes(TestContext ctx, String key) {
        return List.copyOf(ctx.<Watch>get(key).takes);
    }

    /** Where each thing of one kind that was sent out was last. */
    public static List<Vec3> sent(TestContext ctx, String key, Class<? extends ESComponent> kind) {
        return ctx.<Watch>get(key).sent.entrySet().stream()
                .filter(each -> kind.isInstance(each.getKey()))
                .map(Map.Entry::getValue)
                .toList();
    }

    /** Whether nothing any bow sent out is left here. */
    public static boolean nothingLeft(TestContext ctx, Class<? extends ESComponent> kind) {
        return LocalPrefabs.in(ctx.mc().level).stream()
                .noneMatch(tree -> tree.root() != null && tree.root().getComponent(kind) != null);
    }

    /** Whether no take plays on {@code body}. */
    public static boolean atRest(@Nullable Player body) {
        return playing(body).isEmpty();
    }

    /** How far {@code at} is from {@code body}'s box, blocks. */
    public static double off(@Nullable Entity body, Vec3 at) {
        return body == null ? Double.NaN : Math.sqrt(body.getBoundingBox().distanceToSqr(at));
    }

    /** Turns this client's view towards the middle of {@code body}, and whether the crosshair is on somebody by now. */
    public static boolean aimsAt(TestContext ctx, Entity body) {
        Player self = BladeMpClient.self(ctx);
        Vec3 off = body.getBoundingBox().getCenter()
                .subtract(ctx.mc().gameRenderer.getMainCamera().getPosition());
        self.setYRot((float) Math.toDegrees(Math.atan2(-off.x, off.z)));
        self.setXRot((float) -Math.toDegrees(Math.atan2(off.y, off.horizontalDistance())));
        return StarBowComponent.of(self).isOnTarget();
    }

    /** Minecraft's own movement keys to the left and to the right. */
    public static void walk(TestContext ctx, boolean left, boolean right) {
        ctx.mc().options.keyLeft.setDown(left);
        ctx.mc().options.keyRight.setDown(right);
    }
}
