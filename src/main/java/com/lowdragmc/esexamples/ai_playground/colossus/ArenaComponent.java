package com.lowdragmc.esexamples.ai_playground.colossus;

import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateIn;
import com.lowdragmc.entitystudio.core.state.ESStateOut;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESTransform;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Body;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Field;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Frame;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Hull;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Act;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Aim;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Blows;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Mind;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Poser;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Timeline;
import com.lowdragmc.esexamples.ai_playground.colossus.rules.Seals;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntSupplier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The arena, and the giant in it. The entity stands still in the middle; the giant's bones move in it, worked out on
 * both sides from the same short list of what it does and when ({@link Timeline}), by the giant's own clock.
 */
public final class ArenaComponent extends ESComponent implements Field {

    public static final String TYPE = ColossusExample.NS + ":arena";

    /** The client's own count of its ticks; a server has none. */
    static IntSupplier clientTicks = () -> 0;

    /** Client: makes what there is to see and hear of a fight, run every tick. */
    public static Function<ArenaComponent, Shown> looks;

    private static final int TOLD_EVERY = 10;
    /** The entity's yaw at which its prefab's axes are the level's. */
    private static final float STRAIGHT = 180f;

    private final Timeline timeline = new Timeline();
    /** The server's clock as it was last told. */
    private int told;

    private int lastId;
    private final Seals seals = new Seals(Body.shipped().seals.size());
    /** Ticks it took to free the giant, 0 while it is not; and the fewest anybody has needed here, 0 before that. */
    private int freedIn;

    private int quickest;

    /** Loaded once the entity is in a level; null while the model's files are missing. */
    @Nullable
    private transient GiantModel model;

    private transient Poser poser;
    private transient Blows blows;
    private transient Aim aim;
    private transient List<Mark> marks = List.of();
    private transient ESObject[] bones;

    /** Server: the clock itself. */
    private transient int now;
    /** Server: what decides on the giant's acts, asked every tick. */
    @Nullable
    private transient Consumer<ArenaComponent> mind;

    @Nullable
    private transient Fight fight;

    /** Client: the clock against its own ticks, and how far off it has lately been. */
    private transient int ahead = Integer.MIN_VALUE;

    private transient float off;
    private transient int heard;

    private transient Vec3 middle = Vec3.ZERO;

    @Nullable
    private transient Shown look;

    public ArenaComponent() {
        timeline.add(Act.of("sleep", 0));
    }

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected void defineState(ESStateSchema.Builder<ESComponent> builder) {
        super.defineState(builder);
        builder.as(ArenaComponent.class)
                .varInt("told", ESStateField.NET, a -> a.told, (a, v) -> a.told = v)
                .varInt("freed_in", ESStateField.NET, a -> a.freedIn, (a, v) -> a.freedIn = v)
                .varInt("quickest", ESStateField.NET | ESStateField.SAVE, a -> a.quickest, (a, v) -> a.quickest = v)
                .custom("seals", ESStateField.NET, ArenaComponent::writeSeals, ArenaComponent::readSeals)
                .custom("acts", ESStateField.NET, ArenaComponent::writeActs, ArenaComponent::readActs);
    }

    private static void writeSeals(ArenaComponent arena, ESStateOut out) {
        for (int i = 0; i < arena.seals.count(); i++) {
            out.f32(arena.seals.left(i));
        }
    }

    private static void readSeals(ArenaComponent arena, ESStateIn in) {
        for (int i = 0; i < arena.seals.count(); i++) {
            arena.seals.left(i, in.f32());
        }
    }

    private static void writeActs(ArenaComponent arena, ESStateOut out) {
        List<Act> acts = arena.timeline.acts();
        out.varInt(acts.size());
        for (Act act : acts) {
            out.varInt(act.id());
            out.utf(act.clip());
            out.varInt(act.start());
            out.varInt(act.from());
            out.f32(act.x());
            out.f32(act.z());
            out.f32(act.yaw());
            out.f32(act.turn());
            out.varInt(act.turnTicks());
            out.f32(act.lean());
            out.f32(act.gazeYaw());
            out.f32(act.gazePitch());
            out.varInt(act.blend());
            out.f32(act.targetX());
            out.f32(act.targetZ());
            out.varInt(act.subject() + 1);
        }
    }

