package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.esexamples.ai_playground.fishing.Chart;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Tackle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** What this client's player is shown how to do, each until they have done it often enough. */
final class Lessons {

    enum Lesson {
        CAST(2),
        WAIT(2),
        ROW(4),
        SELL(1),
        // these two count the ticks they were shown
        DEPTH(400),
        GOAL(240),
        /** Shown whenever one looks at the door. */
        LEAVE(Integer.MAX_VALUE);

        final int often;

        Lesson(int often) {
            this.often = often;
        }

        /** What its text is filled in with. */
        Object[] with() {
            return switch (this) {
                case GOAL -> new Object[] {Voyage.NEEDS};
                case ROW -> Stream.of("forward", "left", "back", "right", "sneak").map(key -> Component.keybind("key." + key)).toArray();
                default -> new Object[0];
            };
        }
    }

    /** From here towards the cork one stands before the door, and looks at it when turned this far back. */
    private static final float DOOR = 3f;
    private static final float BACK = 2.3f;

    private static final Map<Lesson, Integer> DONE = new EnumMap<>(Lesson.class);

    private Lessons() {}

    static void did(Lesson lesson) {
        DONE.merge(lesson, 1, Integer::sum);
    }

    /** One more tick of it on the screen. */
    static void seen(@Nullable Lesson lesson) {
        if (lesson == Lesson.DEPTH || lesson == Lesson.GOAL) {
            did(lesson);
        }
    }

    static boolean knows(Lesson lesson) {
        return DONE.getOrDefault(lesson, 0) >= lesson.often;
    }

    /** What to show now, or null. */
    @Nullable
    static Lesson now(SeaView view, Chart.Sailor me, Tackle tackle, Angling.Offer offer) {
        if (view.notices.card() != null || view.chart().phase() == Voyage.Phase.DAWN || view.old.now() != null && view.old.now().who() >= 0) {
            return null;
        }
        Lesson lesson = switch (tackle.state) {
            case HOME -> {
                if (me.boat() >= 0 && me.seat() == 0 && !knows(Lesson.ROW)) {
                    yield Lesson.ROW;
                }
                if (offer != Angling.Offer.NONE) {
                    yield null;
                }
                Vector3f at = view.eye(me, 1f);
                if (me.boat() < 0 && at != null && at.z < DOOR && Math.abs(view.place().rulesYaw(Minecraft.getInstance().player.getYRot())) > BACK) {
                    yield Lesson.LEAVE;
                }
                if (!knows(Lesson.CAST)) {
                    yield Lesson.CAST;
                }
                yield me.boat() < 0 && me.bag() > 0 && !knows(Lesson.SELL) ? Lesson.SELL : knows(Lesson.WAIT) ? Lesson.GOAL : null;
            }
            case SWIMS -> knows(Lesson.WAIT) ? Lesson.DEPTH : Lesson.WAIT;
            default -> null;
        };
        return lesson == null || knows(lesson) ? null : lesson;
    }
}
