package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.runtime.prefab.ESComponentType;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponents;
import com.lowdragmc.lowdraglib2.syncdata.AccessorRegistries;
import com.lowdragmc.lowdraglib2.syncdata.accessor.direct.CustomDirectAccessor;
import java.util.Objects;

/**
 * What the example adds to EntityStudio's registries. Registered from common setup on both sides, after EntityStudio's
 * own; again by a test that needs them, which is harmless (a second registration of the same thing is a no-op).
 */
public final class CinderfallTypes {

    /** The Add Component library's group for the example's weapons. */
    public static final String WEAPON_CATEGORY = CinderfallExample.NS + ".category.weapon";

    /** And for what its beasts are made of. */
    public static final String BEAST_CATEGORY = CinderfallExample.NS + ".category.beast";

    public static ESComponentType wielderFacing;
    public static ESComponentType firstPersonHold;
    public static ESComponentType groundTrail;
    public static ESComponentType groundRift;
    public static ESComponentType lair;
    public static ESComponentType hurtPart;
    public static ESComponentType dreadmawNeck;
    public static ESComponentType retinue;
    public static ESComponentType ablaze;
    public static ESComponentType court;
    public static ESComponentType burnsAway;
    public static ESComponentType clearOfEyes;
    public static ESComponentType lava;
    public static ESComponentType fighter;
    public static ESComponentType stamina;
    public static ESComponentType starBow;
    public static ESComponentType starArrow;
    public static ESComponentType starEcho;
    public static ESComponentType starHunt;
    public static ESComponentType starRain;
    public static ESComponentType eclipse;
    public static ESComponentType battleMusic;

    private CinderfallTypes() {}

    public static void register() {
        wielderFacing = ESComponents.register(
                ESComponentType.of(WielderFacingComponent.TYPE, WielderFacingComponent::new).category(WEAPON_CATEGORY));
        // every frame, drawn or not: nothing of a body looked out of is drawn until this has shown its arms
        firstPersonHold = ESComponents.register(
                ESComponentType.of(FirstPersonHoldComponent.TYPE, FirstPersonHoldComponent::new)
                        .category(WEAPON_CATEGORY)
                        .frameVisibility(ESComponentType.FrameVisibility.ALWAYS));
        // every frame, drawn or not: a body no longer drawn has to stop laying its trail
        groundTrail = ESComponents.register(ESComponentType.of(GroundTrailComponent.TYPE, GroundTrailComponent::new)
                .category(WEAPON_CATEGORY)
                .frameVisibility(ESComponentType.FrameVisibility.ALWAYS));
        groundRift = ESComponents.register(
                ESComponentType.of(GroundRiftComponent.TYPE, GroundRiftComponent::new).category(WEAPON_CATEGORY));
        lair = ESComponents.register(ESComponentType.of(LairComponent.TYPE, LairComponent::new).category(BEAST_CATEGORY));
        hurtPart = ESComponents.register(
                ESComponentType.of(HurtPartComponent.TYPE, HurtPartComponent::new).category(BEAST_CATEGORY));
        // after the montages have posed it or not, before the colliders on it are put in their places
        dreadmawNeck = ESComponents.register(
                ESComponentType.of(DreadmawNeckComponent.TYPE, DreadmawNeckComponent::new)
                        .category(BEAST_CATEGORY)
                        .tickOrder((ESComponentType.TickOrder.ANIMATION + ESComponentType.TickOrder.COLLISION) / 2));
        retinue = ESComponents.register(
                ESComponentType.of(RetinueComponent.TYPE, RetinueComponent::new).category(BEAST_CATEGORY));
        ablaze = ESComponents.register(
                ESComponentType.of(AblazeComponent.TYPE, AblazeComponent::new).category(BEAST_CATEGORY));
        court = ESComponents.register(
                ESComponentType.of(CourtComponent.TYPE, CourtComponent::new).category(BEAST_CATEGORY));
        burnsAway = ESComponents.register(
                ESComponentType.of(BurnsAwayComponent.TYPE, BurnsAwayComponent::new).category(BEAST_CATEGORY));
        clearOfEyes = ESComponents.register(ESComponentType.of(ClearOfEyesComponent.TYPE, ClearOfEyesComponent::new)
                .category(BEAST_CATEGORY));
        lava = ESComponents.register(ESComponentType.of(LavaComponent.TYPE, LavaComponent::new).category(BEAST_CATEGORY));
        fighter = ESComponents.register(
                ESComponentType.of(FighterComponent.TYPE, FighterComponent::new).category(WEAPON_CATEGORY));
        stamina = ESComponents.register(
                ESComponentType.of(StaminaComponent.TYPE, StaminaComponent::new).category(WEAPON_CATEGORY));
        // all are seen by what they do elsewhere than where they are: the view, an arrow flown out of sight
        starBow = ESComponents.register(ESComponentType.of(StarBowComponent.TYPE, StarBowComponent::new)
                .category(WEAPON_CATEGORY)
                .frameVisibility(ESComponentType.FrameVisibility.ALWAYS));
        starArrow = ESComponents.register(ESComponentType.of(StarArrowComponent.TYPE, StarArrowComponent::new)
                .category(WEAPON_CATEGORY)
                .frameVisibility(ESComponentType.FrameVisibility.ALWAYS));
        starEcho = ESComponents.register(ESComponentType.of(StarEchoComponent.TYPE, StarEchoComponent::new)
                .category(WEAPON_CATEGORY)
                .frameVisibility(ESComponentType.FrameVisibility.ALWAYS));
        starHunt = ESComponents.register(ESComponentType.of(StarHuntComponent.TYPE, StarHuntComponent::new)
                .category(WEAPON_CATEGORY)
                .frameVisibility(ESComponentType.FrameVisibility.ALWAYS));
        starRain = ESComponents.register(ESComponentType.of(StarRainComponent.TYPE, StarRainComponent::new)
                .category(WEAPON_CATEGORY)
                .frameVisibility(ESComponentType.FrameVisibility.ALWAYS));
        eclipse = ESComponents.register(ESComponentType.of(EclipseComponent.TYPE, EclipseComponent::new)
                .category(WEAPON_CATEGORY)
                .frameVisibility(ESComponentType.FrameVisibility.ALWAYS));
        if (battleMusic == null) {
            // a row of its list: saved and copied as a whole; mutable, as the Inspector edits it in place
            AccessorRegistries.registerAccessor(
                    CustomDirectAccessor.builder(MusicStage.class)
                            .codec(MusicStage.CODEC)
                            .streamCodec(MusicStage.STREAM_CODEC)
                            .copyMark(stage -> stage == null ? null : stage.copy())
                            .build(),
                    100);
        }
        battleMusic = ESComponents.register(
                ESComponentType.of(BattleMusicComponent.TYPE, BattleMusicComponent::new).category(BEAST_CATEGORY));
        Objects.requireNonNull(OnTheWingNotify.TYPE);
        Objects.requireNonNull(ImpactNotify.TYPE);
        Objects.requireNonNull(JoltNotify.TYPE);
        Objects.requireNonNull(HeldSoundNotify.TYPE);
        DragonBrain.register();
        DreadmawAnimUpdate.register();
        FirstPersonUpdate.register();
        XingqiStanceUpdate.register();
        // abilities are looked up by id as they are granted and started: a second registration replaces the first
        BladeMoves.register();
        Stamina.register();
        BowMoves.register();
        DragonMoves.register();
    }
}
