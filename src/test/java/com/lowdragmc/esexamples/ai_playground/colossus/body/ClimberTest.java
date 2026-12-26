package com.lowdragmc.esexamples.ai_playground.colossus.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb.Phase;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climber.Left;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class ClimberTest {

    /** North, at the giant's back. */
    private static final float NORTH = 180f;

    private final Climb climb = new Climb();
    private final Want want = new Want();
    private final Vector3f at = new Vector3f();
    private Climber climber;
    private int tick = 100;

    private void on(Field field) {
        climber = new Climber(field);
        climb.tick = tick;
    }

    /** On the ground behind the giant's left calf, walking up to it until the moss is gripped. */
    private void gripTheCalf() {
        at.set(-2.5f, 0f, 2.6f);
        want.yaw = NORTH;
        want.ahead = 1f;
        for (int i = 0; i < 40 && !climb.on(); i++) {
            at.z -= 0.15f;
            tick++;
            if (!climber.meet(climb, want, tick, at, new Vector3f(0f, 0f, -3f), false)) {
                at.add(climber.push);
            }
        }
        assertEquals(Phase.CLIMB, climb.phase);
        want.ahead = 0f;
    }

    private void run(int ticks) {
        for (int i = 0; i < ticks && climb.on(); i++) {
            tick++;
            climber.step(climb, want, tick);
        }
    }

    private String held() {
        return climber.feet + " " + climb.phase + " n=" + climber.normal + " grip=" + climb.grip;
    }

    @Test
    void walkingUpToTheCalfGripsItAndTheClimbGoesUpAtTheSpeedItSays() {
        on(new Still());
        gripTheCalf();
        run(10);
        float low = climber.feet.y;
        want.ahead = 1f;
        run(20);
        assertEquals(Tuning.CLIMB_SPEED, climber.feet.y - low, 0.15f, held());
        assertEquals(Phase.CLIMB, climb.phase);
        // chest to the moss, the body along it
        Vector3f front = climber.body.transform(new Vector3f(0f, 0f, -1f));
        assertTrue(front.z < -0.95f, held());
    }

    @Test
    void theMossEndsAtItsRim() {
        on(new Still());
        gripTheCalf();
        want.right = 1f;
        run(60);
        assertEquals(Phase.CLIMB, climb.phase, held());
        float side = climber.feet.x;
        assertTrue(side > -2.5f + 0.5f && side < -2.5f + 1.2f, held());
        run(10);
        assertEquals(side, climber.feet.x, 0.02f);
    }

    @Test
    void noHopFromTheCalfReachesTheThighWhileItStands() {
        on(new Still());
        gripTheCalf();
        want.ahead = 1f;
        run(60);
        float top = climber.feet.y;
        assertTrue(top > 2.5f && top < 4.2f, held());
        want.jump = true;
        run(1);
        want.jump = false;
        run(20);
        assertEquals(top, climber.feet.y, 0.1f, held());
    }

    @Test
    void fromTheThighToTheBeltAndOverTheBackToTheShoulders() {
        on(new Still());
        want.yaw = NORTH;
        want.ahead = 1f;
        assertTrue(climber.meet(climb, want, ++tick, new Vector3f(-2.4f, 9f, 2.2f), new Vector3f(), true));
        assertEquals(Phase.CLIMB, climb.phase, held());
        run(60);
        want.jump = true;
        run(1);
        want.jump = false;
        run(12);
        assertEquals(Phase.STAND, climb.phase, held());
        assertEquals(13.12f, climber.feet.y, 0.05f, "on the belt's ledge " + held());
        // resting there
        float tired = climb.grip;
        want.ahead = 0f;
        run(40);
        assertTrue(climb.grip > tired + 30f, held());
        // over to the moss on the back's left, and up
        want.right = 1f;
        run(8);
        want.right = 0f;
        want.ahead = 1f;
        run(30);
        assertEquals(Phase.CLIMB, climb.phase, held());
        for (int i = 0; i < 300 && climber.feet.y < 20f; i++) {
            want.jump = i % 40 == 39; // from the lower moss to the higher
            run(1);
        }
        want.jump = false;
        want.ahead = 0f;
        run(5);
        assertEquals(Phase.STAND, climb.phase, held());
        assertEquals(20.1f, climber.feet.y, 0.2f, "on the shoulders " + held());
    }

    @Test
    void aGiantThatWalksAndTurnsTakesItsClimberAlongExactly() {
        Still walking = new Still(t -> {
            float s = t / 20f;
            return new Still.Moved(
                    new Vector3f(1.5f * (float) Math.sin(s), 0.4f * (float) Math.sin(6 * s), -2.8f * s),
                    new Quaternionf().rotationYXZ(0.9f * s, 0.15f * (float) Math.sin(5 * s), 0.2f * (float) Math.sin(7 * s)));
        });
        on(new Still());
        gripTheCalf();
        run(20);
        climber = new Climber(walking);
        Vector3f local = new Vector3f(climb.at);
        int bone = climb.bone;
        run(100);
        assertEquals(Phase.CLIMB, climb.phase, held());
        assertEquals(bone, climb.bone);
        assertEquals(0f, climb.at.distance(local), 1e-3f, "does not creep");
        assertEquals(0f, climber.own.length(), 0.02f);
        Vector3f ball = walking.frame(tick).toArena(bone, climb.at, new Vector3f());
        Vector3f up = climber.body.transform(new Vector3f(0f, 1f, 0f));
        assertEquals(0f, new Vector3f(climber.feet).fma(Tuning.CHEST, up).distance(ball), 1e-3f);
    }

    @Test
    void theSameWishesFromTheSameStateAreTheSameStep() {
        Still field = new Still();
        on(field);
        gripTheCalf();
        Climb other = new Climb();
        other.copyFrom(climb);
        assertTrue(other.matches(climb));
        Climber second = new Climber(field);
        want.ahead = 1f;
        want.right = 0.3f;
        for (int i = 0; i < 60; i++) {
            want.jump = i % 17 == 0;
            tick++;
            climber.step(climb, want, tick);
            second.step(other, want, tick);
            assertTrue(other.matches(climb), "tick " + i);
        }
    }

    @Test
    void shakingThrowsOffWhoeverDoesNotHangOn() {
        Still field = new Still();
        on(field);
        gripTheCalf();
        run(10);
        field.shaking = 1f;
        want.hold = true;
        run(60);
        assertEquals(Phase.CLIMB, climb.phase);
        assertTrue(climb.grip < 65f, held());
        want.hold = false;
        run(Tuning.LOOSE_TICKS + 1);
        assertEquals(Left.AIR, climber.left);
        assertFalse(climb.on());
        assertTrue(climber.velocity.z > 3f, "away from the calf " + climber.velocity);
        assertTrue(climb.cooldown > 0);
    }

    @Test
    void strengthRunsOutInTheEnd() {
        on(new Still());
        gripTheCalf();
        run(40 * 20);
        assertEquals(Left.AIR, climber.left);
        assertEquals(0f, climb.grip, 1e-3f);
    }

    @Test
    void downTheCalfToTheGround() {
        on(new Still());
        gripTheCalf();
        want.ahead = -1f;
        run(60);
        assertEquals(Left.AIR, climber.left, held());
        assertEquals(0f, climber.feet.y, 1.2f);
        assertTrue(climber.velocity.y < 1f && climber.velocity.z > 0f);
    }

    @Test
    void aSwordRaisedLongerGoesInHarderAndFindsTheSealBeforeIt() {
        on(new Still());
        gripTheCalf();
        want.ahead = 1f;
        run(18); // up to the seal
        want.ahead = 0f;
        want.strike = true;
        run(12);
        want.strike = false;
        run(1);
        assertEquals(1, climb.plunges);
        assertEquals(0, climb.plungeSeal, held());
        assertEquals(0.5f, climb.plungePower, 0.05f);
        run(Tuning.RECOVER_TICKS + 2);
        want.strike = true;
        run(Tuning.CHARGE_TICKS + 10);
        want.strike = false;
        run(1);
        assertEquals(2, climb.plunges);
        assertEquals(1f, climb.plungePower);
    }

    @Test
    void aJumpFromTheGroundCatchesTheMossAndAKickLeavesIt() {
        on(new Still());
        want.yaw = NORTH;
        at.set(-2.5f, 1.4f, 1.4f + Tuning.BALL + 0.2f);
        tick++;
        assertTrue(climber.meet(climb, want, tick, at, new Vector3f(0f, 1f, -2f), true));
        assertEquals(Phase.CLIMB, climb.phase);
        run(5);
        want.jump = true;
        run(1);
        assertEquals(Left.AIR, climber.left);
        assertTrue(climber.velocity.z > 3f && climber.velocity.y > 5f, climber.velocity.toString());
        tick++;
        assertFalse(climber.meet(climb, want, tick, at, climber.velocity, true), "not caught again at once");
    }

    @Test
    void whoeverIsInTheGiantsWayIsPutOutOfIt() {
        on(new Still());
        at.set(2.5f, 0f, 0.4f); // in its shin
        tick++;
        assertFalse(climber.meet(climb, want, tick, at, new Vector3f(), false));
        assertNotEquals(0f, climber.push.length());
        for (int i = 0; i < 5; i++) {
            at.add(climber.push);
            tick++;
            climber.meet(climb, want, tick, at, new Vector3f(), false);
        }
        assertEquals(0f, climber.push.length(), 0.02f);
        assertEquals(0f, at.y, 1e-6f);
    }
}
