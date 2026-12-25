package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.collision.CollisionChannels;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.core.script.ScriptCallable;
import com.lowdragmc.entitystudio.core.script.ScriptClass;
import com.lowdragmc.entitystudio.runtime.audio.AudioComponent;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.fx.FxHandle;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayer;
import com.lowdragmc.entitystudio.runtime.physics.RigidBodyComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESObjectRef;
import com.lowdragmc.esexamples.vehicle.client.RideView;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Sparks and noise where a car's body meets what stands in its way: for as long as it grinds along something, and once
 * where it runs into it, the more the harder. Only what is as hard as stone or metal throws sparks; anything else
 * throws bits of itself.
 *
 * <p>Looked for on each client, from how the car moves there and what stands against the outside of its rigid body, so
 * nothing is sent for it. The effects are on objects of their own, which this moves to where the two touch: they go up
 * their object's Y.
 */
@ScriptClass(category = "es_examples_vehicle.vehicle")
public class BodySparksComponent extends ESComponent {

    public static final String TYPE = "es_examples_vehicle:body_sparks";

    private static final int TICKS = 20;
    /** m/s: slower along it than this the body does not grind, and faster than this it has been put elsewhere. */
    private static final double GRINDS = 3.5;

    private static final double PUT_ELSEWHERE = 120;
    /** m/s along it at which it throws as many sparks and makes as much noise as it can. */
    private static final double GRINDS_IN_FULL = 28;
    /** m/s lost into it within a tick from which it is a crash, more than any brake; and in full. */
    private static final double CRASHES = 2.5;

    private static final double CRASHES_IN_FULL = 20;

    private static final int TICKS_BETWEEN_CRASHES = 6;
    /** Ticks it may not touch before the grinding is over: a wall is not quite flat. */
    private static final int GRACE = 2;
    /** Blocks from the camera beyond which nothing is looked for. */
    private static final double SEEN_FROM = 72;
    /** Blocks beyond the body's outside that still touch it, at its sides and at its ends. */
    private static final float SKIN = 0.22f;

    private static final float END_SKIN = 0.45f;
    /** Blocks inside it a look starts from. */
    private static final float WITHIN = 0.4f;

    /** The scrape effect's emitter that throws the sparks. */
    private static final String SPARKS = "sparks";

    @Configurable(name = "es_examples_vehicle.body_sparks.scrape", tips = "es_examples_vehicle.body_sparks.scrape.tips")
    private ESObjectRef scrape = new ESObjectRef();

    @Configurable(name = "es_examples_vehicle.body_sparks.crash", tips = "es_examples_vehicle.body_sparks.crash.tips")
    private ESObjectRef crash = new ESObjectRef();

    @Configurable(name = "es_examples_vehicle.body_sparks.most", tips = "es_examples_vehicle.body_sparks.most.tips")
    @ConfigNumber(range = {0f, 60f})
    public float mostSparks = 24f;

    /** What the body touches: where, which way out of it, and what it is. */
    private record Contact(Vec3 at, Vec3 out, @Nullable BlockState block) {

        /** A collider that is no block is part of a built scene: stone, for all one can tell. */
        boolean isHard() {
            return block == null || block.is(BlockTags.MINEABLE_WITH_PICKAXE);
        }
    }

    @Nullable
    private transient Vec3 last;

    private transient Vec3 velocity = Vec3.ZERO;
    private transient int sinceCrash = TICKS_BETWEEN_CRASHES;
    private transient int sinceTouch;
    private transient boolean grinding;
    /** Half its width, how far it goes to the front and to the back, and how high its middle is; the model's frame. */
    @Nullable
    private transient float[] outside;

    private final transient List<Contact> contacts = new ArrayList<>();
    private final transient Matrix4f toLevel = new Matrix4f();
    private final transient Matrix4f toCar = new Matrix4f();

    @Override
    public String type() {
        return TYPE;
    }

