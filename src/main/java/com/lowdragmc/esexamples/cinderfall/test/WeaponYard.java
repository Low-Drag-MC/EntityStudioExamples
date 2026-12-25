package com.lowdragmc.esexamples.cinderfall.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;

import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.effects.EffectContext;
import com.lowdragmc.entitystudio.core.effects.EffectSpec;
import com.lowdragmc.entitystudio.core.montage.MontageInstance;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAssets;
import com.lowdragmc.entitystudio.runtime.ability.StandardEffects;
import com.lowdragmc.entitystudio.runtime.ability.TargetDataHandle;
import com.lowdragmc.entitystudio.runtime.combat.BodyTags;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.script.MontagePlays;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.cinderfall.CinderfallTypes;
import com.lowdragmc.esexamples.cinderfall.Fighters;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.esexamples.test.ExampleTests;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import org.jetbrains.annotations.Nullable;

/**
 * The ground of one test of a weapon's moves, a body no player steers wearing the built-in player and the weapon, and
 * those it strikes. Its keys are pressed as the input tags their actions carry; it aims where its eyes look.
 */
class WeaponYard {
    /** Where the wielder stands in the test's area, facing south (+Z). */
    static final Vec3 STAND = new Vec3(2.5, 2, 1.5);

    static final float TICK = 0.05f;

    static float stamina(AbilitySystemComponent system) {
        return system.attributes().current(AttributeSets.STAMINA);
    }

    static float rounded(float damage) {
        return Math.round(damage * 100f) / 100f;
    }

    static int ticks(float seconds) {
        return (int) Math.ceil(seconds / TICK - 1e-3);
    }

