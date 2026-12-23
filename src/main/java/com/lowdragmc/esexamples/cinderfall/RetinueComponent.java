package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.effects.EffectContext;
import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateIn;
import com.lowdragmc.entitystudio.core.state.ESStateOut;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.entitystudio.core.collision.CollisionChannels;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ai.perception.Teams;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.cue.GameplayCueParameters;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.EntityLifecycle;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.EndPlayReason;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

/**
 * Creatures its body calls up out of the ground round the middle of its {@link LairComponent lair}, and which are gone
 * again once it is dead or asleep ({@link DragonMoves#ASLEEP}): on its side, so that none of them is struck by the
 * others' blows, and after whom it fights. They are kept with it in the save: one that is not loaded as the others go
 * does so once it is. In a peaceful world nobody hostile comes.
 */
public class RetinueComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":retinue";

    /** Plays on the ground where one of them is about to come up, and where one of them goes. */
    public static final GameplayTag CUE = GameplayTag.of(EsGameplayTags.CUE.name() + ".dreadmaw.retinue");

    /** Seconds from the ground's opening to their standing there. */
    public static final float COMES_AFTER = 0.6f;
    /** Between one and the next. */
    private static final float ONE_BY_ONE = 0.15f;

    /** The floor is looked for so far over and under the middle of the ground, blocks. */
    private static final double FLOOR_WITHIN = 6;

    @Configurable(name = "es_examples_cinderfall.retinue.kind", tips = "es_examples_cinderfall.retinue.kind.tips")
    private EntityType<?> kind = EntityType.ZOMBIE;

    @Configurable(name = "es_examples_cinderfall.retinue.count", tips = "es_examples_cinderfall.retinue.count.tips")
    @ConfigNumber(range = {0, 32}, wheel = 1)
    private int count = 4;

    @Configurable(name = "es_examples_cinderfall.retinue.radius", tips = "es_examples_cinderfall.retinue.radius.tips")
    @ConfigNumber(range = {0, 64}, wheel = 0.5)
    private float radius = 11f;

    /** One of those it called: its id is all there is of it until it is loaded. */
    private static final class Called {
        final UUID id;

        @Nullable
        Entity body;
        /** Its fight is over: it goes as soon as it is there. */
        boolean goes;

        Called(UUID id, @Nullable Entity body, boolean goes) {
            this.id = id;
            this.body = body;
            this.goes = goes;
        }
    }

    private final transient List<Called> called = new ArrayList<>();

    /** One on its way up. */
    private static final class Coming {
        final Vec3 at;
        float opensIn;
        boolean open;

        Coming(Vec3 at, float opensIn) {
            this.at = at;
            this.opensIn = opensIn;
        }
    }

    private final transient List<Coming> coming = new ArrayList<>();

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected void defineState(ESStateSchema.Builder<ESComponent> builder) {
        super.defineState(builder);
        builder.as(RetinueComponent.class)
                .custom("called", ESStateField.SAVE, RetinueComponent::write, RetinueComponent::read);
    }

    private void write(ESStateOut out) {
        out.varInt(called.size());
        for (Called one : called) {
            out.utf(one.id.toString());
            out.bool(one.goes);
        }
    }

    private void read(ESStateIn in) {
        called.clear();
        for (int i = in.varInt(); i > 0; i--) {
            called.add(new Called(UUID.fromString(in.utf()), null, in.bool()));
        }
    }

    public void setKind(EntityType<?> kind) {
        this.kind = kind;
    }

    public void setCount(int count) {
        this.count = Math.max(0, count);
    }

    public void setRadius(float radius) {
        this.radius = Math.max(0f, radius);
    }

    /** As many as are not there already come up, one shortly after another, spread round its ground. On the server. */
    public void summon() {
        if (!(level() instanceof ServerLevel level)
                || level.getDifficulty() == Difficulty.PEACEFUL && !kind.getCategory().isFriendly()) {
            return;
        }
        LairComponent lair = ESEntityRuntime.find(hostEntity(), LairComponent.class);
        Vec3 middle = lair == null ? hostEntity().position() : lair.centre();
        float turned = level.getRandom().nextFloat() * Mth.TWO_PI;
        int missing = count - coming.size();
        for (Called one : called) {
            missing -= one.goes ? 0 : 1;
        }
        for (int i = 0; i < missing; i++) {
            float angle = turned + Mth.TWO_PI * i / missing;
            Vec3 floor = floorAt(middle.add(radius * Mth.cos(angle), 0, radius * Mth.sin(angle)));
            if (floor != null) {
                coming.add(new Coming(floor, i * ONE_BY_ONE));
            }
        }
    }

    /** The top of the floor there, the blocks' or a model's; null where there is none. */
    @Nullable
    private Vec3 floorAt(Vec3 at) {
        HitResult hit = Collision.trace(level(), at.add(0, FLOOR_WITHIN, 0), at.subtract(0, FLOOR_WITHIN, 0))
                .byObjectTypes(CollisionChannels.WORLD_ID)
                .ignore(hostEntity())
                .single();
        return hit == null ? null : hit.location();
    }

    @Override
    public void updateTick(float deltaSeconds) {
        if (coming.isEmpty() && called.isEmpty() || !(level() instanceof ServerLevel level)) {
            return;
        }
        // asked for all the while, not told once: a body rests in its first tick back, before its save has been read
        if (isOver()) {
            dismiss();
            return;
        }
        keepsTrack(level);
        for (Iterator<Coming> all = coming.iterator(); all.hasNext(); ) {
            Coming one = all.next();
            one.opensIn -= deltaSeconds;
            if (one.opensIn > 0f) {
                continue;
            }
            if (!one.open) {
                one.open = true;
                one.opensIn += COMES_AFTER;
                shows(one.at);
            } else {
                all.remove();
                stands(level, one.at);
            }
        }
    }

    private boolean isOver() {
        AbilitySystemComponent system = AbilitySystems.of(hostEntity());
        return hostEntity() instanceof LivingEntity body && body.isDeadOrDying()
                || system != null && system.hasTag(DragonMoves.ASLEEP);
    }

    private void shows(Vec3 at) {
        AbilitySystemComponent system = AbilitySystems.of(hostEntity());
        if (system != null) {
            system.executeGameplayCue(CUE, new GameplayCueParameters(1f, 0f, EffectContext.NONE,
                    new Vector3d(at.x, at.y, at.z), new Vector3d(0, 1, 0), 1, 1, null, null, null, null, null));
        }
    }

    private void stands(ServerLevel level, Vec3 at) {
        Entity one = kind.create(level);
        if (one == null) {
            return;
        }
        LairComponent lair = ESEntityRuntime.find(hostEntity(), LairComponent.class);
        LivingEntity prey = lair == null ? null : lair.target();
        Vec3 faces = (prey == null ? hostEntity() : prey).position().subtract(at);
        one.moveTo(at.x, at.y, at.z, (float) Math.toDegrees(Mth.atan2(-faces.x, faces.z)), 0f);
        if (one instanceof Mob mob) {
            prepare(level, mob);
            mob.setTarget(prey);
        }
        Teams.setTeam(one, Teams.teamOf(hostEntity()));
        if (level.tryAddFreshEntityWithPassengers(one)) {
            called.add(new Called(one.getUUID(), one, false));
            markStateDirty();
        }
    }

    private static void prepare(ServerLevel level, Mob mob) {
        // grown up, and on its own feet
        SpawnGroupData alone = mob instanceof Zombie ? new Zombie.ZombieGroupData(false, false) : null;
        EventHooks.finalizeMobSpawn(
                mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.MOB_SUMMONED, alone);
        // struck, it would call others up who are on nobody's side
        AttributeInstance calls = mob.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
        if (calls != null) {
            calls.removeModifiers();
            calls.setBaseValue(0);
        }
        if (mob.getType().is(EntityTypeTags.UNDEAD)) {
            // the sun is no way for them to go
            ItemStack helmet = new ItemStack(Items.IRON_HELMET);
            helmet.set(DataComponents.UNBREAKABLE, new Unbreakable(false));
            mob.setItemSlot(EquipmentSlot.HEAD, helmet);
            mob.setDropChance(EquipmentSlot.HEAD, 0f);
        }
    }

    /** Those it called for this fight that are there. On the server. */
    public List<Entity> present() {
        List<Entity> all = new ArrayList<>();
        if (level() instanceof ServerLevel level) {
            for (Called one : called) {
                Entity body = one.goes ? null : level.getEntity(one.id);
                if (body != null && body.isAlive()) {
                    all.add(body);
                }
            }
        }
        return all;
    }

    /** They go the way they came, and whoever is on the way up does not come. On the server. */
    public void dismiss() {
        coming.clear();
        for (Called one : called) {
            if (!one.goes) {
                one.goes = true;
                markStateDirty();
            }
        }
        if (level() instanceof ServerLevel level) {
            keepsTrack(level);
        }
    }

    /** Those who are to go do, of those who are loaded; the dead are forgotten. */
    private void keepsTrack(ServerLevel level) {
        for (Iterator<Called> all = called.iterator(); all.hasNext(); ) {
            Called one = all.next();
            Entity now = level.getEntity(one.id);
            if (now != null) {
                one.body = now;
                if (one.goes && now.isAlive()) {
                    shows(now.position());
                    now.discard();
                }
            }
            Entity.RemovalReason left = one.body == null ? null : one.body.getRemovalReason();
            if (left != null && left.shouldDestroy()) {
                all.remove();
                markStateDirty();
            }
        }
    }

    /** Taken away for good, as after its death, it leaves nobody behind. */
    @Override
    public void onDisable() {
        if (level() instanceof ServerLevel && hostEntity() != null
                && EntityLifecycle.reasonFor(hostEntity()) == EndPlayReason.DESTROYED) {
            dismiss();
        }
    }
}
