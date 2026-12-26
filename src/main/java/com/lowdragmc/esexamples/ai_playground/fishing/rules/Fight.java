package com.lowdragmc.esexamples.ai_playground.fishing.rules;

import com.lowdragmc.esexamples.ai_playground.fishing.rules.Manner.Habit;
import java.util.Random;
import org.joml.Vector3f;

/**
 * One fish at one line. The fish goes where its kind goes and pulls while it is fresh; who holds the rod reels, lets it have
 * line, and leans the rod against its way. Too tight for too long and the line snaps, slack for too long and it is rid of
 * the hook.
 */
public final class Fight {

    public enum End {
        LANDED,
        /** Pulled too hard for too long. */
        SNAPPED,
        /** The line hung slack: it spat the hook out. */
        LOOSE,
        /** It shook the hook out in the air. */
        THROWN,
        /** The line went over a rock. */
        FRAYED,
        /** All the line was out. */
        EMPTY
    }

    /** What one holds: how much the line bears, how fast the reel takes it in, blocks a second, and how much there is. */
    public record Gear(float bears, float reels, float line) {}

    private static final float DT = 0.05f;
    /** What reeling adds to the pull. */
    private static final float REELING = 0.34f;
    /** Untouched, the reel lets line go at this part of what the line bears. */
    private static final float SLIPS = 0.80f;
    /** It throws itself into whatever it begins, for so many seconds: then one had better not be reeling hard. */
    private static final float SURGE = 0.55f;
    /** As near as this it is lifted aboard, if it is tired enough. */
    public static final float NEAR = 2.6f;
    public static final float TIRED = 0.30f;

    public final Kind kind;
    /** How big it is for its kind, about 1. */
    public final float size;
    public final Vector3f fish = new Vector3f();
    /** How it goes, blocks a second. */
    public final Vector3f way = new Vector3f();
    /** 1 fresh, 0 it has no more. */
    public float stamina = 1f;
    /** How much line is out, blocks. */
    public float out;
    /** How hard the line pulls, by what the first line bears; and by what this one does. */
    public float tension;
    public float strain;
    /** 0 to 1: at 1 the line snaps, the hook is out of its mouth, the line is worn through. */
    public float snap;
    public float loose;
    public float torn;
    public float frayed;
    /** What it does, and on which side, −1 or 1 towards x as one looks from the rod. */
    public Manner manner = Manner.RUN;
    public int side = 1;
    /** Whether it is out of the water. */
    public boolean leaps;
    public End end;
    public int ticks;
    private float effort = 1f;
    private float left;
    private float lasts;
    /** Seconds in the air. */
    private float air;

    private final Random random;
    private final Vector3f along = new Vector3f();
    private final Vector3f goes = new Vector3f();
    private final Vector3f away = new Vector3f();

    public Fight(Kind kind, float size, Vector3f at, Vector3f tip, Random random) {
        this.kind = kind;
        this.size = size;
        this.random = random;
        fish.set(at);
        out = at.distance(tip) + 0.2f;
        side = random.nextBoolean() ? 1 : -1;
        // away it goes
        begin(new Habit(kind == Kind.CRAB ? Manner.SULK : Manner.RUN, 1f, 0.6f, 0.9f, 1f));
    }

    private void begin(Habit habit) {
        manner = habit.manner();
        effort = habit.effort();
        left = lasts = habit.least() + (habit.most() - habit.least()) * random.nextFloat();
        leaps = false;
        if (random.nextFloat() < 0.6f) {
            side = -side;
        }
    }

    private void next() {
        float all = 0f;
        for (Habit habit : kind.habits) {
            all += weight(habit);
        }
        float pick = random.nextFloat() * all;
        for (Habit habit : kind.habits) {
            pick -= weight(habit);
            if (pick <= 0f) {
                begin(habit);
                return;
            }
        }
        begin(kind.habits.getLast());
    }

    private float weight(Habit habit) {
        if (habit.manner() == manner && manner != Manner.JERK && manner != Manner.BEAT) {
            return 0f;
        }
        return switch (habit.manner()) {
            // the more tired, the more it rests
            case REST -> habit.weight() * (0.5f + 1.2f * (1f - stamina));
            case JUMP -> fish.y < -5f || stamina < 0.25f ? 0f : habit.weight();
            case ROUND -> stamina < 0.2f ? 0f : habit.weight();
            default -> habit.weight();
        };
    }