    private static void readActs(ArenaComponent arena, ESStateIn in) {
        List<Act> acts = new ArrayList<>();
        for (int i = in.varInt(); i > 0; i--) {
            acts.add(new Act(
                    in.varInt(),
                    in.utf(),
                    in.varInt(),
                    in.varInt(),
                    in.f32(),
                    in.f32(),
                    in.f32(),
                    in.f32(),
                    in.varInt(),
                    in.f32(),
                    in.f32(),
                    in.f32(),
                    in.varInt(),
                    in.f32(),
                    in.f32(),
                    in.varInt() - 1));
        }
        if (!acts.isEmpty()) {
            arena.timeline.set(acts);
        }
    }

    // ---- its clock ----

    /** The giant's tick now, as this side has it: the client's runs behind by as long as word takes from the server. */
    public int clock() {
        Entity host = hostEntity();
        if (host == null || !host.level().isClientSide()) {
            return now;
        }
        return ahead == Integer.MIN_VALUE ? told : clientTicks.getAsInt() + ahead;
    }

    @Override
    protected void onStateReceived(long frame) {
        if (hostEntity() == null || !hostEntity().level().isClientSide() || told == heard) {
            return;
        }
        heard = told;
        int error = told - clock();
        if (ahead == Integer.MIN_VALUE || Math.abs(error) > 10) {
            ahead = told - clientTicks.getAsInt();
            off = 0f;
            return;
        }
        // one late packet moves nothing: only what is wrong again and again is put right, a tick at a time
        off += (error - off) * 0.25f;
        if (Math.abs(off) > 1.3f) {
            ahead += off > 0 ? 1 : -1;
            off = 0f;
        }
    }

    // ---- the giant ----

    /** Whether there is a giant to be on. */
    public boolean isReady() {
        if (model == null && hostEntity() != null) {
            model = GiantModel.load(assets());
            if (model != null) {
                poser = new Poser(model.rig(), model.body(), model.takes(), timeline);
                blows = new Blows(model.body(), poser);
                aim = new Aim(model.body(), model.rig(), model.takes(), "stomp", "slam");
                List<Mark> found = new ArrayList<>();
                for (Body.Seal seal : model.body().seals) {
                    int bone = model.rig().indexOf(seal.bone());
                    Vector3f out = model.rig().into(bone, new Quaternionf()).transform(new Vector3f(seal.out()));
                    found.add(new Mark(seal.name(), bone, model.rig().into(bone, seal.at()), out));
                }
                marks = List.copyOf(found);
            }
        }
        return model != null;
    }

    public GiantModel model() {
        return model;
    }

    public Poser poser() {
        return poser;
    }

    public Timeline timeline() {
        return timeline;
    }

    public Blows blows() {
        return blows;
    }

    public int boneCount() {
        return model.rig().size();
    }

    @Override
    public Hull hull() {
        return model.hull();
    }

    @Override
    public Frame frame(int tick) {
        return poser.frame(tick);
    }

    @Override
    public float shaking(int tick, int bone) {
        return blows.shaking(tick, bone);
    }

    @Override
    public boolean carries(int tick) {
        return blows.carries(tick);
    }

    @Override
    public List<Mark> seals() {
        return marks;
    }

    /** What is left of the seals; a server's to change, by {@link #sealsChanged}. */
    public Seals health() {
        return seals;
    }

    void sealsChanged() {
        markStateDirty();
    }

    public Aim aim() {
        return aim;
    }

    /** Whether the last seal is broken. */
    public boolean isWon() {
        return seals.broken() == seals.count();
    }

    /** Ticks from its waking to the last seal, 0 while there is one. */
    public int freedIn() {
        return freedIn;
    }

    /** The fewest it has ever taken here, 0 before that. */
    public int quickest() {
        return quickest;
    }

    /** Server: the last seal is broken, so many ticks after it woke; 0 when everything begins again. */
    void freed(int ticks) {
        freedIn = ticks;
        if (ticks > 0 && (quickest == 0 || ticks < quickest)) {
            quickest = ticks;
        }
        markStateDirty();
    }

