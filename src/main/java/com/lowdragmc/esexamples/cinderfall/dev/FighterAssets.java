package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.entitystudio.core.ability.AbilitySetDef;
import com.lowdragmc.entitystudio.core.attributes.AttributeDef;
import com.lowdragmc.entitystudio.core.attributes.AttributeSetDef;
import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.attributes.ModOp;
import com.lowdragmc.entitystudio.core.effects.EffectComponents;
import com.lowdragmc.entitystudio.core.effects.EffectDef;
import com.lowdragmc.entitystudio.core.effects.EffectEntry;
import com.lowdragmc.entitystudio.core.effects.EffectModifier;
import com.lowdragmc.entitystudio.core.effects.Stacking;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.core.tags.GameplayTagRequirements;
import com.lowdragmc.entitystudio.runtime.ability.AbilityGrantComponent;
import com.lowdragmc.entitystudio.runtime.ability.StandardEffects;
import com.lowdragmc.entitystudio.runtime.asset.AbilitySetCodec;
import com.lowdragmc.entitystudio.runtime.asset.AttributeSetCodec;
import com.lowdragmc.entitystudio.runtime.asset.EffectCodec;
import com.lowdragmc.entitystudio.runtime.combat.DamageNumbersComponent;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.HUDComponent;
import com.lowdragmc.entitystudio.runtime.prefab.HUDLayer;
import com.lowdragmc.entitystudio.runtime.prefab.PreMount;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.cinderfall.FighterComponent;
import com.lowdragmc.esexamples.cinderfall.Fighters;
import com.lowdragmc.esexamples.cinderfall.Stamina;
import com.lowdragmc.esexamples.cinderfall.StaminaComponent;
import java.util.List;

/**
 * Makes the fighter's files ({@link Fighters}): the stamina it gives, what running and being exhausted do to it, and the
 * prefab that carries them with the HUD.
 */
public final class FighterAssets {

    private FighterAssets() {}

    /** Builds every file. On the client thread. */
    public static void build() {
        expect(Stamina.SET, BladeAssets.write(
                "ability/stamina.es_attribute_set.nbt", AttributeSetCodec.TYPE, AttributeSetCodec.write(stamina())));
        expect(Stamina.RUN, effect("running", running()));
        expect(Stamina.REFILL, effect("boundless", boundless()));
        expect(Stamina.EXHAUSTION, effect("exhausted", exhausted()));
        String grants = BladeAssets.write(
                "ability/fighter.es_ability_set.nbt",
                AbilitySetCodec.TYPE,
                AbilitySetCodec.write(new AbilitySetDef(
                        "",
                        List.of(),
                        List.of(EffectEntry.of(StandardEffects.STAMINA_REGEN), EffectEntry.of(Stamina.RUN),
                                EffectEntry.of(Stamina.REFILL)),
                        List.of(Stamina.SET))));
        BladeAssets.writePrefab(Fighters.FIGHTER, prefab(grants));
    }

    private static AttributeSetDef stamina() {
        return AttributeSetDef.of(
                "",
                AttributeDef.of(AttributeSets.MAX_STAMINA, Stamina.MAX, 1f, Float.POSITIVE_INFINITY),
                AttributeDef.atLeast(AttributeSets.STAMINA, Stamina.MAX, 0f)
                        .withMaxAttribute(AttributeSets.MAX_STAMINA),
                AttributeDef.atLeast(AttributeSets.STAMINA_REGEN, Stamina.REGEN, 0f),
                AttributeDef.atLeast(AttributeSets.STAMINA_REGEN_DELAY, Stamina.REGEN_DELAY, 0f));
    }

