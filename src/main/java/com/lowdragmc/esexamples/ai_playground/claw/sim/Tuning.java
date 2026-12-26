package com.lowdragmc.esexamples.ai_playground.claw.sim;

/** What makes the machine feel as it does; blocks, seconds, kilograms. A copy may be changed to try something out. */
public final class Tuning {
    /** How many times larger the physics' space is: Box3D's tolerances are made for bodies of about a metre. */
    public float scale = 10f;
    public int stepsPerTick = 6;
    public int subSteps = 4;
    /** Toys in a box fall gentler than the world outside does. */
    public float gravity = 16f;
    public float contactHertz = 30f;
    public float contactDamping = 10f;
    /** How fast overlap is pushed apart. */
    public float contactSpeed = 0.3f;

    public float carriageSpeed = 0.85f;
    public float carriageAcceleration = 3.2f;
    public float homeSpeed = 0.7f;
    public float cableTop = 0.28f;
    public float lowerSpeed = 1.1f;
    public float liftSpeed = 0.65f;
    public float liftAcceleration = 1.6f;

    public float headMass = 2.6f;
    public float fingerMass = 0.18f;
    public float fingerFriction = 0.9f;
    public float openAngle = 45f;
    /** Radians a second the fingers' motors aim for. */
    public float closeSpeed = 3f;
    /** What a finger pushes its tip with at most, newtons: as it closes, and then as it holds. */
    public float closeForce = 22f;
    public float gripForce = 8.5f;
    public float openForce = 30f;
    /** What brings the claw's head upright, and how strongly at most (newton-blocks). */
    public float uprightHertz = 1.2f;
    public float uprightTorque = 3f;

    public Tuning copy() {
        Tuning copy = new Tuning();
        copy.scale = scale;
        copy.stepsPerTick = stepsPerTick;
        copy.subSteps = subSteps;
        copy.gravity = gravity;
        copy.contactHertz = contactHertz;
        copy.contactDamping = contactDamping;
        copy.contactSpeed = contactSpeed;
        copy.carriageSpeed = carriageSpeed;
        copy.carriageAcceleration = carriageAcceleration;
        copy.homeSpeed = homeSpeed;
        copy.cableTop = cableTop;
        copy.lowerSpeed = lowerSpeed;
        copy.liftSpeed = liftSpeed;
        copy.liftAcceleration = liftAcceleration;
        copy.headMass = headMass;
        copy.fingerMass = fingerMass;
        copy.fingerFriction = fingerFriction;
        copy.openAngle = openAngle;
        copy.closeSpeed = closeSpeed;
        copy.closeForce = closeForce;
        copy.gripForce = gripForce;
        copy.openForce = openForce;
        copy.uprightHertz = uprightHertz;
        copy.uprightTorque = uprightTorque;
        return copy;
    }
}
