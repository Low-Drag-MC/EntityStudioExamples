package com.lowdragmc.esexamples.ai_playground.claw.sim;

import java.util.List;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * One kind of toy, as {@code toys.json} has it. Lengths are blocks in the toy's own space: it stands on y 0 and faces
 * +z, as a model file does.
 *
 * @param index where it is in the table, which is what is sent
 * @param value coins a won one pays
 * @param metal whether the magnet pulls it
 * @param big whether it is the one that comes last and has to be cheered up
 * @param special whether it is no toy of the shelf
 * @param grip where a good player takes it
 * @param parts the first is the trunk
 */
public record ToyKind(int index, String id, int value, float friction, boolean hard, boolean metal, boolean big,
                      boolean special, Vector3fc grip, List<Part> parts) {

    /**
     * One body of a toy. It is not turned at rest, so a pose of it is a pose of the model: rest place in, place out.
     *
     * @param to the part it hangs on, -1 for the trunk
     * @param at its middle
     * @param joint where it hangs, null for the trunk
     * @param hinge the axis it turns freely about (a wheel), null for a springy ball joint
     * @param cone degrees it may swing
     * @param twist degrees it may turn about itself
     * @param hertz how stiffly it springs back
     */
    public record Part(String name, int to, float mass, float friction, Vector3fc at, @Nullable Vector3fc joint,
                       @Nullable Vector3fc hinge, float cone, float twist, float hertz, float damping,
                       List<Form> forms) {
    }

    /** A shape of a part, in the toy's space. {@code heavy} is how much denser it is than the part's others. */
    public sealed interface Form {
        float heavy();

        record Ball(Vector3fc at, float radius, float heavy) implements Form {
        }

        record Rod(Vector3fc from, Vector3fc to, float radius, float heavy) implements Form {
        }

        record Box(Vector3fc at, Vector3fc half, float heavy) implements Form {
        }

        /** A flat or tall round piece. {@code axis} is a unit axis. */
        record Disc(Vector3fc at, Vector3fc axis, float radius, float half, float heavy) implements Form {
        }

        /** A ring lying across its axis, made of short rods. */
        record Ring(Vector3fc at, Vector3fc axis, float radius, float thick, float heavy) implements Form {
        }
    }

    public Part trunk() {
        return parts.getFirst();
    }

    public float mass() {
        float sum = 0f;
        for (Part part : parts) {
            sum += part.mass();
        }
        return sum;
    }

    /** The height it stands at. */
    public float height() {
        float top = 0f;
        for (Part part : parts) {
            for (Form form : part.forms()) {
                top = Math.max(top, switch (form) {
                    case Form.Ball ball -> ball.at().y() + ball.radius();
                    case Form.Rod rod -> Math.max(rod.from().y(), rod.to().y()) + rod.radius();
                    case Form.Box box -> box.at().y() + box.half().y();
                    case Form.Disc disc -> disc.at().y() + Math.abs(disc.axis().y()) * disc.half()
                            + (1f - Math.abs(disc.axis().y())) * disc.radius();
                    case Form.Ring ring -> ring.at().y() + ring.radius() + ring.thick();
                });
            }
        }
        return top;
    }

    /** From the trunk's middle to a place of the toy at rest. */
    public Vector3f fromTrunk(Vector3fc place) {
        return new Vector3f(place).sub(trunk().at());
    }
}
