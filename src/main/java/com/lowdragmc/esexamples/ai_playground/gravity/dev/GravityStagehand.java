package com.lowdragmc.esexamples.ai_playground.gravity.dev;

import com.lowdragmc.entitystudio.client.input.ClientKeys;
import com.lowdragmc.entitystudio.core.movement.MovementUtils;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntities;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.GravityExample;
import com.lowdragmc.esexamples.ai_playground.gravity.KitComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Mark;
import com.lowdragmc.esexamples.ai_playground.gravity.Round;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Reach;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Weapon;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import java.util.Comparator;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** What the scenarios and videos of the room share: a room with the player in it, and shooting at places in it. */
public final class GravityStagehand {

    public static final String ARENA = "gravity.arena";

    private GravityStagehand() {}

    /** A room on the ground, and the player before it. */
    public static void room(ScenarioBuilder s) {
        s.setGameMode(GameType.SURVIVAL).server("a room on the ground", sc -> {
            sc.level().setDayTime(6000);
            ServerPlayer player = sc.player();
            // not from where the player is: another scenario may have left them high up
            Vec3 at = Vec3.atBottomCenterOf(sc.level().getSharedSpawnPos()).add(40, 0, 0);
            Entity arena = StudioEntities.spawn(
                    sc.level(), GravityExample.ARENA, at, new Quaternionf(), StudioEntities.Options.DEFAULT, null);
            sc.check("a room", arena != null);
            sc.put(ARENA, arena);
            player.connection.teleport(at.x, at.y, at.z + Room.HALF + Room.WALL + 2, 180, 0);
        });
        s.step("no lessons for a new player over the picture", ctx -> ctx.mc().getTutorial().setStep(TutorialSteps.NONE));
        s.step("with the interface", ctx -> ctx.mc().options.hideGui = false);
        s.timeoutMs(20_000).waitUntil("the room is there", ctx -> clientArena(ctx) != null);
        s.ticks(20);
    }

    /** The using key on the wall ahead. */
    public static void enter(ScenarioBuilder s) {
        s.step("use the wall", ctx -> KeyMapping.click(ctx.mc().options.keyUse.getKey()));
        s.timeoutMs(20_000).waitUntil("in the room with a kit on", ctx -> kit(ctx) != null && kit(ctx).arena() != null
                && Room.contains(place(ctx), -0.1));
        s.ticks(10);
    }

    public static ArenaComponent arena(ServerContext sc) {
        return ESEntityRuntime.find(sc.<Entity>get(ARENA), ArenaComponent.class);
    }

    public static Round round(ServerContext sc) {
        return arena(sc).round();
    }

    public static ArenaComponent clientArena(TestContext ctx) {
        for (Entity entity : ctx.mc().level.entitiesForRendering()) {
            ArenaComponent arena = ESEntityRuntime.find(entity, ArenaComponent.class);
            if (arena != null) {
                return arena;
            }
        }
        return null;
    }

    public static KitComponent kit(TestContext ctx) {
        return ESEntityRuntime.find(ctx.requirePlayer(), KitComponent.class);
    }

    public static Vector3d place(TestContext ctx) {
        return inRoom(clientArena(ctx), ctx.requirePlayer());
    }

    public static Vector3d inRoom(ArenaComponent arena, Entity entity) {
        return arena.toRoom(new Vector3d(entity.getX(), entity.getY(), entity.getZ()));
    }

    public static Vector3f up(Entity entity) {
        MovementComponent mover = ESEntityRuntime.drivingMover(entity);
        return mover == null ? new Vector3f(0, 1, 0) : mover.upDirection(new Vector3f());
    }

    public static boolean stands(Entity entity) {
        return ESEntityRuntime.drivingMover(entity) instanceof CharacterMovementComponent mover && mover.isOnGround();
    }

    /** Turns the player's look to {@code at}, a place in the room. */
    public static void lookAt(TestContext ctx, Vector3d at) {
        Player player = ctx.requirePlayer();
        Vector3f way = Reach.way(Mark.over(player, KitComponent.EYES), clientArena(ctx).toLevel(at)).normalize();
        MovementUtils.worldToGravity(up(player), new Quaternionf()).conjugate().transform(way);
        player.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
        player.setXRot((float) -Math.toDegrees(Math.asin(Math.clamp(way.y, -1f, 1f))));
        player.yRotO = player.getYRot();
        player.xRotO = player.getXRot();
    }

    /** The panel of {@code side} that is easiest to see from where the player is. */
    public static Vector3d panel(TestContext ctx, Side side) {
        Vector3d eyes = clientArena(ctx).toRoom(Mark.over(ctx.requirePlayer(), KitComponent.EYES));
        return Room.PANELS.stream()
                .filter(panel -> panel.side() == side)
                .map(panel -> new Vector3d(panel.middle()))
                .filter(at -> {
                    Vector3f way = Reach.way(eyes, at);
                    float far = way.length();
                    return Room.trace(eyes, way.normalize(), 99) > far - 0.2;
                })
                .min(Comparator.comparingDouble(at -> at.distance(eyes)))
                .orElseThrow(() -> new IllegalStateException("no panel of " + side + " in view from " + eyes));
    }

    /** A picture of the room from {@code from}, an eye that is nobody's; both are places in the room. */
    public static void shot(ScenarioBuilder s, String name, Vector3f from, Vector3f at) {
        look(s, name, from, at);
        s.waitMs(500).screenshot(name);
    }

    public static void look(ScenarioBuilder s, String name, Vector3f from, Vector3f at) {
        s.setGameMode(GameType.SPECTATOR);
        s.server("to look at " + name, sc -> {
            Vector3d stand = arena(sc).toLevel(new Vector3d(from));
            Vector3f way = new Vector3f(at).sub(from).normalize();
            sc.player().connection.teleport(stand.x, stand.y - 1.62, stand.z,
                    (float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.asin(way.y)));
        });
    }

    public static void take(ScenarioBuilder s, Weapon weapon) {
        s.step("take the " + weapon, ctx -> ctx.requirePlayer().getInventory().selected = weapon.ordinal()).ticks(3);
    }

    /** One pull of the trigger. */
    public static void shoot(ScenarioBuilder s) {
        s.step("pull the trigger", ctx -> ClientKeys.hold(KeySpec.vanilla("key.attack"), 1f));
        s.ticks(1).step("let go of it", ctx -> ClientKeys.clearOverrides());
    }

    /** Shoots a panel of {@code side} and waits for the room to answer. */
    public static void turnTo(ScenarioBuilder s, Side side) {
        s.timeoutMs(15_000).waitUntil("the panels are lit", ctx -> clientArena(ctx).isCharged());
        s.step("look at a panel of " + side, ctx -> lookAt(ctx, panel(ctx, side))).ticks(2);
        shoot(s);
    }
}