    /**
     * On for as long as the fighter is, asleep but while the body runs; awake it holds the regeneration back too. Not in
     * the middle of a move, which carries the body whatever its feet were doing.
     */
    static EffectDef running() {
        return EffectDef.builder("")
                .infinite()
                .every(Stamina.RUN_PERIOD, false)
                .modifier(EffectModifier.of(
                        AttributeSets.STAMINA, ModOp.ADD_BASE, -Stamina.RUN_COST * Stamina.RUN_PERIOD))
                .component(awakeWhile(
                        Stamina.RUNNING, EsGameplayTags.STATE_ACTING, Stamina.BOUNDLESS, Stamina.EXHAUSTED))
                .component(new EffectComponents.GrantTagsToTarget(
                        GameplayTagContainer.of(EsGameplayTags.STATE_REGEN_PAUSED_STAMINA)))
                .stacking(Stacking.Type.AGGREGATE_BY_TARGET, 1)
                .build();
    }

    /** All of it back every quarter second, whatever was spent. */
    static EffectDef boundless() {
        return EffectDef.builder("")
                .infinite()
                .every(Stamina.RUN_PERIOD, true)
                .modifier(EffectModifier.of(AttributeSets.STAMINA, ModOp.ADD_BASE, Stamina.MAX))
                .component(awakeWhile(Stamina.BOUNDLESS))
                .stacking(Stacking.Type.AGGREGATE_BY_TARGET, 1)
                .build();
    }

    /** No dodge, and the regeneration paused again, for longer. Neither a buff nor a debuff: no cleanse lifts it. */
    static EffectDef exhausted() {
        return EffectDef.builder("")
                .infinite()
                .modifier(EffectModifier.of(
                        AttributeSets.STAMINA_REGEN_DELAY, ModOp.ADD_BASE, Stamina.EXHAUSTED_DELAY))
                .component(new EffectComponents.GrantTagsToTarget(GameplayTagContainer.of(Stamina.EXHAUSTED)))
                .component(new EffectComponents.BlockAbilityTags(GameplayTagContainer.of(EsGameplayTags.ABILITY_DODGE)))
                .component(new EffectComponents.AdditionalEffects(
                        List.of(StandardEffects.STAMINA_REGEN_PAUSE), List.of()))
                .component(new EffectComponents.AssetTags(
                        GameplayTagContainer.of(EsGameplayTags.EFFECT_REMOVE_ON_DEATH)))
                .stacking(Stacking.Type.AGGREGATE_BY_TARGET, 1)
                .build();
    }

    private static EffectComponents.TargetTagRequirements awakeWhile(GameplayTag held, GameplayTag... asleepWhile) {
        return new EffectComponents.TargetTagRequirements(
                null,
                new GameplayTagRequirements(
                        GameplayTagContainer.of(held), GameplayTagContainer.of(asleepWhile), null),
                null);
    }

    private static ESObject prefab(String grants) {
        ESObject root = new ESObject("fighter");
        AbilityGrantComponent grant = new AbilityGrantComponent();
        grant.setAbilitySetRefs(List.of(grants));
        root.addComponent(grant);
        root.addComponent(new StaminaComponent());
        root.addComponent(new FighterComponent());

        // under Minecraft's own, whose armour and air then stand over its rows
        HUDComponent hud = new HUDComponent();
        hud.setTemplate(AssetRef.of(Fighters.HUD));
        hud.setLayer(HUDLayer.BELOW_VANILLA);
        hud.setHiddenGuiLayers(List.of("minecraft:player_health", "minecraft:food_level"));
        root.addComponent(hud);

        DamageNumbersComponent numbers = new DamageNumbersComponent();
        numbers.setDecimals(0);
        root.addComponent(numbers);

        root.setPreMounts(List.of(new PreMount(ESMount.BODY, PlayerPrefab.ID_STRING, ESMountFlags.SKIN)));
        root.setPreMountedAs(Fighters.MOUNT);
        return root;
    }

    private static String effect(String name, EffectDef effect) {
        return BladeAssets.write("ability/" + name + ".es_effect.nbt", EffectCodec.TYPE, EffectCodec.write(effect));
    }

    private static void expect(String named, String written) {
        if (!named.equals(written)) {
            throw new IllegalStateException("written as " + written + ", named " + named);
        }
    }
}