    /** A player wearing the built-in player, with nothing in hand; to be ticked by the test, and left at its end. */
    static ServerPlayer barePlayer(GameTestHelper helper) {
        CinderfallTypes.register();
        ground(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        for (ServerPlayer each : helper.getLevel().getServer().getPlayerList().getPlayers()) {
            ChannelAttributes.getOrCreateCommonChannels(each.connection.getConnection(), ConnectionProtocol.PLAY)
                    .add(SyncAttachmentsPayload.TYPE.id());
        }
        Vec3 at = helper.absoluteVec(STAND);
        player.moveTo(at.x, at.y, at.z, 0f, 0f);
        IESEntity.of(player).addESMount(new ESMount(ESMount.BODY, PlayerPrefab.ID, ESMountFlags.SKIN));
        player.doTick();
        settle(player);
        return player;
    }

    private static final List<ChunkPos> KEPT = new ArrayList<>();

    /** How far behind the test's corner the floor goes: past where two dodges back end. */
    private static final int BEHIND = -20;

    /** A long floor ahead of the test's area with nothing over it, its chunks ticking what stands there. */
    static void ground(GameTestHelper helper) {
        for (int x = -10; x <= 12; x++) {
            for (int z = BEHIND; z <= 24; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                for (int y = 2; y <= 9; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        BlockPos a = helper.absolutePos(new BlockPos(-10, 0, BEHIND));
        BlockPos b = helper.absolutePos(new BlockPos(12, 0, 24));
        for (int cx = Math.min(a.getX(), b.getX()) >> 4; cx <= Math.max(a.getX(), b.getX()) >> 4; cx++) {
            for (int cz = Math.min(a.getZ(), b.getZ()) >> 4; cz <= Math.max(a.getZ(), b.getZ()) >> 4; cz++) {
                if (helper.getLevel().setChunkForced(cx, cz, true)) {
                    KEPT.add(new ChunkPos(cx, cz));
                }
            }
        }
        ExampleTests.loadAround(helper.getLevel(), KEPT);
    }

    static void settle(Entity body) {
        ESLevelRuntime.tick(body);
        ESLevelRuntime.tick(body);
    }

    static Pig steady(Pig pig) {
        pig.goalSelector.removeAllGoals(goal -> true);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        pig.setHealth(100);
        return pig;
    }

    /** A body no player steers with the built-in player and the weapon, facing south. */
    static Pig wear(GameTestHelper helper, Vec3 at, ResourceLocation weapon) {
        Pig body = EntityType.PIG.create(helper.getLevel());
        steady(body).moveTo(at.x, at.y, at.z, 0f, 0f);
        body.setYHeadRot(0f);
        body.yBodyRot = 0f;
        helper.getLevel().addFreshEntity(body);
        IESEntity es = IESEntity.of(body);
        es.addESMount(new ESMount(ESMount.BODY, PlayerPrefab.ID, ESMountFlags.SKIN));
        es.addESMount(new ESMount(Fighters.MOUNT, Fighters.FIGHTER, ESMountFlags.ADDITIVE));
        es.addESMount(new ESMount(HeldWeapons.MOUNT, weapon, ESMountFlags.ADDITIVE));
        settle(body);
        PrefabInstance held = ESEntityRuntime.instance(body, HeldWeapons.MOUNT);
        assertTrue(helper, "the weapon worn", held != null && weapon.equals(held.prefabRef()));
        return body;
    }

    /** What a blow that knocks down does besides its damage, put on {@code body} as an attack does it: right after. */
    static void knocksDown(LivingEntity body, LivingEntity striker) {
        AbilitySystemComponent system = AbilitySystems.of(body);
        for (String each : List.of(StandardEffects.KNOCKBACK, StandardEffects.KNOCKDOWN)) {
            puts(system, each, body, striker, spec -> {});
        }
    }

    /** {@code effect} on {@code body} as {@code striker}'s, by whichever of the two has an ability system. */
    static void puts(
            AbilitySystemComponent system,
            String effect,
            LivingEntity body,
            LivingEntity striker,
            Consumer<EffectSpec> with) {
        EffectSpec spec = system.makeOutgoingSpec(
                GameplayAssets.get(ESAssetKinds.EFFECT, system, effect), 1, EffectContext.from(striker, striker));
        with.accept(spec);
        system.applySpecToTargets(TargetDataHandle.fromActors(List.of(body), false), spec, null);
    }

    static boolean isDown(Entity body) {
        return BodyTags.has(body, EsGameplayTags.STATE_CC_KNOCKED_DOWN);
    }

    static void leave(GameTestHelper helper, Entity body) {
        IESEntity es = IESEntity.of(body);
        for (ESMount mount : List.copyOf(es.esMounts())) {
            es.removeESMount(mount.id());
        }
        if (body instanceof ServerPlayer player) {
            helper.getLevel().getServer().getPlayerList().remove(player);
        } else {
            body.discard();
        }
        KEPT.forEach(at -> helper.getLevel().setChunkForced(at.x, at.z, false));
        KEPT.clear();
    }

    /** Every blow that lands, whom on and how much of them it took: whole again after each. */
    static final class Ear implements Consumer<LivingDamageEvent.Post>, AutoCloseable {
        private record Blow(LivingEntity struck, float damage) {}

        private final List<Blow> blows = new ArrayList<>();

        Ear() {
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, this);
        }

        @Override
        public void accept(LivingDamageEvent.Post event) {
            blows.add(new Blow(event.getEntity(), rounded(event.getNewDamage())));
        }

        List<Float> blowsOn(LivingEntity body) {
            return blows.stream().filter(each -> each.struck() == body).map(Blow::damage).toList();
        }

        void forget() {
            blows.clear();
        }

        @Override
        public void close() {
            NeoForge.EVENT_BUS.unregister(this);
        }
    }

    final GameTestHelper helper;
    final Pig body;
    final AbilitySystemComponent system;
    final Ear ear = new Ear();
    final List<Entity> others = new ArrayList<>();

    @Nullable
    private PlayerTeam side;

    WeaponYard(GameTestHelper helper, ResourceLocation weapon) {
        this.helper = helper;
        CinderfallTypes.register();
        ground(helper);
        body = wear(helper, helper.absoluteVec(STAND), weapon);
        system = AbilitySystems.of(body);
    }

    /** A body so far ahead of the wielder, which does nothing. */
    Pig pig(double ahead) {
        Vec3 at = helper.absoluteVec(STAND.add(0, 0, ahead));
        Pig pig = EntityType.PIG.create(helper.getLevel());
        steady(pig).moveTo(at.x, at.y, at.z, 180f, 0f);
        helper.getLevel().addFreshEntity(pig);
        others.add(pig);
        return pig;
    }

    /** {@code friend} on the wielder's side. */
    void besideBody(Entity friend) {
        Scoreboard board = helper.getLevel().getScoreboard();
        side = board.addPlayerTeam("xingqi_" + body.getId());
        side.setAllowFriendlyFire(false);
        board.addPlayerToTeam(body.getScoreboardName(), side);
        board.addPlayerToTeam(friend.getScoreboardName(), side);
    }

    /** Across the way, so far ahead. */
    void wall(int ahead, Block of) {
        for (int x = -2; x <= 6; x++) {
            for (int y = 2; y <= 6; y++) {
                helper.setBlock(BlockPos.containing(STAND.x + x - 2, y, STAND.z + ahead), of);
            }
        }
    }

    /** Across the whole floor and up over it, so far ahead. */
    void across(int ahead, Block of) {
        for (int x = -10; x <= 12; x++) {
            for (int y = 2; y <= 9; y++) {
                helper.setBlock(BlockPos.containing(x, y, STAND.z + ahead), of);
            }
        }
    }

    void hold(GameplayTag input) {
        system.abilityInputTagPressed(input);
    }

    void letGo(GameplayTag input) {
        system.abilityInputTagReleased(input);
    }

    void tap(GameplayTag input) {
        hold(input);
        letGo(input);
    }

    /** A blow of ten from {@code striker}; how much of it the wielder lost. */
    float struckBy(LivingEntity striker) {
        body.setHealth(body.getMaxHealth());
        body.invulnerableTime = 0;
        body.hurt(body.damageSources().mobAttack(striker), 10f);
        float lost = body.getMaxHealth() - body.getHealth();
        body.setHealth(body.getMaxHealth());
        body.invulnerableTime = 0;
        return lost;
    }

    List<Float> blowsOn(LivingEntity struck) {
        return ear.blowsOn(struck);
    }

    List<MontageInstance> active() {
        AnimationBlueprintComponent animation = MontagePlays.blueprintOf(system.owner());
        return animation == null
                ? List.of()
                : animation.montages().instances().stream().filter(MontageInstance::isActive).toList();
    }

    @Nullable
    MontageInstance montage(String ref) {
        return active().stream().filter(each -> ref.equals(each.assetRef())).findFirst().orElse(null);
    }

    boolean plays(String ref) {
        return montage(ref) != null;
    }

    /** How many of a kind of thing the weapon sends out are still in the test's area. */
    int flying(Class<? extends ESComponent> kind) {
        return all(kind).size();
    }

    /** Where the only one of a kind is; null for none, or several. */
    @Nullable
    Vec3 where(Class<? extends ESComponent> kind) {
        List<Entity> found = all(kind);
        return found.size() == 1 ? found.getFirst().position() : null;
    }

    <T extends ESComponent> List<T> each(Class<T> kind) {
        return all(kind).stream()
                .map(each -> ESEntityRuntime.findCached(each, kind))
                .toList();
    }

    private List<Entity> all(Class<? extends ESComponent> kind) {
        AABB area = new AABB(body.position(), body.position()).inflate(40);
        return helper.getLevel()
                .getEntities((Entity) null, area, each -> ESEntityRuntime.findCached(each, kind) != null);
    }

    /** Runs {@code each} once a tick from when the level ticks what stands here, until it is done; then clears up. */
    void everyTick(IntPredicate each) {
        long[] first = {-1};
        int[] ticked = {0};
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0]) {
                return;
            }
            if (first[0] < 0) {
                // the taking in hand over, too
                if (!ExampleTests.ticking(helper.getLevel(), KEPT) || body.tickCount < 20) {
                    return;
                }
                first[0] = helper.getTick();
                ticked[0] = body.tickCount;
            }
            try {
                int t = (int) (helper.getTick() - first[0]);
                if (!body.isRemoved() && body.tickCount - ticked[0] < t - 2) {
                    helper.fail("the wielder is no longer ticked at " + helper.relativePos(body.blockPosition()));
                }
                if (each.test(t)) {
                    done[0] = true;
                    clear();
                    helper.succeed();
                }
            } catch (RuntimeException | AssertionError e) {
                done[0] = true;
                clear();
                throw e;
            }
        });
    }

    private void clear() {
        ear.close();
        for (Entity other : others) {
            if (other instanceof ServerPlayer player) {
                player.getServer().getPlayerList().remove(player);
            } else {
                other.discard();
            }
        }
        if (side != null) {
            helper.getLevel().getScoreboard().removePlayerTeam(side);
        }
        leave(helper, body);
    }
}
