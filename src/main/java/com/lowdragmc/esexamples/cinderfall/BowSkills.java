package com.lowdragmc.esexamples.cinderfall;

import static com.lowdragmc.esexamples.cinderfall.BowMoves.after;

import com.lowdragmc.entitystudio.core.ability.AbilityNetSettings;
import com.lowdragmc.entitystudio.core.ability.AbilitySettings;
import com.lowdragmc.entitystudio.core.ability.AbilityTrigger;
import com.lowdragmc.entitystudio.core.ability.GameplayEventData;
import com.lowdragmc.entitystudio.core.ability.InstancingPolicy;
import com.lowdragmc.entitystudio.core.ability.NetExecutionPolicy;
import com.lowdragmc.entitystudio.core.ability.NetSecurityPolicy;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.runtime.ability.AbilityActivation;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAbilities;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAbility;
import com.lowdragmc.entitystudio.runtime.ability.StandardEffects;
import com.lowdragmc.entitystudio.runtime.ability.TargetDataHandle;
import com.lowdragmc.entitystudio.runtime.ability.TargetingLocation;
import com.lowdragmc.entitystudio.runtime.ability.VanillaDamageBridge;
import com.lowdragmc.entitystudio.runtime.ability.target.GameplayAbilityTargetActor;
import com.lowdragmc.entitystudio.runtime.ability.target.TargetActorClasses;
import com.lowdragmc.entitystudio.runtime.ability.tasks.PlayMontageAndWaitTask;
import com.lowdragmc.entitystudio.runtime.ability.tasks.WaitConfirmCancelTask;
import com.lowdragmc.entitystudio.runtime.ability.tasks.WaitTargetDataTask;
import com.lowdragmc.entitystudio.runtime.combat.EsDamageSource;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabClass;
import com.lowdragmc.entitystudio.runtime.preload.PreloadContext;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import java.util.List;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The bow's moves past shooting and dodging ({@link BowMoves}): what a perfect dodge does, the two skills, and what the
 * body shows as the bow comes to hand and as it is hurt.
 */
final class BowSkills {

    /** Seconds after a skill's arrow is let go before another may be nocked. */
    private static final float NEXT_ARROW = 0.25f;
    /** How long after the rain's arrow the wielder stays where they are. */
    private static final float ROOTED_ON = 0.15f;
    /** How much further than it reaches a client may say the rain falls, blocks: it has moved since. */
    private static final double REACH_SLACK = 3;

    private BowSkills() {}