    /** How hard it pulls now, by what the first line bears. */
    public float pull() {
        float now = effort * (0.36f + 0.64f * stamina);
        float gone = lasts - left;
        if (manner == Manner.JERK) {
            now *= gone % 0.8f < 0.42f ? 1.12f : 0.3f;
        } else if (manner == Manner.BEAT) {
            now *= gone % 1.3f < 0.85f ? 1.08f : 0.12f;
        }
        if (gone < SURGE && effort > 0.5f && ticks > 20) {
            now *= 1.34f;
        }
        return kind.might.pull() * (0.72f + 0.28f * size) * now;
    }

    /** How well the rod is leant, −1 to the wrong side, 1 right against its way. */
    public float leans(float lean) {
        float sideways = manner.side;
        return sideways < 0.3f ? 0f : -Math.signum(side) * Math.clamp(lean, -1f, 1f) * Math.min(1f, sideways + 0.25f);
    }

    /**
     * One tick.
     *
     * @param tip the rod's tip
     * @param lean how the rod is leant, −1 to 1, 1 to the side of x as one looks from the rod
     * @param reel whether one reels, and
     * @param give whether one lets it have line
     */
    public void step(Vector3f tip, float lean, boolean reel, boolean give, Gear gear, double tick, float weather) {
        if (end != null) {
            return;
        }
        ticks++;
        left -= DT;
        if (left <= 0f) {
            next();
        }
        fish.sub(tip, along);
        float far = Math.max(0.05f, along.length());
        along.div(far);
        float pull = pull();
        head(tip, far);
        // the part of its way that goes along the line pulls most
        float outward = Math.clamp(goes.dot(along), 0f, 1f);
        float well = leans(lean);
        float held = pull * (0.42f + 0.58f * outward) * (1f - 0.20f * well);
        boolean taut = far >= out - 0.15f;
        float wants;
        if (give) {
            wants = Math.min(held, 0.14f);
        } else if (reel) {
            wants = held + REELING * (0.75f + 0.25f * gear.reels() / 2f);
        } else {
            wants = held;
        }
        if (!taut) {
            wants = reel ? 0.10f : 0f;
        }
        tension += (wants - tension) * 0.30f;
        strain = tension / gear.bears();
        // it goes its way, as fast as the line lets it
        float speed = kind.might.speed() * Math.min(1.1f, pull / kind.might.pull());
        if (!give && taut) {
            speed *= reel ? 0.45f : 0.75f;
        }
        way.lerp(goes.mul(speed, new Vector3f()), 0.22f);
        fish.fma(DT, way);
        keep(tick, weather);
        // the line: out with the fish, in with the reel
        fish.sub(tip, along);
        far = Math.max(0.05f, along.length());
        along.div(far);
        if (give) {
            out = Math.max(far, out + 0.4f * DT);
        } else if (far > out) {
            float slips = SLIPS * gear.bears();
            if (tension > slips) {
                out = Math.min(far, out + (tension - slips) * 14f * DT + 0.02f);
            }
            // held: it swings round at the end of the line
            fish.fma(out - far, along);
            far = out;
        }
        if (reel) {
            float gains = gear.reels() * (out - far > 0.4f ? 2.8f : Math.clamp(1.25f - held / gear.bears() * 1.15f, 0.06f, 1f));
            // from the sand it has to be lifted first
            out = Math.max(1f, out - gains * (manner == Manner.SULK && stamina > 0.3f ? 0.45f : 1f) * DT);
            if (far > out) {
                fish.fma(out - far, along);
                far = out;
            }
        }
        keep(tick, weather);
        tire(well, reel, give, taut);
        endings(tip, far, gear, give);
    }

