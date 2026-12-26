package com.lowdragmc.esexamples.ai_playground.chess.dev;

import com.lowdragmc.entitystudio.runtime.fx.FxPlaybacks;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationComponent;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.chess.ChessCourt;
import com.lowdragmc.esexamples.ai_playground.chess.ChessExample;
import com.lowdragmc.esexamples.ai_playground.chess.PieceBody;
import com.lowdragmc.esexamples.ai_playground.chess.rules.PieceType;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Side;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Square;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Shows the board with both sides on it, and every effect, to the camera. */
@LDLRegisterClient(
        name = "es_examples_chess_look",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ChessLookScenario implements UIScenario {

    private static final String SHOWN = "chess.shown";
    private static final String MIDDLE = "chess.middle";
    private static final PieceType[] BACK = {
        PieceType.ROOK, PieceType.KNIGHT, PieceType.BISHOP, PieceType.QUEEN,
        PieceType.KING, PieceType.BISHOP, PieceType.KNIGHT, PieceType.ROOK
    };

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "chess")
                .scenarioTimeoutMs(300_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.setGameMode(GameType.CREATIVE).server("a lawn high up, in the morning", sc -> {
            sc.level().setDayTime(2_000);
            BlockPos floor = sc.player().blockPosition().above(60);
            for (BlockPos at : BlockPos.betweenClosed(floor.offset(-22, 0, -22), floor.offset(22, 0, 22))) {
                sc.level().setBlock(at, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
            Vec3 middle = Vec3.atBottomCenterOf(floor.above());
            sc.put(MIDDLE, middle);
        });
        s.ticks(20).step("the court and both sides on it", ctx -> {
            Vec3 middle = ctx.get(MIDDLE);
            ctx.mc().options.renderDistance().set(8);
            List<PrefabInstance> shown = new ArrayList<>();
            shown.add(LocalPrefabs.spawn(ctx.level(), ChessCourt.BOARD, middle, new Quaternionf(), null));
            for (Square square : Square.values()) {
                boolean white = square.rank() < 2;
                if (white || square.rank() > 5) {
                    PieceType type = square.rank() == 0 || square.rank() == 7 ? BACK[square.file()] : PieceType.PAWN;
                    shown.add(LocalPrefabs.spawn(
                            ctx.level(),
                            PieceBody.of(type).prefab(white ? Side.WHITE : Side.BLACK),
                            middle.add(new Vec3(ChessCourt.middle(square))),
                            new Quaternionf().rotationY(white ? 0f : (float) Math.PI),
                            null));
                }
            }
            ctx.put(SHOWN, shown);
        });
        s.ticks(40);
        shot(s, "play", new Vec3(0, 13, 17), new Vec3(0, 0, -1));
        shot(s, "white", new Vec3(5, 3.2, 1.5), new Vec3(0.5, 1.2, 7));
        shot(s, "black", new Vec3(-5, 3.2, -1.5), new Vec3(-0.5, 1.2, -7));
        shot(s, "low", new Vec3(9.6, 2.4, 9.6), new Vec3(-2, 1.4, -2));
        s.server("at night", sc -> sc.level().setDayTime(16_000));
        shot(s, "night", new Vec3(0, 11, 17), new Vec3(0, 0, -2));
        shot(s, "night_low", new Vec3(-9.6, 2.4, 9.6), new Vec3(2, 1.4, -2));
        s.server("day again", sc -> sc.level().setDayTime(2_000));
        s.step("White's back rank falls to pieces", ctx -> {
            Vec3 middle = ctx.get(MIDDLE);
            List<PrefabInstance> shown = ctx.get(SHOWN);
            for (int file = 0; file < 8; file++) {
                PieceBody body = PieceBody.of(BACK[file]);
                if (BACK[file] != PieceType.KING) {
                    PrefabInstance broken = LocalPrefabs.spawn(
                            ctx.level(),
                            body.broken(Side.WHITE),
                            middle.add(new Vec3(ChessCourt.middle(new Square(file, 3)))),
                            new Quaternionf(),
                            null);
                    AnimationComponent flight = broken.root().getComponentInChildren(AnimationComponent.class);
                    flight.playAnimation(body.flight(file % 2 == 0 ? "crush" : "thrust"));
                    shown.add(broken);
                }
            }
        });
        s.ticks(12);
        shot(s, "pieces", new Vec3(3, 4, -6), new Vec3(0, 1, 3));
        shot(s, "effects", new Vec3(0, 7, 13), new Vec3(0, 1.5, 0));
        s.step("without the pieces", ctx -> {
            List<PrefabInstance> shown = ctx.get(SHOWN);
            shown.subList(1, shown.size()).forEach(LocalPrefabs::destroy);
            shown.subList(1, shown.size()).clear();
        });
        s.server("in the evening", sc -> sc.level().setDayTime(13_200));
        effects(s, "one", "break_ivory", "break_ember", "slash_ivory", "hit_ember", "burst_ivory", "quake");
        effects(s, "two", "lift_ivory", "charge_ember", "ascend_ember", "rise_ivory", "check", "fade_ember");
        effects(s, "three", "step", "heavy_step", "trail_ember", "victory_ivory", "won_ember", "slash_ember");
        s.teardown("gone again", ctx -> {
            List<PrefabInstance> shown = ctx.get(SHOWN);
            if (shown != null) {
                shown.forEach(LocalPrefabs::destroy);
            }
        });
    }

    /** Plays {@code names} on the squares, three before three, and takes them in some of their moments. */
    private static void effects(ScenarioBuilder s, String label, String... names) {
        s.ticks(10).step("play " + label, ctx -> {
            Vec3 middle = ctx.get(MIDDLE);
            List<PrefabInstance> shown = ctx.get(SHOWN);
            for (int i = 0; i < names.length; i++) {
                FxPlaybacks.current().spawnAtLocation(
                        shown.getFirst(),
                        ChessExample.NS + ":" + names[i],
                        middle.add((i % 3 - 1) * 5.0, ChessCourt.TOP + 0.02, i < 3 ? -3 : 3),
                        new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f(1f, 1f, 1f), label);
            }
        });
        for (int i = 1; i <= 4; i++) {
            s.ticks(i < 3 ? 4 : 10).screenshot(label + "_" + i);
        }
        s.ticks(60);
    }

    /** From {@code from} looking at {@code at}, both from the board's middle. */
    private static void shot(ScenarioBuilder s, String name, Vec3 from, Vec3 at) {
        s.setGameMode(GameType.SPECTATOR).server("to look at " + name, sc -> {
            Vec3 middle = sc.get(MIDDLE);
            Vec3 eye = middle.add(from);
            Vec3 way = middle.add(at).subtract(eye);
            float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
            float pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
            sc.player().connection.teleport(eye.x, eye.y - sc.player().getEyeHeight(), eye.z, yaw, pitch);
        });
        s.waitMs(700).screenshot(name);
    }
}
