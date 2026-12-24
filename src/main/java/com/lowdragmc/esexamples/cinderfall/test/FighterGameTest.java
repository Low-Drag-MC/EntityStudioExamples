package com.lowdragmc.esexamples.cinderfall.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;

import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.effects.GameplayEffects;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ability.StandardEffects;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.cinderfall.BladeMoves;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import com.lowdragmc.esexamples.cinderfall.CinderfallTypes;
import com.lowdragmc.esexamples.cinderfall.FighterComponent;
import com.lowdragmc.esexamples.cinderfall.Fighters;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.esexamples.cinderfall.Stamina;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;
import net.neoforged.neoforge.network.registration.ChannelAttributes;

/**
 * What carrying one of the example's weapons gives ({@link Fighters}): put on and taken off with what is carried, the
 * stamina running and dodging spend, and what a body does with none left. The body is ticked by the test, tick by tick.
 *
 * <p>Not covered: the client's half — the sprint refused as it is asked for, the HUD, the sounds
 * ({@code es_examples_cinderfall_fighter}).
 */
@GameTestHolder(ESExamples.MOD_ID)
public final class FighterGameTest {

    private static final int BLADE_SLOT = 3;
    private static final int BACKPACK_SLOT = 20;

    private FighterGameTest() {}

    /**
     * Worn from the first weapon drawn, until none has been on the player for a while: put aside, in the backpack or
     * held by the mouse it stays, and gone for a moment it stays too. Not on another body.
     */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void wornWhileAWeaponIsCarried(GameTestHelper helper) {
        with(helper, player -> {
            Inventory inventory = player.getInventory();
            tick(player, 1);
            assertTrue(helper, "nothing carried, nothing worn", !worn(player));

            inventory.setItem(BLADE_SLOT, blade());
            tick(player, 1);
            assertTrue(helper, "in the hotbar, never drawn: not worn", !worn(player));
            inventory.selected = BLADE_SLOT;
            tick(player, 2);
            assertTrue(helper, "⭐ drawn: worn", worn(player));
            assertEq(helper, "⭐ stamina with it, full", Stamina.MAX, stamina(player), 1e-4);

            int past = FighterComponent.LINGER_TICKS + 20;
            inventory.selected = 0;
            tick(player, past);
            assertTrue(helper, "the blade itself put away", IESEntity.of(player).esMount(HeldWeapons.MOUNT) == null);
            assertTrue(helper, "⭐ in the hotbar: worn still", worn(player));
            inventory.setItem(BLADE_SLOT, ItemStack.EMPTY);
            inventory.setItem(BACKPACK_SLOT, blade());
            tick(player, past);
            assertTrue(helper, "⭐ in the backpack: worn still", worn(player));
            inventory.setItem(BACKPACK_SLOT, ItemStack.EMPTY);
            player.containerMenu.setCarried(blade());
            tick(player, past);
            assertTrue(helper, "⭐ held by the mouse: worn still", worn(player));

            player.containerMenu.setCarried(ItemStack.EMPTY);
            tick(player, FighterComponent.LINGER_TICKS - 20);
            assertTrue(helper, "⭐ gone, for less than it lingers: worn still", worn(player));
            tick(player, 40);
            assertTrue(helper, "⭐ gone for longer: taken off", !worn(player));
            assertTrue(helper, "⭐ the stamina with it", !system(player).attributes().has(AttributeSets.STAMINA));

            player.setItemInHand(InteractionHand.MAIN_HAND, blade());
            tick(player, 1);
            assertTrue(helper, "worn again", worn(player));
            IESEntity.of(player).removeESMount(ESMount.BODY);
            tick(player, 1);
            assertTrue(helper, "⭐ the built-in player taken off: not worn", !worn(player));
            IESEntity.of(player).addESMount(new ESMount(ESMount.BODY, PlayerPrefab.ID, ESMountFlags.SKIN));
            tick(player, 1);
            assertTrue(helper, "⭐ and put on again: worn", worn(player));
        });
    }

    /** Stamina spent with the blade in the hand is still spent with it put aside, or thrown and picked up again. */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void staminaKeepsWhileTheHandChanges(GameTestHelper helper) {
        with(helper, player -> {
            player.getInventory().setItem(BLADE_SLOT, blade());
            player.getInventory().selected = BLADE_SLOT;
            tick(player, 3);
            assertTrue(helper, "the blade in the hand", IESEntity.of(player).esMount(HeldWeapons.MOUNT) != null);
            system(player).attributes().setBase(AttributeSets.STAMINA, 40f);
            player.getInventory().selected = 0;
            tick(player, 1);
            assertTrue(helper, "the blade put aside", IESEntity.of(player).esMount(HeldWeapons.MOUNT) == null);
            player.getInventory().selected = BLADE_SLOT;
            tick(player, 1);
            assertTrue(helper, "⭐ the stamina as it was, back by a few ticks of rest: " + stamina(player),
                    stamina(player) >= 40f && stamina(player) < 40f + Stamina.REGEN * 0.25f + 0.1f);

            player.getInventory().setItem(BLADE_SLOT, ItemStack.EMPTY);
            system(player).attributes().setBase(AttributeSets.STAMINA, 0f);
            tick(player, 45);
            player.getInventory().setItem(BLADE_SLOT, blade());
            tick(player, 1);
            assertTrue(helper, "⭐ thrown and picked up, not full: " + stamina(player),
                    stamina(player) < 0.6f * Stamina.MAX);
        });
    }

