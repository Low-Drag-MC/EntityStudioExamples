package com.lowdragmc.esexamples.vehicle.sim;

import java.util.Arrays;

/**
 * How much of the body's mass rests on each spring, for the spring's resting force and its damping.
 *
 * @implNote Unreal {@code FSuspensionUtility::ComputeSprungMasses} (SuspensionUtility.cpp:7-236) and the fallback of
 *     {@code SetupSuspension} (ChaosWheeledVehicleMovementComponent.cpp:1646-1655). Unreal calls the overload that
 *     takes positions relative to the body's origin, not its centre of mass, so the same is done here. Positions are
 *     the springs' horizontal coordinates; the result does not depend on which two horizontal axes are used.
 */
public final class SprungMasses {

    private SprungMasses() {}

    /**
     * The mass on each spring: one spring carries everything; two share by where the centre of mass falls between
     * them; three or more get the most even split that still balances. When no non-negative balanced split exists,
     * every spring gets an equal share.
     *
     * @param positions per spring {a, b}: its two horizontal coordinates relative to the point the body balances on
     *     (the centre of mass in principle; the body's origin as Unreal and {@link VehicleSimulation} pass it)
     */
    public static double[] compute(double[][] positions, double totalMass) {
        double[] out = new double[positions.length];
        if (!solve(positions, totalMass, out)) {
            Arrays.fill(out, positions.length == 0 ? 0 : totalMass / positions.length);
        }
        return out;
    }

    /** The balanced split, or false where Unreal's solver gives up. Fills {@code out} either way. */
    static boolean solve(double[][] positions, double totalMass, double[] out) {
        int count = positions.length;
        Arrays.fill(out, 0);
        if (count == 0 || totalMass <= VehicleSimulation.SMALL_NUMBER) {
            return false;
        }
        if (count == 1) {
            out[0] = totalMass;
            return true;
        }
        if (count == 2) {
            double ax = positions[0][0];
            double ay = positions[0][1];
            double diffX = positions[1][0] - ax;
            double diffY = positions[1][1] - ay;
            double dist = Math.sqrt(diffX * diffX + diffY * diffY);
            if (dist <= VehicleSimulation.SMALL_NUMBER) {
                out[0] = out[1] = totalMass * 0.5;
                return true;
            }
            double distInv = 1 / dist;
            double dirDotA = diffX * distInv * ax + diffY * distInv * ay;
            // The share of the way from the first spring to the second at which the balance point lies is the second
            // spring's share of the mass. Unreal gives it to the first (SuspensionUtility.cpp:87), which loads the
            // spring farther from the balance point more; the two agree only when it lies halfway.
            out[1] = -totalMass * dirDotA * distInv;
            out[0] = totalMass - out[1];
            return out[0] >= 0 && out[1] >= 0;
        }
        double n = count;
        double averageMass = totalMass / n;
        double sumX = 0;
        double sumY = 0;
        double xDotX = 0;
        double yDotY = 0;
        double xDotY = 0;
        for (double[] p : positions) {
            sumX += p[0];
            sumY += p[1];
            xDotX += p[0] * p[0];
            yDotY += p[1] * p[1];
            xDotY += p[0] * p[1];
        }
        // Unreal subtracts XDotY * Count here (SuspensionUtility.cpp:190) where the determinant of L^T L has
        // XDotY^2 * Count. The two agree whenever XDotY is 0, which every left/right symmetric layout gives, and only
        // the correct one balances anything else.
        double det = xDotX * yDotY * n + 2 * xDotY * sumX * sumY - yDotY * sumX * sumX - xDotX * sumY * sumY
                - xDotY * xDotY * n;
        if (Math.abs(det) <= VehicleSimulation.SMALL_NUMBER) {
            return false;
        }
        double detInv = 1 / det;
        double inv00 = (n * yDotY - sumY * sumY) * detInv;
        double inv01 = (sumX * sumY - n * xDotY) * detInv;
        double inv02 = (sumY * xDotY - sumX * yDotY) * detInv;
        double inv11 = (n * xDotX - sumX * sumX) * detInv;
        double inv12 = (sumX * xDotY - sumY * xDotX) * detInv;
        double inv22 = (xDotX * yDotY - xDotY * xDotY) * detInv;
        double b0 = 2 * averageMass * sumX;
        double b1 = 2 * averageMass * sumY;
        double b2 = 2 * averageMass * n - 2 * totalMass;
        double lambda0 = inv00 * b0 + inv01 * b1 + inv02 * b2;
        double lambda1 = inv01 * b0 + inv11 * b1 + inv12 * b2;
        double lambda2 = inv02 * b0 + inv12 * b1 + inv22 * b2;
        for (int i = 0; i < count; i++) {
            double l = positions[i][0] * lambda0 + positions[i][1] * lambda1 + lambda2;
            out[i] = averageMass - 0.5 * l;
            if (out[i] < 0) {
                return false;
            }
        }
        return true;
    }
}
