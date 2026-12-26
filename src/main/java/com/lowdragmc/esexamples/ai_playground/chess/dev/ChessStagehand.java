package com.lowdragmc.esexamples.ai_playground.chess.dev;

import com.lowdragmc.entitystudio.client.simulation.GameSelection;
import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.ai_playground.chess.ChessAct;
import com.lowdragmc.esexamples.ai_playground.chess.ChessCourt;
import com.lowdragmc.esexamples.ai_playground.chess.ChessTableComponent;
import com.lowdragmc.esexamples.ai_playground.chess.client.Stage;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Game;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Level;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Move;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Position;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Side;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Square;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** What the scenarios and videos of the board share: a place for it, positions laid on it, and moves asked for. */
final class ChessStagehand {

    static final String MIDDLE = "chess.middle";

    private ChessStagehand() {}

    /** A board on a lawn high up, put there by the command a player would give, at {@code time} of the day. */
    static void court(ScenarioBuilder s, int time) {
        s.setGameMode(GameType.CREATIVE).server("a lawn high up", sc -> {
            sc.level().setDayTime(time);
            BlockPos floor = sc.player().blockPosition().above(60);
            for (BlockPos at : BlockPos.betweenClosed(floor.offset(-24, 0, -24), floor.offset(24, 0, 24))) {
                sc.level().setBlock(at, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
            Vec3 middle = Vec3.atBottomCenterOf(floor.above());
            sc.put(MIDDLE, middle);
            sc.player().connection.teleport(middle.x, middle.y, middle.z + 12, 180, 22);
        });
        s.ticks(30).server("a board on it", sc -> {
            Vec3 at = sc.get(MIDDLE);
            sc.server().getCommands().performPrefixedCommand(
                    sc.player().createCommandSourceStack().withPosition(at).withRotation(Vec2.ZERO),
                    "es spawn " + ChessCourt.BOARD);
        });
        s.step("no lessons for a new player over the picture", ctx -> ctx.mc().getTutorial().setStep(TutorialSteps.NONE));
        s.waitUntil("the board is shown", ctx -> !Stage.shown().isEmpty());
        s.server("the board stands where it was put", sc -> {
            ChessTableComponent table = table(sc);
            sc.check("a table", table != null);
            sc.put(MIDDLE, table.hostEntity().position());
        });
    }

    @Nullable
    static ChessTableComponent table(ServerContext sc) {
        Vec3 at = sc.get(MIDDLE);
        List<StudioEntity> boards = sc.level().getEntities(
                ESEntities.STUDIO_ENTITY.get(), new AABB(at, at).inflate(24), entity -> ESEntityRuntime.find(entity, ChessTableComponent.class) != null);
        return boards.isEmpty() ? null : ESEntityRuntime.find(boards.getFirst(), ChessTableComponent.class);
    }

    static Stage stage() {
        return Stage.shown().getFirst();
    }

    /** Presses the using key at what is looked at. */
    static void use(ScenarioBuilder s) {
        s.step("use the board", ctx -> KeyMapping.click(ctx.mc().options.keyUse.getKey())).ticks(3);
    }

    /** The player plays both sides. */
    static void alone(ScenarioBuilder s) {
        s.server("both sides by oneself", sc -> table(sc).act(
                sc.player(), ChessAct.Action.BEGIN, ChessAct.With.SELF.ordinal(), Side.WHITE.ordinal(), Level.CASUAL.number()));
    }

    /** Lays the position after {@code moves}, one at least: the pieces are put up as they stand after the last of them. */
    static void lay(ScenarioBuilder s, String label, @Nullable String fen, String... moves) {
        s.server("lay " + label, sc -> {
            Game game = fen == null ? new Game() : new Game(Position.fromFen(fen));
            for (String move : moves) {
                game.play(move);
            }
            table(sc).lay(game);
        });
        s.ticks(6);
    }

    /** Asks for {@code move} as the player whose turn it is. */
    static void play(ScenarioBuilder s, String move) {
        s.server("play " + move, sc -> {
            ChessTableComponent table = table(sc);
            Move wanted = table.game().position().parseMove(move);
            int before = table.game().moves().size();
            table.act(sc.player(), ChessAct.Action.MOVE, wanted.from().index(), wanted.to().index(),
                    wanted.promotion() == null ? -1 : wanted.promotion().ordinal());
            sc.check(move + " was made", table.game().moves().size() == before + 1);
        });
    }

    static void untilDone(ScenarioBuilder s) {
        s.ticks(4).timeoutMs(20_000).waitUntil("all is performed", ctx -> !stage().isBusy());
    }

    /** Where {@code square}'s middle is on the screen, {@code high} blocks over it, in the interface's pixels. */
    static float[] pixel(Vec3 middle, Square square, float high) {
        Vector3f at = ChessCourt.middle(square);
        double[] seen = GameSelection.toPicture(middle.add(at.x, at.y + high, at.z));
        var window = Minecraft.getInstance().getWindow();
        return new float[] {(float) seen[0] * window.getGuiScaledWidth(), (float) seen[1] * window.getGuiScaledHeight()};
    }
}