    /** Where it wants to go, into {@link #goes}. */
    private void head(Vector3f tip, float far) {
        float flat = Math.max(1e-3f, (float) Math.sqrt(along.x * along.x + along.z * along.z));
        float ox = along.x / flat;
        float oz = along.z / flat;
        // the side of x as one looks along the line from the rod
        goes.set(ox * manner.out + oz * side * manner.side, manner.up, oz * manner.out - ox * side * manner.side);
        if (manner == Manner.ROUND) {
            Bottle.Solid nearest = null;
            float best = 14f;
            for (Bottle.Solid solid : Bottle.SOLIDS) {
                float there = solid.clear(fish, away);
                if (there < best) {
                    best = there;
                    nearest = solid;
                }
            }
            if (nearest != null) {
                // to behind it, seen from the rod
                nearest.nearest(fish, away);
                away.add(ox * (nearest.r() + 1f), 0f, oz * (nearest.r() + 1f)).sub(fish);
                if (away.lengthSquared() > 0.5f) {
                    goes.set(away);
                }
            }
        }
        if (manner == Manner.JUMP && !leaps) {
            goes.y = 1.6f;
        }
        if (goes.lengthSquared() < 1e-4f) {
            goes.set(ox, 0f, oz);
        }
        goes.normalize();
        if (!leaps) {
            float free = Bottle.clear(fish, away);
            if (free < 1.4f && !(manner == Manner.SULK && away.y > 0.9f)) {
                goes.fma((1.4f - free) * 1.1f, away).normalize();
            }
        }
    }

    /** Within the glass, and under the water unless it leaps. */
    private void keep(double tick, float weather) {
        float top = Water.high(fish.x, fish.z, tick, weather) - 0.12f;
        if (manner == Manner.JUMP && !leaps && fish.y >= top - 0.15f && left > 0.3f) {
            leaps = true;
            air = 0f;
            left = Math.max(left, 0.75f);
            way.y = 4.2f + 1.4f * stamina;
        } else if (leaps) {
            air += DT;
            way.y = 4.2f + 1.4f * stamina - 13f * air;
            if (fish.y < top && way.y < 0f) {
                leaps = false;
                left = Math.min(left, 0.05f);
            }
        }
        if (!leaps && fish.y > top) {
            fish.y = top;
            way.y = Math.min(way.y, 0f);
        }
        Bottle.pushOut(fish, 0.25f);
    }

    private void tire(float well, boolean reel, boolean give, boolean taut) {
        float work = taut ? 0.45f + 0.75f * Math.min(1.1f, strain) : 0.1f;
        if (give) {
            work = 0.35f;
        }
        if (manner == Manner.REST) {
            // left alone it gets its breath back
            work = reel && taut ? 1.1f : -0.35f;
        }
        stamina = Math.clamp(stamina - kind.might.tires() * work * (1f + 0.5f * well) * DT, 0f, 1f);
    }

    private void endings(Vector3f tip, float far, Gear gear, boolean give) {
        if (strain > 1f) {
            snap += (0.30f + (strain - 1f) * 3.0f) * DT;
        } else {
            snap = Math.max(0f, snap - 0.55f * DT);
        }
        boolean slack = tension < 0.05f;
        if (slack) {
            loose += DT / kind.might.slack();
        } else {
            loose = Math.max(0f, loose - DT * (give ? 0.2f : 0.9f));
        }
        if (leaps && tension > 0.2f * gear.bears()) {
            torn += (tension / gear.bears() - 0.2f) * 1.2f * DT;
        } else {
            torn = Math.max(0f, torn - 0.08f * DT);
        }
        if (Bottle.between(tip, fish) != null && !slack) {
            frayed += (0.10f + 0.28f * Math.min(1.2f, strain)) * DT;
        } else {
            frayed = Math.max(0f, frayed - 0.02f * DT);
        }
        if (snap >= 1f) {
            end = End.SNAPPED;
        } else if (loose >= 1f) {
            end = End.LOOSE;
        } else if (torn >= 1f) {
            end = End.THROWN;
        } else if (frayed >= 1f) {
            end = End.FRAYED;
        } else if (out > gear.line()) {
            end = End.EMPTY;
        } else if (far <= NEAR && !leaps) {
            if (stamina <= TIRED) {
                end = End.LANDED;
            } else if (manner != Manner.RUN) {
                begin(new Habit(Manner.RUN, 1f, 0.7f, 1.2f, 1.1f));
            }
        }
    }

    /** Its pull on the boat, along the line. */
    public Vector3f drags(Vector3f tip, Vector3f to) {
        return fish.sub(tip, to).normalize(tension);
    }
}