    static void register() {
        GameplayAbilities.register(BowMoves.PHASE, reaction(BowMoves.PERFECT_DODGE), Phase::new);
        GameplayAbilities.register(BowMoves.HURT, reaction(BowMoves.HURT_TAKEN), Hurt::new);
        GameplayAbilities.register(
                BowMoves.EQUIP,
                reaction(BowMoves.HELD).withTriggers(List.of(AbilityTrigger.onTagAdded(BowMoves.HELD.name()))),
                Equip::new);
        GameplayAbilities.register(
                BowMoves.HUNT,
                BowMoves.settings(EsGameplayTags.ABILITY_SKILL, null, EsGameplayTags.ABILITY_ATTACK)
                        .withCost(Stamina.cost(BowMoves.HUNT_COST))
                        .withCooldown(cooldown("hunt"), BowMoves.HUNT_COOLDOWN),
                Hunt::new);
        GameplayAbilities.register(
                BowMoves.RAIN,
                BowMoves.settings(EsGameplayTags.ABILITY_SKILL_ULTIMATE, null, EsGameplayTags.ABILITY_ATTACK)
                        .withCooldown(cooldown("rain"), BowMoves.RAIN_COOLDOWN),
                Rain::new);
        // before a body that cannot be touched refuses the blow, at HIGH
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, BowSkills::dodged);
    }

    /** What a skill's cooldown is counted by. */
    static GameplayTagContainer cooldown(String skill) {
        return GameplayTagContainer.of(GameplayTag.of(EsGameplayTags.COOLDOWN.name() + ".xingqi." + skill));
    }

    /** Something the server decides, and it alone, answered on both sides: the player's client plays its own part of it. */
    private static AbilitySettings reaction(GameplayTag event) {
        return new AbilitySettings(
                GameplayTagContainer.of(EsGameplayTags.ABILITY_REACTION),
                null,
                null,
                null,
                null,
                "",
                "",
                null,
                List.of(AbilityTrigger.onEvent(event.name())),
                new AbilityNetSettings(
                        NetExecutionPolicy.SERVER_INITIATED,
                        NetSecurityPolicy.SERVER_ONLY,
                        true,
                        true,
                        false,
                        InstancingPolicy.INSTANCED_PER_ACTOR));
    }

    // ---- the perfect dodge

    /** A blow that comes just as its body dodges, on the server: somebody's, not what goes on hurting from before. */
    private static void dodged(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        AbilitySystemComponent system = AbilitySystems.of(event.getEntity());
        if (system == null
                || !system.isAuthority()
                || !system.hasTag(BowMoves.DODGING_JUST)
                || source.getEntity() == null
                || source.getEntity() == event.getEntity()
                || VanillaDamageBridge.pastTheBodysSay(source)
                || source instanceof EsDamageSource ours && ours.hit() == null && ours.attack() == null) {
            return;
        }
        StarBowComponent bow = StarBowComponent.of(event.getEntity());
        if (bow != null && !bow.mayCounter()) {
            system.handleGameplayEvent(
                    GameplayEventData.of(BowMoves.PERFECT_DODGE, source.getEntity(), event.getEntity(), 1f));
        }
    }

    /**
     * A blow dodged as it lands: the wielder is carried on past it, untouchable, and leaves an echo of itself where it
     * was. The bow is drawn in full at once and an arrow within {@link BowMoves#COUNTER_WINDOW} is a counter, the echo
     * shooting along ({@link StarEchoComponent}).
     */
    private static final class Phase implements GameplayAbility {

        /** Seconds the string is let down over. */
        private static final float LET_DOWN = 0.2f;

        /** The drawn bow's play; 0 for none. */
        private int drawn;

        @Override
        public void preload(PreloadContext context) {
            context.asset(ESAssetKinds.MONTAGE, BowMoves.PHASE_MONTAGE);
            context.asset(ESAssetKinds.MONTAGE, BowMoves.DRAW_MONTAGE);
            context.cue(BowMoves.PHASE_CUE);
        }

        @Override
        public void onActivate(AbilityActivation run) {
            Entity body = run.getAvatarActorFromActorInfo();
            StarBowComponent bow = BowMoves.bowOf(run);
            drawn = 0;
            if (body == null || bow == null || run.hasAuthority() && run.getTriggeringEventData() == null) {
                run.end(true);
                return;
            }
            bow.phases();
            if (run.hasAuthority()) {
                bow.leavesEcho(body.position());
                Vec3 facing = Vec3.directionFromRotation(0f, body.getYRot());
                run.system()
                        .executeGameplayCue(
                                BowMoves.PHASE_CUE,
                                Projectiles.cue(run, 1f, 0f, body.position(), facing, 1, run.makeEffectContext()));
            }
            run.beginTask(BowMoves.travelling(run, BowMoves.PHASE_MONTAGE, BowMoves.WAYS[bow.dodgeWay()]));
            if (!bow.isPulling()) {
                run.beginTask(
                        BowMoves.played(run, BowMoves.DRAW_MONTAGE, BowMoves.HOLD_SECTION, 0f));
                drawn = BowMoves.instanceOf(run);
            }
            after(run, BowMoves.COUNTER_WINDOW, () -> run.end(false));
        }

        /** The string is let down: the task only does that while no other montage of the body's was started since. */
        @Override
        public void onEnd(AbilityActivation run, boolean cancelled) {
            BowMoves.stop(run, drawn, LET_DOWN);
        }
    }

    // ---- the hunt

    /** One arrow, which bursts into thirteen that go round after whoever the crosshair is on or nearest to. */
    private static final class Hunt implements GameplayAbility {

        private boolean loosed;

        @Override
        public void preload(PreloadContext context) {
            context.asset(ESAssetKinds.MONTAGE, BowMoves.HUNT_MONTAGE);
            context.asset(ESAssetKinds.EFFECT, StandardEffects.STAMINA_COST);
            context.prefab(BowMoves.HUNTING);
            context.cue(BowMoves.HUNT_CUE);
            BowSkills.preload(context, BowMoves.Shot.STAR, BowMoves.Shot.CROWN);
        }

        @Override
        public boolean canActivateAbility(AbilityActivation source, GameplayTagContainer relevantTags) {
            return !busy(source);
        }

        @Override
        public void onActivate(AbilityActivation run) {
            if (!run.commitAbility()) {
                run.end(true);
                return;
            }
            occupy(run, BowMoves.HUNT_LOOSES + NEXT_ARROW);
            AimedOrderTask order = new AimedOrderTask(run, given -> loose(run, given));
            run.beginTask(order);
            PlayMontageAndWaitTask cast = BowMoves.upper(run, BowMoves.HUNT_MONTAGE, 0f);
            cast.onNotifyBegin.add(event -> {
                Entity body = run.getAvatarActorFromActorInfo();
                if (BowMoves.LOOSE_NOTIFY.equals(event.notifyName()) && body != null) {
                    WeaponAim aim = WeaponAim.near(body, BowMoves.HUNT_REACH, BowMoves.HUNT_CONE);
                    order.give(new AimedOrder(tip(run, body), aim.point(), 0f, 0, aim.target()));
                }
            });
            endsWith(run, cast);
        }

        private void loose(AbilityActivation run, AimedOrder given) {
            Entity body = run.getAvatarActorFromActorInfo();
            if (loosed || body == null) {
                return;
            }
            loosed = true;
            boolean told = run.isForRemoteClient();
            Entity target = !told
                            || WeaponAim.mayAim(
                                    body, given.target(), given.at(), BowMoves.HUNT_REACH, BowMoves.HUNT_CONE)
                    ? given.target()
                    : null;
            Vec3 from = told
                    ? Projectiles.believed(body, given.from())
                    : Projectiles.unblocked(body, given.from());
            Vec3 way = given.at().subtract(from);
            Vec3 at = way.length() > WeaponAim.RANGE ? from.add(way.normalize().scale(WeaponAim.RANGE)) : given.at();
            run.system()
                    .executeGameplayCue(
                            BowMoves.HUNT_CUE,
                            Projectiles.cue(run, 1f, 0f, from, at, 1, Projectiles.after(run, target)));
            if (run.hasAuthority()) {
                StarHuntComponent.hunt(body, from, at, target, Projectiles.ahead(body));
            }
        }
    }

    // ---- the rain

    /**
     * A circle on the ground under the crosshair until the button that shoots puts it down, or the one that focuses takes
     * it away, nothing spent. Put down, an arrow is sent straight up, and the sky comes down in the circle ({@link
     * StarRainComponent}). The wielder stands where they are while the arrow is drawn, and a dodge breaks it off, nothing
     * spent: it is paid for as the arrow goes.
     */
    private static final class Rain implements GameplayAbility {

        /** What has to fit where the circle is put, blocks: next to nothing, but over the void nothing does. */
        private static final float FOOTPRINT = 0.1f;

        /** Seconds the circle being aimed is still there once it was taken: the one it becomes is not seen at once. */
        private static final float CIRCLE_STAYS = 0.1f;

        private Vec3 middle = Vec3.ZERO;

        /** The buttons that answered a targeting before this one, to be given back; null while this one asks nothing. */
        @Nullable
        private GameplayTag formerConfirm;

        private GameplayTag formerCancel = GameplayTag.NONE;

        @Nullable
        private WaitConfirmCancelTask answer;

        private boolean chosen;
        private boolean loosed;
        private int rooted = -1;

        @Override
        public void preload(PreloadContext context) {
            context.asset(ESAssetKinds.MONTAGE, BowMoves.RAIN_MONTAGE);
            context.asset(ESAssetKinds.EFFECT, BowMoves.CASTING);
            context.prefab(TargetActorClasses.GROUND_TRACE);
            context.prefab(BowMoves.CIRCLE);
            context.prefab(BowMoves.RAINING);
            context.cue(BowMoves.CIRCLE_CUE);
            context.cue(BowMoves.RAIN_CUE);
            BowSkills.preload(context, BowMoves.Shot.RAIN, BowMoves.Shot.VERDICT);
        }

        @Override
        public boolean canActivateAbility(AbilityActivation source, GameplayTagContainer relevantTags) {
            return !busy(source);
        }

        @Override
        public void onActivate(AbilityActivation run) {
            StarBowComponent bow = BowMoves.bowOf(run);
            if (bow == null) {
                run.end(true);
                return;
            }
            answerTo(run.system());
            WaitTargetDataTask place = WaitTargetDataTask.waitTargetData(
                    run,
                    "",
                    WaitTargetDataTask.ConfirmationType.CUSTOM_MULTI,
                    PrefabClass.<GameplayAbilityTargetActor>of(TargetActorClasses.GROUND_TRACE)
                            .with("startLocation", TargetingLocation.of(bow.aimsFrom()))
                            .with("maxRange", BowMoves.RAIN_REACH)
                            .with("collisionRadius", FOOTPRINT)
                            .with("groundUnderBodies", true)
                            .with("reticleClass", AssetRef.of(BowMoves.CIRCLE.toString())));
            place.validData.add(target -> {
                after(run, CIRCLE_STAYS, () -> run.endTask(place));
                cast(run, target.data());
            });
            place.cancelled.add(target -> run.end(true));
            run.beginTask(place);
            ask(run, place);
        }

        /** Until an answer is one: to put it down where nothing can be is not. The server hears of one by the place. */
        private void ask(AbilityActivation run, WaitTargetDataTask place) {
            answer = WaitConfirmCancelTask.waitConfirmCancel(run);
            answer.onConfirm.add(nothing -> {
                GameplayAbilityTargetActor circle = place.targetActor();
                if (circle != null && !run.isForRemoteClient() && circle.mayConfirm()) {
                    place.externalConfirm();
                } else {
                    ask(run, place);
                }
            });
            answer.onCancel.add(nothing -> run.end(true));
            run.beginTask(answer);
        }

        /** The two buttons the bow is used with are what a targeting is answered by for as long as this one asks. */
        private void answerTo(AbilitySystemComponent system) {
            formerConfirm = system.genericConfirmInputTag();
            formerCancel = system.genericCancelInputTag();
            system.setGenericConfirmInputTag(BowMoves.SHOOT_INPUT);
            system.setGenericCancelInputTag(BowMoves.FOCUS_INPUT);
        }

        private void answered(AbilitySystemComponent system) {
            if (formerConfirm != null) {
                system.setGenericConfirmInputTag(formerConfirm);
                system.setGenericCancelInputTag(formerCancel);
                formerConfirm = null;
            }
        }

        private void cast(AbilityActivation run, TargetDataHandle target) {
            if (chosen) {
                return;
            }
            chosen = true;
            answered(run.system());
            if (answer != null) {
                run.endTask(answer);
            }
            Entity body = run.getAvatarActorFromActorInfo();
            Vec3 at = target.endPoint(0);
            if (body == null || !target.hasEndPoint(0) || !Double.isFinite(at.lengthSqr())) {
                run.end(true);
                return;
            }
            occupy(run, BowMoves.RAIN_LOOSES + NEXT_ARROW);
            middle = run.isForRemoteClient()
                    ? WeaponAim.settled(body, within(body.position(), at, BowMoves.RAIN_REACH + REACH_SLACK))
                    : at;
            run.system()
                    .executeGameplayCue(
                            BowMoves.CIRCLE_CUE,
                            Projectiles.cue(run, 1f, 0f, middle, Vec3.ZERO, 1, run.makeEffectContext()));
            if (run.hasAuthority()) {
                rooted = run.applyGameplayEffectToOwner(BowMoves.effect(run, BowMoves.CASTING), 1, 1);
            }
            PlayMontageAndWaitTask cast = BowMoves.played(run, BowMoves.RAIN_MONTAGE, "", 0f);
            cast.onNotifyBegin.add(event -> {
                if (BowMoves.LOOSE_NOTIFY.equals(event.notifyName())) {
                    loose(run);
                }
            });
            endsWith(run, cast);
        }

        /** {@code at}, no further from {@code middle} than {@code most} over the ground, nor up or down. */
        private static Vec3 within(Vec3 middle, Vec3 at, double most) {
            Vec3 off = at.subtract(middle);
            double flat = off.horizontalDistance();
            double share = flat > most ? most / flat : 1;
            return middle.add(off.x * share, Math.clamp(off.y, -most, most), off.z * share);
        }

        /** The server's to do: nothing of it is seen before the arrow is well up, and every client hears of it alike. */
        private void loose(AbilityActivation run) {
            Entity body = run.getAvatarActorFromActorInfo();
            if (loosed || body == null || !run.hasAuthority()) {
                return;
            }
            loosed = true;
            after(run, ROOTED_ON, () -> free(run));
            if (!run.commitAbility()) {
                return;
            }
            run.system()
                    .executeGameplayCue(
                            BowMoves.RAIN_CUE,
                            Projectiles.cue(run, 1f, 0f, middle, Vec3.ZERO, 1, run.makeEffectContext()));
            StarRainComponent.fall(body, middle);
        }

        private void free(AbilityActivation run) {
            if (rooted >= 0) {
                run.system().removeActiveGameplayEffect(rooted);
                rooted = -1;
            }
        }

        @Override
        public void onEnd(AbilityActivation run, boolean cancelled) {
            answered(run.system());
            free(run);
            StarBowComponent bow = BowMoves.bowOf(run);
            if (bow != null && cancelled && !loosed) {
                bow.occupied(0f);
            }
        }
    }

    // ---- taken in hand, and hurt

    /** The bow brought up as it is taken in hand. */
    private static final class Equip implements GameplayAbility {
        @Override
        public void preload(PreloadContext context) {
            context.asset(ESAssetKinds.MONTAGE, BowMoves.EQUIP_MONTAGE);
        }

        @Override
        public void onActivate(AbilityActivation run) {
            endsWith(run, BowMoves.upper(run, BowMoves.EQUIP_MONTAGE, 0f));
        }
    }

    /** A flinch away from where the blow came from, under whatever the arms are doing: it breaks nothing off. */
    private static final class Hurt implements GameplayAbility {
        @Override
        public void preload(PreloadContext context) {
            context.asset(ESAssetKinds.MONTAGE, BowMoves.HURT_MONTAGE);
        }

        @Override
        public boolean canActivateAbility(AbilityActivation source, GameplayTagContainer relevantTags) {
            return !busy(source) && !source.system().hasTag(BowMoves.DODGING);
        }

        @Override
        public void onActivate(AbilityActivation run) {
            GameplayEventData blow = run.getTriggeringEventData();
            int side = blow != null && blow.magnitude() > 0f ? 1 : 0;
            endsWith(run, BowMoves.played(run, BowMoves.HURT_MONTAGE, BowMoves.HURT_SIDES[side], 0f));
        }
    }

    // ---- what they share

    /** Begins {@code take}, and the run is over when it is. */
    private static void endsWith(AbilityActivation run, PlayMontageAndWaitTask take) {
        take.onCompleted.add(event -> run.end(false));
        take.onInterrupted.add(event -> run.end(true));
        take.onCancelled.add(event -> run.end(true));
        run.beginTask(take);
    }

    private static void preload(PreloadContext context, BowMoves.Shot... shots) {
        context.asset(ESAssetKinds.EFFECT, StandardEffects.STAGGER);
        context.asset(ESAssetKinds.EFFECT, StandardEffects.POISE_DAMAGE);
        for (BowMoves.Shot shot : shots) {
            context.asset(ESAssetKinds.EFFECT, shot.damage());
            context.cue(shot.hitCue());
        }
    }

    private static boolean busy(AbilityActivation source) {
        StarBowComponent bow = BowMoves.bowOf(source);
        return bow != null && bow.isOccupied();
    }

    private static void occupy(AbilityActivation run, float seconds) {
        StarBowComponent bow = BowMoves.bowOf(run);
        if (bow != null) {
            bow.occupied(seconds);
        }
    }

    private static Vec3 tip(AbilityActivation run, @Nullable Entity body) {
        StarBowComponent bow = BowMoves.bowOf(run);
        return bow != null ? bow.arrowTip() : body == null ? Vec3.ZERO : body.getEyePosition();
    }
}
