package com.lowdragmc.esexamples.vehicle.sim;

/**
 * Turns the steering input into each wheel's steering angle.
 *
 * @implNote Unreal {@code FSimpleSteeringSim} (SteeringSystem.h:87-127), {@code FAckermannSim}
 *     (SteeringSystem.cpp:8-52) and {@code FSteeringUtility} (SteeringUtility.h:27-108), used by
 *     {@code ProcessSteering} (ChaosWheeledVehicleMovementComponent.cpp:720-760).
 */
public final class SteeringSim {

    private SteeringSim() {}

    /**
     * The steering's speed curve as the simulation reads it: sampled over 0..its last key and scaled so its peak is 1
     * ({@code FillSteeringSetup}, ChaosWheeledVehicleMovementComponent.h:490-502). Empty for an empty curve or one
     * whose last key is at zero, which Unreal would loop on forever.
     */
    public static Curves.Graph speedGraph(VehicleSteeringSettings s) {
        float peak = Curves.maxValue(s.steeringCurve);
        return Curves.graph(s.steeringCurve, peak > 0f ? 1f / peak : 0f);
    }

    /**
     * The share of steering left at {@code forwardSpeed} (m/s, signed), read from {@link #speedGraph}. Reversing
     * reads the curve below its first key. An empty graph leaves full steering.
     */
    public static double speedScale(Curves.Graph speedGraph, double forwardSpeed) {
        return speedGraph.isEmpty() ? 1 : speedGraph.evaluateY(forwardSpeed);
    }

    /**
     * One wheel's angle in degrees, positive to the right.
     *
     * @param steering the steering input already scaled by {@link #speedScale}
     * @param wheelSide the wheel's lateral position, positive on the right
     * @param ackermann the linkage for {@link SteeringType#ACKERMANN}, else unused
     * @implNote {@code GetSteeringAngle}, SteeringSystem.h:92-127.
     */
    public static double steeringAngle(VehicleSteeringSettings s, Ackermann ackermann, double steering,
            double maxSteeringAngle, double wheelSide) {
        return switch (s.steeringType) {
            case ANGLE_RATIO -> {
                // the wheel on the side being turned toward is the inner one and gets the full angle
                boolean inner = steering * wheelSide > 0;
                yield steering * (inner ? maxSteeringAngle : maxSteeringAngle * s.angleRatio);
            }
            case ACKERMANN -> {
                double max = ackermann.maxAngle();
                if (!(max > 0)) {
                    yield 0;
                }
                double[] lr = ackermann.angles(-steering);
                double angle = wheelSide < 0 ? -lr[0] : lr[1];
                yield angle * (maxSteeringAngle / max);
            }
            case SINGLE_ANGLE -> maxSteeringAngle * steering;
        };
    }

    /**
     * A steering-rack linkage sized from the car's track and wheelbase; gives the left and right wheel angles for a
     * rack position.
     *
     * @implNote {@code FAckermannSim}, SteeringSystem.cpp:34-52, with {@code FSteeringUtility}. Unreal moves the rack
     *     by 10 cm at full input ({@code SteerInputScaling}); that is 0.1 m here, every other length is in the car's
     *     own scale and needs no conversion.
     */
    public static final class Ackermann {

        static final double STEER_INPUT_SCALING = 0.1;

        private final double c2x;
        private final double c2y;
        private final double r1;
        private final double r2;
        private final double restAngle;
        private final double maxAngle;

        /** @param trackWidth and {@code wheelBase}: full width and length of the wheel layout, metres */
        public Ackermann(double trackWidth, double wheelBase) {
            double beta = Math.toDegrees(Math.atan2(trackWidth * 0.5, wheelBase));
            double r = trackWidth / 8.0;
            double h = r * Math.cos(Math.toRadians(beta));
            double sLen = trackWidth - 2.0 * r * Math.sin(Math.toRadians(beta));
            this.c2x = trackWidth * 0.5;
            this.c2y = h;
            this.r1 = sLen * 0.5;
            this.r2 = r;
            this.restAngle = rodAngle(false, 0);
            double[] full = angles(1.0);
            this.maxAngle = Math.max(Math.abs(full[0]), Math.abs(full[1]));
        }

        /** The largest wheel angle at full input, degrees. */
        public double maxAngle() {
            return maxAngle;
        }

        /** {left, right} wheel angles, degrees, for {@code input}. {@code CalculateAkermannAngle}, cpp:8-15. */
        public double[] angles(double input) {
            return new double[] {
                rodAngle(true, input * STEER_INPUT_SCALING) - restAngle,
                rodAngle(false, input * STEER_INPUT_SCALING) - restAngle
            };
        }

        /** {@code FSteeringUtility::CalculateAkermannAngle}, SteeringUtility.h:62-87. */
        private double rodAngle(boolean flip, double input) {
            if (flip) {
                input = -input;
            }
            double c1x = input;
            double relX = c2x - c1x;
            double relY = c2y;
            double angle = Math.atan2(relY, relX);
            double d = Math.sqrt(relX * relX + relY * relY);
            double ix = 0;
            double iy = 0;
            // IntersectTwoCircles leaves the point at the origin when the circles miss (SteeringUtility.h:27-46).
            if (!(d > r1 + r2) && !(d < r1 - r2)) {
                double twoD = d * 2.0;
                double r1Sq = r1 * r1;
                double r2Sq = r2 * r2;
                double dSq = d * d;
                ix = (dSq - r2Sq + r1Sq) / twoD;
                double k = dSq - r2Sq + r1Sq;
                iy = Math.sqrt(Math.max(0, 4.0 * dSq * r1Sq - k * k)) / twoD;
            }
            iy = -iy;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double armX = ix * cos - iy * sin;
            double armY = ix * sin + iy * cos;
            double ptX = c1x + armX;
            double ptY = armY;
            return Math.toDegrees(Math.atan2(c2x - ptX, c2y - ptY));
        }
    }
}
