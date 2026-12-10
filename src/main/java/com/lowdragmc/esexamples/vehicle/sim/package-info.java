/**
 * A wheeled-vehicle simulation that runs without the game: the car's settings, its per-step physics, the wheel probes
 * against block boxes and a small rigid-body integrator for running it on its own.
 *
 * <h2>Frame</h2>
 * Body-local axes are +Z forward, +Y up and +X left, so right is -X. A body's orientation is a unit quaternion taking
 * local to world. Gravity is always passed in as a world vector, and "world up" means the direction opposite to it.
 * Steering input +1 and a positive steering angle turn the car to the right.
 *
 * <h2>Units</h2>
 * SI throughout: metres (one block is one metre), kilograms, seconds, newtons, newton-metres and radians inside the
 * simulation. Settings that an author thinks of in degrees or revolutions per minute stay in those units.
 *
 * @implNote The model follows Unreal Engine 5.8 Chaos wheeled vehicles (ChaosVehiclesPlugin
 *     {@code UChaosWheeledVehicleSimulation} and ChaosVehiclesCore {@code FSimple*Sim}). Unreal works in kg/cm/s with
 *     X forward, Y right, Z up; every default and constant is converted once, here:
 *     <ul>
 *       <li>Axes: an Unreal vector (x, y, z) is (-y, z, x) here. That mapping mirrors handedness, so an axial vector
 *       (torque, angular velocity) picks up a minus sign: torques Unreal builds from basis axes times an input are
 *       negated in {@link ArcadeControl}; torques built from cross products need no change.</li>
 *       <li>Lengths: cm / 100. Wheel radius 32 cm = 0.32 m, suspension raise/drop 10 cm = 0.1 m, chassis 180 x 140
 *       cm = 1.8 x 1.4 m, Ackermann rack travel 10 cm = 0.1 m.</li>
 *       <li>Speeds: cm/s / 100. Slip and skid thresholds 20 cm/s = 0.2 m/s, sleep threshold 10 cm/s = 0.1 m/s, stop
 *       threshold 10 cm/s = 0.1 m/s, wrong-direction threshold 100 cm/s = 1 m/s, ABS activation 5 cm/s = 0.05 m/s,
 *       lateral slip-angle dead zone 0.05 cm/s = 0.0005 m/s. Steering-curve speeds in MPH are converted to m/s
 *       (1 MPH = 0.44704 m/s).</li>
 *       <li>Forces: Unreal's internal force unit kg*cm/s^2 is 0.01 N. Wheel torques the author enters in N*m are
 *       multiplied by 10000 internally there and used as N*m here. The friction-circle threshold 0.05 (internal
 *       units squared) is 5e-6 N^2.</li>
 *       <li>Stiffnesses: Unreal's spring rate is multiplied by 100 on fill (ChaosVehicleWheel.h:389), so the default
 *       250 is 25000 N/m. Cornering stiffness is multiplied by 10000 on fill (ChaosVehicleWheel.h:359): the default
 *       1000 is 100000 N per radian of slip. The lateral slip graph's values are multiplied by 10000 there
 *       (ChaosVehicleWheel.h:375), so an Unreal graph value y is y x 100 N here.</li>
 *       <li>Gravity: Unreal's -980 cm/s^2 is the magnitude of the gravity vector passed in.</li>
 *       <li>Unchanged: RPM, rad/s, degrees, ratios, damping ratios, the aerodynamic coefficients (Unreal already
 *       evaluates drag and aerofoils in m/s and N, ChaosVehicleMovementComponent.cpp:286-355), and the arcade
 *       controls, which are angular accelerations.</li>
 *     </ul>
 */
package com.lowdragmc.esexamples.vehicle.sim;