    /** Whether the body grinds along something now, as this client sees it. */
    @ScriptCallable(pure = true, keywords = {"scrape", "wall", "sparks"})
    public boolean isGrinding() {
        return grinding;
    }

    @Override
    public void updateTick(float deltaSeconds) {
        ESObject self = owner();
        Entity host = hostEntity();
        if (self == null || host == null || !host.level().isClientSide) {
            return;
        }
        Vec3 before = velocity;
        Vec3 now = host.position();
        velocity = last == null ? Vec3.ZERO : now.subtract(last).scale(TICKS);
        last = now;
        sinceCrash++;
        double fastest = Math.max(before.length(), velocity.length());
        if (fastest > PUT_ELSEWHERE) {
            velocity = Vec3.ZERO;
            fastest = 0;
        }
        contacts.clear();
        if (fastest > Math.min(GRINDS, CRASHES) && RideView.isNear(host, SEEN_FROM)) {
            touch(self.root(), host, before);
        }
        crash(self, host, before);
        grind(self, host);
    }

    // ---- what it touches

    /** Looks out of the body's sides, and of the end it goes towards. */
    private void touch(ESObject root, Entity host, Vec3 before) {
        if (outside == null && (outside = outside(host)) == null) {
            return;
        }
        root.levelMatrix(toLevel, 1f, host.getX(), host.getY(), host.getZ());
        toLevel.invert(toCar);
        float side = outside[0];
        float front = outside[1];
        float back = outside[2];
        float up = outside[3];
        for (int i = 0; i < 4; i++) {
            float along = Mth.lerp(i / 3f, front + 0.3f, back - 0.3f);
            look(host, -side, up, along, -1, 0);
            look(host, side, up, along, 1, 0);
        }
        Vector3f way = toCar.transformDirection(before.toVector3f());
        int end = way.z < 0 ? -1 : 1;
        for (int i = -1; i <= 1; i++) {
            look(host, i * (side - 0.15f), up, end < 0 ? front : back, 0, end);
        }
    }

    private void look(Entity host, float x, float y, float z, int aside, int along) {
        float skin = along == 0 ? SKIN : END_SKIN;
        Vec3 from = inLevel(host, x - aside * WITHIN, y, z - along * WITHIN);
        Vec3 to = inLevel(host, x + aside * skin, y, z + along * skin);
        HitResult hit = Collision.trace(host.level(), from, to)
                .byChannel(CollisionChannels.BODY_ID)
                .onlyObjectTypes(CollisionChannels.WORLD_ID)
                .bodies(false)
                .physicsBodies(false)
                .ignoreTouches()
                .ignore(host)
                .single();
        // the ground it drives up is not something it runs into
        if (hit == null || hit.startPenetrating() || Math.abs(hit.impactNormal().y) > 0.6f) {
            return;
        }
        contacts.add(new Contact(
                hit.impactPoint(),
                new Vec3(hit.impactNormal()),
                hit.blockPos() == null ? null : host.level().getBlockState(hit.blockPos())));
    }

    private Vec3 inLevel(Entity host, float x, float y, float z) {
        Vector3f at = toLevel.transformPosition(new Vector3f(x, y, z));
        return new Vec3(host.getX() + at.x, host.getY() + at.y, host.getZ() + at.z);
    }

    /** The outside of the car's rigid body; null while it has none. */
    @Nullable
    private static float[] outside(Entity host) {
        if (!(ESEntityRuntime.mover(host) instanceof VehicleMovementComponent car)) {
            return null;
        }
        RigidBodyComponent body = RigidBodyComponent.rootOf(car);
        List<RigidBodyComponent.PlacedShape> shapes = body == null ? List.of() : body.shapes();
        if (shapes.isEmpty()) {
            return null;
        }
        float[] out = new float[4];
        float largest = 0;
        for (RigidBodyComponent.PlacedShape placed : shapes) {
            Vector3f half = halfExtents(placed.shape());
            Vector3f at = placed.centre();
            out[0] = Math.max(out[0], Math.abs(at.x) + half.x);
            out[1] = Math.min(out[1], at.z - half.z);
            out[2] = Math.max(out[2], at.z + half.z);
            float volume = half.x * half.y * half.z;
            if (volume > largest) {
                largest = volume;
                out[3] = at.y;
            }
        }
        return out;
    }