    /** Running costs, at its rate; standing it comes back; carried by something, or in the middle of a move, it is free. */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void runningSpendsStamina(GameTestHelper helper) {
        with(helper, player -> {
            fighter(player);
            player.setSprinting(true);
            tick(player, 41);
            float spent = Stamina.MAX - stamina(player);
            assertTrue(helper, "⭐ two seconds of running cost " + spent + ", twice " + Stamina.RUN_COST,
                    Math.abs(spent - 2f * Stamina.RUN_COST) <= Stamina.RUN_COST * Stamina.RUN_PERIOD + 0.01f);
            system(player).attributes().setBase(AttributeSets.STAMINA, 30f);
            player.setSprinting(false);
            tick(player, 1);
            float before = stamina(player);
            tick(player, (int) (Stamina.REGEN_DELAY * 20f) - 2);
            assertEq(helper, "⭐ standing, nothing back at first, as after a dodge", before, stamina(player), 1e-3);
            tick(player, 24);
            float back = stamina(player) - before;
            assertTrue(helper, "⭐ then " + back + " back in about a second, at " + Stamina.REGEN,
                    back > 0.7f * Stamina.REGEN && back < 1.3f * Stamina.REGEN);

            tick(player, 60);
            assertEq(helper, "full again", Stamina.MAX, stamina(player), 1e-3);
            Pig mount = helper.spawn(EntityType.PIG, 2, 2, 2);
            player.startRiding(mount, true);
            player.setSprinting(true);
            tick(player, 20);
            assertEq(helper, "⭐ riding costs nothing", Stamina.MAX, stamina(player), 1e-3);
            player.stopRiding();
            mount.discard();

            system(player).addLooseTag(EsGameplayTags.STATE_ACTING);
            player.setSprinting(true);
            tick(player, 20);
            assertEq(helper, "⭐ nor does a move", Stamina.MAX, stamina(player), 1e-3);
        });
    }

