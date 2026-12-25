package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.ability.AbilitySettings;
import com.lowdragmc.entitystudio.core.collision.CollisionChannels;
import com.lowdragmc.entitystudio.core.movement.layered.MoveMixMode;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.runtime.ability.AbilityActivation;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAbility;
import com.lowdragmc.entitystudio.runtime.ability.StandardEffects;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.preload.PreloadContext;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The blade's skill: two cuts across each other, a crescent flying off each. The first goes to who is looked at, or as
 * far as it reaches, and cuts into them there until the second comes; where the two meet the light goes out, and all who
 * are near are struck ({@link EclipseComponent}).
 *
 * <p>Which way either flies only the player's client can say, so each is an order from there ({@link AimedOrder}), as an
 * arrow of the bow's is. The second goes where the first did, wherever the view is by then.
 */
public final class BladeEclipse implements GameplayAbility {

    public static final String ID = BladeMoves.NS + ":zuijin_eclipse";
    public static final GameplayTag INPUT = GameplayTag.of("input.zuijin.eclipse");
    /** The key, as the screen names it. */
    public static final String KEY = "key.keyboard.r";

    public static final GameplayTag COOLDOWN_TAG = GameplayTag.of(EsGameplayTags.COOLDOWN.name() + ".zuijin.eclipse");
    public static final String MONTAGE = BladeMoves.montage("eclipse");
    /** One crescent. */
    public static final ResourceLocation CRESCENT =
            ResourceLocation.fromNamespaceAndPath(BladeMoves.NS, "zuijin_crescent");
    /** A crescent let go: where from, where to and after whom, and which of the two. */
    public static final GameplayTag CUE = GameplayTag.of(EsGameplayTags.CUE.name() + ".zuijin.eclipse");
    /** The montage's mark where a cut lets its crescent go. */
    public static final String CAST_NOTIFY = "cast";

    public static final int CRESCENTS = 2;

    // ---- the numbers

    public static final float COST = 25f;
    public static final float COOLDOWN = 12f;
    /** How far the crescents fly, blocks, and how far off the middle of the view somebody may be for them to go to. */
    public static final double REACH = 18;

    public static final double CONE = 20;

    /** Of everybody a crescent goes through. */
    public static final float PASS_DAMAGE = 4f;

    public static final float PASS_POISE = 5f;
    /** Of whoever the first is in, each {@link EclipseComponent#BITES_APART} seconds until the second comes. */
    public static final float BITE_DAMAGE = 1f;

    public static final float BITE_POISE = 1f;
    /** Of everybody near where they meet. */
    public static final float BURST_DAMAGE = 14f;

    public static final float BURST_POISE = 30f;
    public static final float BURST_RADIUS = 3.2f;

    /** They leave from the middle of the body, blocks under its eyes. */
    private static final double UNDER_THE_EYES = 0.35;
    /** What meets this far this side of a wall is not in it, blocks. */
    private static final double SHORT_OF_A_WALL = 0.3;

    /** Where the first went, which the second does as well: a place, or one on {@link #target} as that stands. */
    private Vec3 at = Vec3.ZERO;

    @Nullable
    private Entity target;

    /** Where in the level that was. */
    private Vec3 sent = Vec3.ZERO;

    private int cast;

    static AbilitySettings settings() {
        return BladeMoves.settings(
                        EsGameplayTags.ABILITY_SKILL,
                        EsGameplayTags.ABILITY_ATTACK,
                        EsGameplayTags.ABILITY_BLOCK,
                        EsGameplayTags.ABILITY_DODGE)
                .withCost(Stamina.cost(COST))
                .withCooldown(GameplayTagContainer.of(COOLDOWN_TAG), COOLDOWN)
                .withBufferSeconds(BladeMoves.BUFFER_SECONDS);
    }