    private static Vector3f halfExtents(EsShape shape) {
        return switch (shape.kind) {
            case BOX -> new Vector3f(shape.halfExtents);
            case CAPSULE -> new Vector3f(shape.radius, shape.radius + shape.halfHeight, shape.radius);
            default -> new Vector3f(shape.boundingRadius());
        };
    }

    // ---- running into it

    private void crash(ESObject self, Entity host, Vec3 before) {
        if (sinceCrash < TICKS_BETWEEN_CRASHES) {
            return;
        }
        Contact hardest = null;
        double blow = CRASHES;
        Vec3 lost = before.subtract(velocity);
        for (Contact contact : contacts) {
            double into = -lost.dot(contact.out);
            if (into > blow && before.dot(contact.out) < 0) {
                blow = into;
                hardest = contact;
            }
        }
        if (hardest == null) {
            return;
        }
        sinceCrash = 0;
        float force = (float) Mth.clamp((blow - CRASHES) / (CRASHES_IN_FULL - CRASHES), 0, 1);
        // a whole end of it against a wall: from the middle of all that struck, and as wide
        Vec3 middle = Vec3.ZERO;
        int struck = 0;
        for (Contact contact : contacts) {
            if (contact.out.dot(hardest.out) > 0.9) {
                middle = middle.add(contact.at);
                struck++;
                bits(host, contact, 4 + Math.round(12 * force), 1f + 4f * force);
            }
        }
        middle = middle.scale(1.0 / struck);
        ESObject at = crash.resolve(self.root());
        if (at != null) {
            // up the wall rather than back through the car, and on the way the car was going along it
            Vec3 bounced = before.subtract(hardest.out.scale(2 * before.dot(hardest.out))).normalize();
            put(at, host, middle.add(hardest.out.scale(0.4)), hardest.out,
                    hardest.out.scale(0.15).add(bounced.scale(0.25)).add(0, 0.8, 0));
            float size = (0.6f + 0.6f * force) * (struck > 1 ? 1f : 0.6f);
            at.transform().localScale(size, size, size);
            if (hardest.isHard()) {
                play(at.getComponent(FxPlayer.class));
            }
            AudioComponent sound = at.getComponent(AudioComponent.class);
            if (sound != null) {
                sound.volume = Mth.lerp(force, 0.45f, 1.5f);
                sound.pitch = Mth.lerp(force, 1.15f, 0.9f) + 0.1f * host.getRandom().nextFloat();
                sound.play();
            }
        }
        RideViewComponent view = ESEntityRuntime.find(host, RideViewComponent.class);
        if (view != null) {
            view.crash(0.25f + 0.75f * force);
        }
    }

    // ---- grinding along it