    /**
     * Run out: exhausted at once and no longer running, no dodge, nothing back for longer than usual; itself again with
     * enough of it back.
     */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void runOutTheBodyIsExhaustedUntilEnoughIsBack(GameTestHelper helper) {
        with(helper, player -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, blade());
            tick(player, 3);
            AbilitySystemComponent system = system(player);
            int dodge = system.abilityNamed(BladeMoves.DODGE).handle();
            assertTrue(helper, "a dodge may be started", system.whyNotActivate(dodge) == null);
            system.attributes().setBase(AttributeSets.STAMINA, Stamina.RUN_COST * Stamina.RUN_PERIOD);
            player.setSprinting(true);
            int ran = 0;
            while (!system.hasTag(Stamina.EXHAUSTED) && ran++ < 12) {
                tick(player, 1);
            }
            assertTrue(helper, "⭐ exhausted", system.hasTag(Stamina.EXHAUSTED));
            assertEq(helper, "with nothing left", 0f, stamina(player), 1e-4);
            assertTrue(helper, "⭐ and running no more", !player.isSprinting());
            player.setSprinting(true);
            tick(player, 1);
            assertTrue(helper, "⭐ nor again", !player.isSprinting());

            int waited = 1;
            while (stamina(player) == 0f && waited < 60) {
                tick(player, 1);
                waited++;
            }
            float seconds = waited / 20f;
            float delay = Stamina.REGEN_DELAY + Stamina.EXHAUSTED_DELAY;
            assertTrue(helper, "⭐ nothing back for " + seconds + " s, " + delay + " and up to a quarter more",
                    seconds >= delay - 0.051f && seconds <= delay + 0.351f);
            float had0 = stamina(player);
            system.attributes().setBase(AttributeSets.STAMINA, Stamina.RECOVERED - 0.5f);
            assertTrue(helper, "⭐ no dodge though it could be paid for", system.whyNotActivate(dodge) != null);
            system.attributes().setBase(AttributeSets.STAMINA, had0);
            while (system.hasTag(Stamina.EXHAUSTED) && waited++ < 120) {
                float had = stamina(player);
                assertTrue(helper, "⭐ still exhausted with " + had, had < Stamina.RECOVERED + 7.01f);
                assertTrue(helper, "⭐ no dodge", system.whyNotActivate(dodge) != null);
                tick(player, 1);
            }
            assertTrue(helper, "⭐ itself again with " + stamina(player), stamina(player) >= Stamina.RECOVERED
                    && stamina(player) < 2f * Stamina.RECOVERED && !system.hasTag(Stamina.EXHAUSTED));
            assertTrue(helper, "⭐ a dodge may be started again", system.whyNotActivate(dodge) == null);
            assertEq(helper, "the wait as it was", Stamina.REGEN_DELAY,
                    system.attributes().current(AttributeSets.STAMINA_REGEN_DELAY), 1e-4);
        });
    }

    /** Exhausted, a body does not run; what else Minecraft calls a sprint is left to it, riding for one. */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void exhaustedOnlyRunningIsBarred(GameTestHelper helper) {
        with(helper, player -> {
            fighter(player);
            spendAll(player);
            Pig mount = helper.spawn(EntityType.PIG, 2, 2, 2);
            player.startRiding(mount, true);
            tick(player, 1);
            player.setSprinting(true);
            tick(player, 2);
            assertTrue(helper, "exhausted", system(player).hasTag(Stamina.EXHAUSTED));
            assertTrue(helper, "⭐ carried by something: left as it is", player.isSprinting());
            player.stopRiding();
            tick(player, 1);
            assertTrue(helper, "⭐ on its feet: stopped", !player.isSprinting());
            mount.discard();
        });
    }

    /** The fighter taken off an exhausted body, the exhaustion goes with it. */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void exhaustionGoesWithTheFighter(GameTestHelper helper) {
        with(helper, player -> {
            fighter(player);
            AbilitySystemComponent system = system(player);
            spendAll(player);
            tick(player, 1);
            assertTrue(helper, "exhausted", system.hasTag(Stamina.EXHAUSTED));
            IESEntity.of(player).removeESMount(Fighters.MOUNT);
            tick(player, 2);
            assertTrue(helper, "taken off", !worn(player));
            assertTrue(helper, "⭐ no longer exhausted", !system.hasTag(Stamina.EXHAUSTED));
            assertTrue(helper, "⭐ nothing of it left on the body",
                    system.effectNamed(Stamina.RUN) == null && system.effectNamed(StandardEffects.STAMINA_REGEN) == null);
        });
    }

    /** In creative nothing costs anything: running is free, and what a move spends is back at once. */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void inCreativeNothingCosts(GameTestHelper helper) {
        with(helper, player -> {
            fighter(player);
            player.setGameMode(GameType.CREATIVE);
            tick(player, 1);
            player.setSprinting(true);
            tick(player, 20);
            assertEq(helper, "⭐ running is free", Stamina.MAX, stamina(player), 1e-3);
            system(player).attributes().setBase(AttributeSets.STAMINA, 10f);
            tick(player, 6);
            assertEq(helper, "⭐ what was spent is back", Stamina.MAX, stamina(player), 1e-3);
            player.setGameMode(GameType.SURVIVAL);
            tick(player, 21);
            assertTrue(helper, "⭐ in survival it costs again", stamina(player) < Stamina.MAX - 0.5f * Stamina.RUN_COST);
        });
    }

    // ---- the fixtures

    private static ItemStack blade() {
        return new ItemStack(CinderfallItems.ZUIJIN.get());
    }

    /** The fighter worn, the blade drawn once and put aside in the hotbar. */
    private static void fighter(ServerPlayer player) {
        player.getInventory().setItem(BLADE_SLOT, blade());
        player.getInventory().selected = BLADE_SLOT;
        tick(player, 2);
        player.getInventory().selected = 0;
        tick(player, 2);
    }

    /** All of it gone, held back as by a cost: none comes back before the body has been looked at. */
    private static void spendAll(ServerPlayer player) {
        system(player).applyEffectToSelf(GameplayEffects.def(StandardEffects.STAMINA_REGEN_PAUSE));
        system(player).attributes().setBase(AttributeSets.STAMINA, 0f);
    }

    /** As the level would: the player, its inventory looked at, then the trees it wears. */
    private static void tick(ServerPlayer player, int times) {
        for (int i = 0; i < times; i++) {
            player.tick();
            player.doTick();
            ESLevelRuntime.tick(player);
        }
    }

    private static boolean worn(ServerPlayer player) {
        ESMount fighter = IESEntity.of(player).esMount(Fighters.MOUNT);
        return fighter != null && fighter.prefab().equals(Fighters.FIGHTER);
    }

    private static AbilitySystemComponent system(ServerPlayer player) {
        return AbilitySystems.of(player);
    }

    private static float stamina(ServerPlayer player) {
        return system(player).attributes().current(AttributeSets.STAMINA);
    }

    private static void with(GameTestHelper helper, Consumer<ServerPlayer> test) {
        CinderfallTypes.register();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            // a mount is sent to every player tracking it, mock players included, whose connections take no attachments
            // until told they do
            for (ServerPlayer each : helper.getLevel().getServer().getPlayerList().getPlayers()) {
                ChannelAttributes.getOrCreateCommonChannels(each.connection.getConnection(), ConnectionProtocol.PLAY)
                        .add(SyncAttachmentsPayload.TYPE.id());
            }
            IESEntity.of(player).addESMount(new ESMount(ESMount.BODY, PlayerPrefab.ID, ESMountFlags.SKIN));
            ESLevelRuntime.buildNow(player);
            test.accept(player);
        } finally {
            IESEntity body = IESEntity.of(player);
            for (ESMount mount : List.copyOf(body.esMounts())) {
                body.removeESMount(mount.id());
            }
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }
}