    @Override
    public void preload(PreloadContext context) {
        context.asset(ESAssetKinds.MONTAGE, MONTAGE);
        context.asset(ESAssetKinds.EFFECT, StandardEffects.STAMINA_COST);
        context.asset(ESAssetKinds.EFFECT, BladeMoves.DAMAGE);
        context.asset(ESAssetKinds.EFFECT, BladeMoves.HEAVY_DAMAGE);
        context.prefab(CRESCENT);
        context.cue(CUE);
    }

    /** Feet on the ground: its take is stepped, and falling through it would be. */
    @Override
    public boolean canActivateAbility(AbilityActivation source, GameplayTagContainer relevantTags) {
        Entity body = source.system().hostEntity();
        return body != null && !BladeMoves.isAirborne(body);
    }

    @Override
    public void onActivate(AbilityActivation run) {
        if (!run.commitAbility()) {
            run.end(true);
            return;
        }
        if (run.isForRemoteClient()) {
            awaitOrder(run);
        }
        BladeMoves.play(run, MONTAGE, MoveMixMode.OVERRIDE_EXCEPT_VERTICAL_VELOCITY).onNotifyBegin.add(event -> {
            Entity body = run.getAvatarActorFromActorInfo();
            if (BladeMoves.GUARD_NOTIFY.equals(event.notifyName())) {
                BladeMoves.guardAgain(run);
            } else if (CAST_NOTIFY.equals(event.notifyName()) && body != null && run.isLocallyControlled()) {
                AimedOrderTask order = new AimedOrderTask(run, given -> letGo(run, given));
                run.beginTask(order);
                order.give(aimed(body));
            }
        });
    }

    /** The server, of a player: a crescent's order after the other. */
    private void awaitOrder(AbilityActivation run) {
        run.beginTask(new AimedOrderTask(run, given -> {
            letGo(run, given);
            if (cast < CRESCENTS) {
                awaitOrder(run);
            }
        }));
    }

    private AimedOrder aimed(Entity body) {
        Vec3 from = body.getEyePosition().subtract(0, UNDER_THE_EYES, 0);
        if (cast > 0) {
            return new AimedOrder(from, sent, 0f, cast, target);
        }
        WeaponAim aim = WeaponAim.nearSideOf(body, from, REACH, CONE);
        return new AimedOrder(from, aim.point(), 0f, 0, aim.target());
    }

    private void letGo(AbilityActivation run, AimedOrder given) {
        Entity body = run.getAvatarActorFromActorInfo();
        if (body == null || cast >= CRESCENTS) {
            return;
        }
        Vec3 from = Projectiles.believed(body, given.from());
        if (cast == 0) {
            target = WeaponAim.mayAim(body, given.target(), given.at(), REACH, CONE) ? given.target() : null;
            at = target == null ? open(body, from, given.at()) : EclipseComponent.on(target, given.at());
        } else if (target != null && !Projectiles.isIn(body.level(), target)) {
            target = null;
            at = sent;
        }
        sent = EclipseComponent.place(target, at);
        run.system()
                .executeGameplayCue(
                        CUE, Projectiles.cue(run, 1f, 0f, from, sent, cast, Projectiles.after(run, target)));
        if (run.hasAuthority()) {
            EclipseComponent.cut(body, cast, from, at, target, Projectiles.ahead(body));
        }
        cast++;
    }

    /** {@code to}, or as far that way as it flies, or this side of a wall before it. */
    private static Vec3 open(Entity body, Vec3 from, Vec3 to) {
        Vec3 way = to.subtract(from);
        way = way.lengthSqr() < 0.25 ? body.getLookAngle() : way;
        Vec3 ahead = way.normalize();
        double far = Math.min(REACH, way.length());
        // past the place: aimed at a wall, that is on it
        HitResult wall = Collision.trace(body.level(), from, from.add(ahead.scale(far + SHORT_OF_A_WALL)))
                .byObjectTypes(CollisionChannels.WORLD_ID)
                .ignore(body)
                .single();
        if (wall != null) {
            far = Math.min(far, Math.max(0, wall.impactPoint().distanceTo(from) - SHORT_OF_A_WALL));
        }
        return from.add(ahead.scale(far));
    }
}
