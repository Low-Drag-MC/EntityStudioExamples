package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.collision.CollisionChannels;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.runtime.ability.StandardEffects;
import com.lowdragmc.entitystudio.runtime.audio.AudioComponent;
import com.lowdragmc.entitystudio.runtime.collision.Body;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.combat.AttackActions;
import com.lowdragmc.entitystudio.runtime.combat.AttackRules;
import com.lowdragmc.entitystudio.runtime.combat.AttackWindow;
import com.lowdragmc.entitystudio.runtime.combat.Attacks;
import com.lowdragmc.entitystudio.runtime.combat.Hit;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayer;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabClass;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * An arrow of the bow in flight, straight from where the string let it go. There are two of each: the server's, which
 * nobody is told of and which hurts what it meets, a step a tick; and one on every client that sees the shot, drawn from
 * the frame the string is let go in (the shot's cue says where from, which way and how fast) and moved every frame. Both
 * look for what they meet along the same line, so the one drawn ends where the one that hurts does, without the server
 * having to say so. A client's shows a wall struck; a body struck is shown by the hurt it takes, which only the server
 * knows of: one that dodged it, or caught it on a shield, is not.
 *
 * <p>Its prefab carries the arrow itself on the object {@value #FLYING}, which is what moves, with an FX Player for each
 * kind of shot under it ({@link BowMoves.Shot#trailObject}) and what it sounds like going by.
 */
public class StarArrowComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":star_arrow";

    /** The object that flies; the root stays where the arrow left from. */
    public static final String FLYING = "flying";

    /** The arrow's model under it, gone as it lands. */
    public static final String MODEL = "model";

    /** The light behind it, a tube one block long and one thick, which is stretched. */
    public static final String STREAK = "streak";

    /** As long as the light gets, blocks, and as thick, of a quick arrow and of a heavy one. */
    private static final float QUICK_STREAK = 11f;

    private static final float HEAVY_STREAK = 22f;
    private static final float QUICK_THICK = 0.05f;
    private static final float HEAVY_THICK = 0.1f;

    /** How thick it is to what it meets, blocks: thinner than it is drawn, so it does not catch on a corner. */
    private static final float RADIUS = 0.12f;
    /** An arrow's tip is no further from its shooter than this, blocks. */
    private static final double MOST_DRAWN_BACK = 1.6;
    /** Seconds the trail is left to fade behind an arrow that has landed. */
    private static final float FADES = 1.2f;
    /** And its sound. */
    private static final float FADES_FROM_HEARING = 0.08f;

    private static final float TICK = 0.05f;

    /**
     * What an arrow does to whoever it meets.
     *
     * @param stagger seconds
     * @param poise   how much of theirs it wears
     */
    public record Blow(float damage, float stagger, float poise) {}

    @Nullable
    private transient Entity shooter;

    private transient Vec3 from = Vec3.ZERO;
    private transient Vec3 way = new Vec3(0, 0, 1);
    private transient float speed;
    private transient BowMoves.Shot shot = BowMoves.Shot.QUICK_1;

    @Nullable
    private transient Blow blow;

    /** Seconds before it leaves. */
    private transient float waits;

    private transient double flown;
    /** How far behind where it left from its shooter is: whoever stands between is struck first. */
    private transient double drawnBack;

    private transient boolean launched;
    private transient boolean landed;
    private transient float sinceLanded;

    @Override
    public String type() {
        return TYPE;
    }

    /** The turn that puts an arrow's +Z along {@code way}, its +Y as near up as that lets it. */
    public static Quaternionf along(Vec3 way) {
        double flat = Math.sqrt(way.x * way.x + way.z * way.z);
        return new Quaternionf()
                .rotationYXZ((float) Math.atan2(way.x, way.z), (float) -Math.atan2(way.y, flat), 0f);
    }

    /**
     * The arrow that hurts, on the server.
     *
     * @param ahead seconds it has already flown: the shot was let go on its player's screen so long before the server
     *              heard of it; below 0 it leaves only so much later
     */
    public static void shoot(
            Entity shooter, Vec3 from, Vec3 way, float speed, BowMoves.Shot shot, Blow blow, float ahead) {
        ESObject root = send(shooter, BowMoves.ARROW, from, along(way));
        StarArrowComponent arrow = root == null ? null : root.getComponent(StarArrowComponent.class);
        if (arrow != null) {
            arrow.launch(shooter, from, way, speed, shot, blow);
            arrow.waits = Math.max(0f, -ahead);
            arrow.fly(ahead);
        }
    }

    /**
     * One of the things the bow sends out, on the server, which no player is told of. It is no body to anything: a
     * prefab's answers what an attack looks for even with no size of its own, and an arrow would strike itself.
     */
    @Nullable
    static ESObject send(Entity shooter, ResourceLocation prefab, Vec3 from, Quaternionf turn) {
        ESObject root = ESObject.spawnPrefab(shooter.level(), PrefabClass.of(prefab), from, turn, true, shooter);
        Entity body = root == null ? null : root.hostEntity();
        if (body != null) {
            Body.of(body).setCollisionEnabled(false);
        }
        return root;
    }

    /** The arrow that is seen, on a client. */
    public static void show(Entity shooter, Vec3 from, Vec3 way, float speed, BowMoves.Shot shot) {
        LocalPrefabs.spawn(shooter.level(), BowMoves.ARROW, from, along(way), tree -> {
            StarArrowComponent arrow = tree.root().getComponent(StarArrowComponent.class);
            if (arrow != null) {
                arrow.launch(shooter, from, way, speed, shot, null);
                arrow.waits = shot.delay();
            }
        });
    }

    private void launch(
            Entity shooter, Vec3 from, Vec3 way, float speed, BowMoves.Shot shot, @Nullable Blow blow) {
        this.shooter = shooter;
        this.from = from;
        this.way = way.normalize();
        this.speed = speed;
        this.shot = shot;
        this.blow = blow;
        flown = 0;
        Vec3 eyes = shot == BowMoves.Shot.ECHO ? StarEchoComponent.shouldersOf(shooter) : shooter.getEyePosition();
        drawnBack = Mth.clamp(from.subtract(eyes).dot(this.way), 0, MOST_DRAWN_BACK);
        launched = true;
        landed = false;
        sinceLanded = 0f;
    }

    @Override
    public void onBeginPlay() {
        Level level = level();
        if (level != null && level.isClientSide()) {
            seen(waits <= 0f);
        }
    }

    /** Whether it is there to be seen, its trail starting where it is. */
    private void seen(boolean there) {
        ESObject model = child(MODEL);
        if (model != null) {
            model.setVisible(there);
        }
        FxPlayer trail = trail();
        if (trail != null && there) {
            BowFx.start(trail);
        }
        AudioComponent rush = rush();
        if (rush != null && there) {
            rush.play();
        }
    }

    @Override
    public void updateTick(float deltaSeconds) {
        Level level = level();
        if (level != null && !level.isClientSide()) {
            fly(waited(TICK));
        }
    }

    /** What is left of {@code seconds} once it has waited long enough to leave. */
    private float waited(float seconds) {
        float left = Math.max(0f, seconds - waits);
        waits = Math.max(0f, waits - seconds);
        return left;
    }

    @Override
    public void updateFrame(float deltaSeconds) {
        Level level = level();
        if (level == null || !level.isClientSide() || !launched) {
            return;
        }
        if (landed) {
            sinceLanded += deltaSeconds;
            stretch();
            if (sinceLanded > FADES) {
                leave();
            }
            return;
        }
        if (waits > 0f) {
            deltaSeconds = waited(deltaSeconds);
            if (waits > 0f) {
                return;
            }
            seen(true);
        }
        fly(deltaSeconds);
        ESObject flying = child(FLYING);
        if (flying != null) {
            flying.transform().setLocalPosition(new Vector3f(0f, 0f, (float) flown), true);
        }
        stretch();
    }

    /** The light behind it, from where it is back to where its tail has come: which goes on once the arrow has landed. */
    private void stretch() {
        ESObject streak = child(STREAK);
        if (streak == null) {
            return;
        }
        float longest = shot.isHeavy() ? HEAVY_STREAK : QUICK_STREAK;
        float thick = shot.isHeavy() ? HEAVY_THICK : QUICK_THICK;
        double tail = Math.max(0, flown + speed * sinceLanded - longest);
        float length = (float) (flown - tail);
        streak.setVisible(length > 0.05f);
        if (length > 0.05f) {
            streak.transform().localScale(thick, thick, length);
        }
    }

    /** {@code seconds} further, or as far as what is in the way. */
    private void fly(float seconds) {
        if (!launched || landed || seconds <= 0f) {
            return;
        }
        double step = Math.min(speed * seconds, BowAim.RANGE - flown);
        Vec3 start = from.add(way.scale(flown));
        Vec3 end = start.add(way.scale(step));
        Level level = level();
        if (level == null || !isIn(level, shooter)) {
            land();
            return;
        }
        if (drawnBack > 0) {
            Hit before = strike(shooter, start.subtract(way.scale(drawnBack)), start, blow == null ? null : actions(shot, blow));
            drawnBack = 0;
            if (before != null) {
                land();
                return;
            }
        }
        HitResult wall = Collision.trace(level, start, end)
                .byObjectTypes(CollisionChannels.WORLD_ID)
                .ignore(shooter)
                .single();
        Vec3 until = wall == null ? end : wall.impactPoint();
        Hit struck = strike(shooter, start, until, blow == null ? null : actions(shot, blow));
        if (struck != null) {
            flown += struck.point().subtract(start).dot(way);
            land();
        } else if (wall != null) {
            flown += until.subtract(start).length();
            if (level.isClientSide()) {
                splash(wall);
            }
            land();
        } else {
            flown += step;
            if (flown >= BowAim.RANGE) {
                land();
            }
        }
    }

    /** Whether {@code body} is still there: a player who has gone to another dimension is the same one, elsewhere. */
    static boolean isIn(Level level, @Nullable Entity body) {
        return body != null && !body.isRemoved() && body.level() == level;
    }

    /** The first body an arrow's head meets between the two, and has {@code actions} done to it, if any; null for none. */
    @Nullable
    static Hit strike(Entity shooter, Vec3 start, Vec3 end, @Nullable AttackActions actions) {
        if (start.distanceToSqr(end) < 1e-8) {
            return null;
        }
        List<Hit> hits = Attacks.by(shooter)
                .named("xingqi")
                .source(new Point(start))
                .rules(new AttackRules().maxHits(1).lineOfSight(false))
                .actions(actions == null ? new AttackActions() : actions)
                .authority(actions != null)
                .sweep(start, end);
        return hits.isEmpty() ? null : hits.getFirst();
    }

    /** What a shot's arrow does: its damage, whose look is the shot's, and what it takes of a body's stance. */
    static AttackActions actions(BowMoves.Shot shot, Blow blow) {
        AttackActions actions = new AttackActions()
                .effect(shot.damage())
                .setByCaller(EsGameplayTags.DATA_DAMAGE, blow.damage());
        if (blow.stagger() > 0f) {
            actions.effect(StandardEffects.STAGGER).setByCaller(EsGameplayTags.DATA_DURATION, blow.stagger());
        }
        if (blow.poise() > 0f) {
            actions.effect(StandardEffects.POISE_DAMAGE)
                    .setByCaller(EsGameplayTags.DATA_POISE_DAMAGE, blow.poise());
        }
        return actions;
    }

    /** Against a wall: the shot's impact, a little out of the surface, its front the way the arrow came. */
    private void splash(HitResult wall) {
        BowFx.play(owner(), shot.impact(), wall.impactPoint().subtract(way.scale(0.05)), way);
        BowFx.sound(level(), wall.impactPoint(), BowSounds.HIT_STONE);
    }

    private void land() {
        landed = true;
        Level level = level();
        if (level == null || !level.isClientSide()) {
            leave();
            return;
        }
        FxPlayer trail = trail();
        if (trail != null) {
            trail.stop(false);
        }
        AudioComponent rush = rush();
        if (rush != null) {
            rush.fadeOut(FADES_FROM_HEARING, 0f);
        }
        ESObject model = child(MODEL);
        if (model != null) {
            model.setVisible(false);
        }
    }

    private void leave() {
        launched = false;
        ESObject self = owner();
        if (self != null) {
            self.destroyPrefab();
        }
    }

    @Nullable
    private ESObject child(String name) {
        ESObject self = owner();
        return self == null ? null : self.findByName(name);
    }

    @Nullable
    private FxPlayer trail() {
        ESObject trail = child(shot.trailObject());
        return trail == null ? null : trail.getComponent(FxPlayer.class);
    }

    /** The sound of it going by, heard from it. */
    @Nullable
    private AudioComponent rush() {
        ESObject flying = child(FLYING);
        return flying == null ? null : flying.getComponent(AudioComponent.class);
    }

    /** The arrow's head as an attack swings it: a small ball where the arrow is. */
    private record Point(Vec3 at) implements AttackWindow.Source {
        @Override
        public boolean sample(AttackWindow.Sample dest) {
            dest.x = at.x;
            dest.y = at.y;
            dest.z = at.z;
            dest.rotation.identity();
            dest.shape.kind = EsShape.Kind.SPHERE;
            dest.shape.radius = RADIUS;
            return true;
        }

        @Override
        @Nullable
        public ColliderComponent collider() {
            return null;
        }

        @Override
        public String bone() {
            return "";
        }
    }
}
