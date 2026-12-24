package com.lowdragmc.esexamples.cinderfall.test;

import static com.lowdragmc.esexamples.cinderfall.test.BladeFinishGameTest.*;
import static com.lowdragmc.esexamples.cinderfall.test.DreadmawGameTest.*;
import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;

import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.sequence.SequencePlayer;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.cinderfall.BowFinish;
import com.lowdragmc.esexamples.cinderfall.BowMoves;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** How the dragon dies to the bow on the server ({@link BowFinish}): thrown back, or shot down out of the air. */
@GameTestHolder(ESExamples.MOD_ID)
public final class BowFinishGameTest {

    private BowFinishGameTest() {}

    private static final Weapon BOW =
            new Weapon(CinderfallItems.XINGQI, BowMoves.Shot.FULL.damage(), BowFinish.ID);

    /** Ticks into its climb it is well up by. */
    private static final int UP_BY = 44;

    /**
     * Shot on its feet it is thrown on from whoever shot it, who stays where they are and is not hurt; it dies its death
     * there and burns away, and they have their moves again.
     */
    @GameTest(template = "empty", batch = "xingqi_finish", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void theBowsLastArrowPlaysItsFinish(GameTestHelper helper) {
        Vec3[] stood = {null};
        killed(helper, BOW, 16, BladeFinishGameTest::cutAt, (scene, t) -> {
            if (t == 3) {
                plays(helper, scene, BowFinish.Fall.THROWN);
                stood[0] = scene.striker().position();
            }
            if (t == 60) {
                lies(helper, scene);
                assertTrue(helper, "⭐ thrown on from them: " + apart(scene), apart(scene) > 16 + 3);
                assertTrue(helper, "⭐ who stay where they are", scene.striker().position().distanceTo(stood[0]) < 0.5);
                assertTrue(helper, "⭐ and are not hurt meanwhile", !hurts(scene.striker()));
            }
            if (scene.dragon().isRemoved()) {
                assertTrue(helper, "⭐ whoever shot it is free again", !scene.finishes()
                        && !AbilitySystems.of(scene.striker()).hasTag(EsGameplayTags.STATE_ACTING));
                return true;
            }
            assertTrue(helper, "⭐ gone inside 15 seconds", t < 300);
            return false;
        });
    }

    /** From right before it, it is thrown as far as the sequence needs between them. */
    @GameTest(template = "empty", batch = "xingqi_finish_near", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void shotFromNearItIsThrownFurther(GameTestHelper helper) {
        killed(helper, BOW, 5, BladeFinishGameTest::cutAt, (scene, t) -> {
            if (t < 60) {
                return false;
            }
            lies(helper, scene);
            assertTrue(helper, "⭐ far enough from them: " + apart(scene), apart(scene) >= 12.8);
            return true;
        });
    }

    /** Shot in the air it comes down on the ground, its head to whoever shot it, and is finished there. */
    @GameTest(template = "empty", batch = "xingqi_finish_aloft", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void shotInTheAirItComesDown(GameTestHelper helper) {
        killed(helper, BOW, 18, (scene, t) -> {
            if (t == KILLED) {
                takesOff(helper, scene);
            }
        }, (scene, t) -> {
            if (t == UP_BY) {
                assertTrue(helper, "up in the air", scene.dragon().getY() > scene.middle().y + 3
                        && ESEntityRuntime.find(scene.dragon(), CharacterMovementComponent.class).isAirborne());
                scene.cut();
            }
            if (t == UP_BY + 3) {
                plays(helper, scene, BowFinish.Fall.SHOT_DOWN);
            }
            if (t < UP_BY + 60) {
                return false;
            }
            lies(helper, scene);
            return true;
        });
    }

    /** Killed by something else than the bow, whoever holds one standing by, it dies its own death. */
    @GameTest(template = "empty", batch = "xingqi_finish_other", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void killedByAnythingElseItDiesItsOwnDeath(GameTestHelper helper) {
        killed(helper, BOW, 16, (scene, t) -> {
            if (t == KILLED) {
                scene.dragon().hurt(scene.striker().damageSources().playerAttack(scene.striker()), 1e6f);
            }
        }, (scene, t) -> t > 4 && itsOwnDeath(helper, scene));
    }

    /** With no room to lie in, walls round about, it dies where it is. */
    @GameTest(template = "empty", batch = "xingqi_finish_walls", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void withNoRoomForItItDiesItsOwnDeath(GameTestHelper helper) {
        killed(helper, BOW, 5, (scene, t) -> {
            if (t == 3) {
                walls(helper, scene.middle(), Blocks.STONE.defaultBlockState());
            }
            cutAt(scene, t);
        }, (scene, t) -> {
            boolean seen = t > 4 && itsOwnDeath(helper, scene);
            if (seen) {
                walls(helper, scene.middle(), Blocks.AIR.defaultBlockState());
            }
            return seen;
        });
    }

    private static void plays(GameTestHelper helper, Scene scene, BowFinish.Fall fall) {
        SequencePlayer sequence = scene.sequence();
        assertTrue(helper, "⭐ the sequence plays, with the two of them", sequence != null
                && sequence.holds(scene.dragon()) && sequence.holds(scene.striker()));
        assertTrue(helper, "⭐ the dragon goes along: " + playing(scene.dragon()),
                playing(scene.dragon()).contains(fall.file()));
        assertTrue(helper, "⭐ whoever shot it does nothing else meanwhile", scene.finishes());
    }

    /** On the ground, its head to whoever shot it. */
    private static void lies(GameTestHelper helper, Scene scene) {
        assertEq(helper, "⭐ on the ground", scene.middle().y, scene.dragon().getY(), 0.05);
        Vec3 to = scene.striker().position().subtract(scene.dragon().position());
        float facing = (float) Math.toDegrees(Mth.atan2(-to.x, to.z));
        assertTrue(helper, "⭐ facing them, " + scene.dragon().yBodyRot + " for " + facing,
                Math.abs(Mth.wrapDegrees(scene.dragon().yBodyRot - facing)) < 5);
    }

    private static double apart(Scene scene) {
        return scene.striker().position().subtract(scene.dragon().position()).horizontalDistance();
    }
}