    private void grind(ESObject self, Entity host) {
        Contact touched = null;
        double fast = GRINDS;
        // of what it touches, any: a whole flank against a wall throws sparks all along it
        int skipped = contacts.isEmpty() ? 0 : host.getRandom().nextInt(contacts.size());
        for (int i = 0; i < contacts.size(); i++) {
            Contact contact = contacts.get((i + skipped) % contacts.size());
            double along = along(contact).length();
            if (along > fast) {
                touched = contact;
                fast = along;
                break;
            }
        }
        sinceTouch = touched == null ? sinceTouch + 1 : 0;
        ESObject at = scrape.resolve(self.root());
        if (touched != null && !touched.isHard()) {
            bits(host, touched, 2, 1.5f);
            touched = null;
            sinceTouch = GRACE + 1;
        }
        if (at == null || (touched == null && !grinding)) {
            return;
        }
        FxPlayer effect = at.getComponent(FxPlayer.class);
        AudioComponent sound = at.getComponent(AudioComponent.class);
        if (touched == null) {
            if (sinceTouch > GRACE) {
                stopGrinding(effect, sound);
            }
            return;
        }
        // thrown back along the wall and off it a little
        Vec3 back = along(touched).normalize().scale(-1);
        put(at, host, touched.at.add(touched.out.scale(0.05)), touched.out,
                back.add(touched.out.scale(0.38)).add(0, 0.12, 0));
        float share = (float) Mth.clamp((fast - GRINDS) / (GRINDS_IN_FULL - GRINDS), 0, 1);
        if (sound != null) {
            sound.volume = Mth.lerp(share, 0.35f, 1f);
            sound.pitch = Mth.lerp(share, 0.8f, 1.15f);
        }
        if (!grinding) {
            grinding = true;
            play(effect);
            if (sound != null) {
                sound.fadeIn(0.06f, 1f);
            }
        }
        FxHandle handle = effect == null ? null : effect.instance();
        if (handle != null) {
            handle.drive(SPARKS, "config.emission.emissionRate", new float[] {mostSparks * (0.25f + 0.75f * share)}, 1);
        }
    }

    private Vec3 along(Contact contact) {
        return velocity.subtract(contact.out.scale(velocity.dot(contact.out)));
    }

    private void stopGrinding(@Nullable FxPlayer effect, @Nullable AudioComponent sound) {
        grinding = false;
        if (effect != null) {
            effect.stop(false);
        }
        if (sound != null) {
            sound.fadeOut(0.12f, 0f);
        }
    }

    // ---- where they touch

    /**
     * Puts {@code object} at {@code place}, its Y {@code up} and its Z as near as that lets it to {@code out}, off the
     * wall: under the car, so it goes along with it.
     */
    private void put(ESObject object, Entity host, Vec3 place, Vec3 out, Vec3 up) {
        Vec3 at = place.subtract(host.position());
        object.transform().localPosition(toCar.transformPosition(at.toVector3f()));
        Vector3f y = toCar.transformDirection(up.toVector3f()).normalize();
        Vector3f x = y.cross(toCar.transformDirection(out.toVector3f()), new Vector3f()).normalize();
        Matrix3f turn = new Matrix3f(x, y, x.cross(y, new Vector3f()));
        object.transform().localRotation(turn.getNormalizedRotation(new Quaternionf()));
    }

    /** Bits of the block it touches. */
    private static void bits(Entity host, Contact contact, int count, float speed) {
        if (contact.block == null || contact.block.isAir()) {
            return;
        }
        Level level = host.level();
        RandomSource random = host.getRandom();
        for (int i = 0; i < count; i++) {
            level.addParticle(
                    new BlockParticleOption(ParticleTypes.BLOCK, contact.block),
                    contact.at.x + contact.out.x * 0.1 + (random.nextFloat() - 0.5) * 0.5,
                    contact.at.y + (random.nextFloat() - 0.5) * 0.8,
                    contact.at.z + contact.out.z * 0.1 + (random.nextFloat() - 0.5) * 0.5,
                    contact.out.x * speed * random.nextFloat(),
                    speed * 0.5 * random.nextFloat(),
                    contact.out.z * speed * random.nextFloat());
        }
    }

    private static void play(@Nullable FxPlayer player) {
        if (player != null) {
            player.play();
        }
    }

    @Override
    public void onDisable() {
        ESObject self = owner();
        ESObject at = grinding && self != null ? scrape.resolve(self.root()) : null;
        if (at != null) {
            stopGrinding(at.getComponent(FxPlayer.class), at.getComponent(AudioComponent.class));
        }
        grinding = false;
        last = null;
        velocity = Vec3.ZERO;
        outside = null;
        sinceCrash = TICKS_BETWEEN_CRASHES;
    }

    public void setScrape(ESObject object) {
        scrape = new ESObjectRef(object);
    }

    public void setCrash(ESObject object) {
        crash = new ESObjectRef(object);
    }
}