    /** Server: whether nobody has woken the giant yet. */
    boolean isAsleep() {
        return mind == null && (fight == null || fight.stage() == Mind.Stage.ASLEEP);
    }

    /** Server: the fight, once its first tick has begun it. */
    @Nullable
    public Fight fight() {
        return fight;
    }

    /** Where the arena's middle is, on its floor; was, once it is taken away and somebody still has hold of it. */
    public Vec3 origin() {
        Entity host = hostEntity();
        middle = host == null ? middle : host.position();
        return middle;
    }

    /** Server. Has the giant do {@code act} from its start on, from wherever it then stands. */
    public Act perform(Act act) {
        Poser.Place place = poser.place(act.start());
        Act next = act.numbered(++lastId, place.x(), place.z(), place.yaw());
        timeline.add(next);
        markStateDirty();
        return next;
    }

    /** Server. Has something else decide what the giant does: a test's own order of acts. Null for its own mind. */
    public void thinkWith(@Nullable Consumer<ArenaComponent> mind) {
        this.mind = mind;
    }

    /** The act of a clip, beginning as soon as everybody can know of it. */
    public Act soon(String clip) {
        return Act.of(clip, now + Mind.LEAD);
    }

    // ---- every tick ----

    @Override
    public void updateTick(float deltaSeconds) {
        Entity host = hostEntity();
        if (host == null || !isReady()) {
            return;
        }
        if (host.level().isClientSide()) {
            pose();
            if (look == null) {
                look = looks.apply(this);
            }
            look.tick();
            return;
        }
        straighten(host);
        now++;
        if (now % TOLD_EVERY == 0) {
            told = now;
            markStateDirty();
        }
        if (now % 5 == 0) {
            Door.takeIn(this);
        }
        List<KitComponent> kits = new ArrayList<>();
        for (Player player : host.level().players()) {
            KitComponent kit = Door.within(this, player, 0) ? Door.kit(player) : null;
            if (kit == null) {
                continue;
            }
            if (!kit.isJoined()) {
                kit.join(this);
            }
            if (kit.arena() == this) {
                kits.add(kit);
            }
        }
        if (fight == null) {
            fight = new Fight(this);
        }
        fight.tick(kits, mind == null);
        if (mind != null) {
            mind.accept(this);
        }
    }

    @Override
    public void updateFrame(float deltaSeconds) {
        if (look != null) {
            look.frame(deltaSeconds);
        }
    }

    @Override
    public void onDisable() {
        if (look != null) {
            look.close();
            look = null;
        }
    }

    /** However it was put there, the arena lies along the level's axes: what is worked out in it knows of no turn. */
    private static void straighten(Entity host) {
        if (host.getYRot() != STRAIGHT) {
            host.setYRot(STRAIGHT);
            host.setYBodyRot(STRAIGHT);
            host.setYHeadRot(STRAIGHT);
        }
    }

    /** Client: the model's bone, null before it has been drawn. */
    @Nullable
    public ESObject bone(int index) {
        return bones == null ? null : bones[index];
    }

    /** Client: puts the model's bones where the giant is. */
    private void pose() {
        if (bones == null) {
            bones = new ESObject[boneCount()];
            for (int i = 0; i < bones.length; i++) {
                bones[i] = owner().findByName(model.rig().name(i));
                if (bones[i] == null) {
                    throw new IllegalStateException("the arena has no bone " + model.rig().name(i));
                }
            }
        }
        Frame frame = frame(clock());
        for (int i = 0; i < bones.length; i++) {
            int parent = model.rig().parent(i);
            ESTransform transform = bones[i].transform();
            if (parent < 0) {
                transform.localPosition(frame.at[i]);
                transform.localRotation(new Quaternionf(frame.turn[i]));
            } else {
                transform.localPosition(frame.toBone(parent, frame.at[i], new Vector3f()));
                transform.localRotation(new Quaternionf(frame.turn[parent]).conjugate().mul(frame.turn[i]));
            }
        }
    }
}
