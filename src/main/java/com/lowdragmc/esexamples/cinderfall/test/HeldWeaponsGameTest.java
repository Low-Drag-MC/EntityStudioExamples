package com.lowdragmc.esexamples.cinderfall.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.player.PlayerFacing;
import com.lowdragmc.entitystudio.runtime.player.PlayerFacingComponent;
import com.lowdragmc.entitystudio.runtime.player.PlayerFacingComponent.Mode;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import com.lowdragmc.esexamples.cinderfall.CinderfallTypes;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.esexamples.cinderfall.WielderFacingComponent;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;
import net.neoforged.neoforge.network.registration.ChannelAttributes;

/**
 * The weapon worn while its item is held ({@link HeldWeapons}): put on, taken off, and left alone when it is not ours;
 * and while it is worn, its wearer facing as its prefab says ({@link WielderFacingComponent}).
 *
 * <p>Not covered: the client building the prefab and the body playing its stance, which needs a client
 * ({@code es_examples_cinderfall_assets}).
 */
@GameTestHolder(ESExamples.MOD_ID)
public final class HeldWeaponsGameTest {

    private HeldWeaponsGameTest() {}

    /**
     * The blade taken into the main hand is put on as the hand's change is told, by the player's next tick, where vanilla
     * notices it; put away, it is taken off the same way.
     */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void holdingTheBladeWearsItAndPuttingItAwayTakesItOff(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        try {
            IESEntity body = IESEntity.of(player);
            assertTrue(helper, "nothing worn to begin with", body.esMount(HeldWeapons.MOUNT) == null);

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CinderfallItems.ZUIJIN.get()));
            player.doTick();
            ESMount worn = body.esMount(HeldWeapons.MOUNT);
            assertTrue(helper, "the blade is worn", worn != null);
            assertEq(helper, "its prefab", HeldWeapons.ZUIJIN, worn.prefab());
            assertEq(helper, "beside the body, changing nothing of it", ESMountFlags.ADDITIVE, worn.flags());

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            player.doTick();
            assertTrue(helper, "something else in the hand: the blade is taken off",
                    body.esMount(HeldWeapons.MOUNT) == null);
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }

    /**
     * The blade's prefab says how its wearer's body faces: held, the body faces and turns as its Wielder Facing says;
     * put away, as it did before, whatever that was.
     */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void theBladesPrefabTurnsItsWearerAndGivesTheTurnBack(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        try {
            PlayerFacingComponent facing = PlayerFacing.of(player);
            facing.setMode(Mode.CAMERA);
            facing.setTurningRate(777f);

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CinderfallItems.ZUIJIN.get()));
            player.doTick();
            ESLevelRuntime.buildNow(player);
            PrefabInstance blade = ESEntityRuntime.instance(player, HeldWeapons.MOUNT);
            WielderFacingComponent says =
                    blade == null ? null : blade.root().getComponent(WielderFacingComponent.class);
            assertTrue(helper, "the blade's prefab has its say on facing", says != null);
            assertEq(helper, "the blade turns the body to its walk", Mode.MOVEMENT, says.mode());
            assertEq(helper, "⭐ held, the body faces as the blade says", Mode.MOVEMENT, facing.mode());
            assertEq(helper, "⭐ and turns as fast as it says", says.turningRate(), facing.turningRate());

            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.doTick();
            ESLevelRuntime.buildNow(player);
            assertTrue(helper, "put away", ESEntityRuntime.instance(player, HeldWeapons.MOUNT) == null);
            assertEq(helper, "⭐ the body faces as it did before", Mode.CAMERA, facing.mode());
            assertEq(helper, "⭐ and turns as it did", 777f, facing.turningRate());
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }

    /**
     * A body built after the blade, the blade itself left as it is: a new body, with its own settings, faces as the blade
     * says too, told by the body's being built. The blade taken off, that body faces as its own settings said, not as the
     * body before it did.
     */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void aBodyBuiltUnderTheWornBladeFacesAsItSays(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        try {
            IESEntity body = IESEntity.of(player);
            PlayerFacingComponent first = PlayerFacing.of(player);
            float ownRate = first.turningRate();
            first.setMode(Mode.CAMERA);
            first.setTurningRate(777f);
            // on a mount of its own, which HeldWeapons leaves alone: the body comes and goes under it
            String mount = "test_blade";
            body.addESMount(new ESMount(mount, HeldWeapons.ZUIJIN, ESMountFlags.ADDITIVE));
            ESLevelRuntime.buildNow(player);
            PrefabInstance blade = ESEntityRuntime.instance(player, mount);
            assertTrue(helper, "the blade worn", blade != null);
            assertEq(helper, "the body faces as it says", Mode.MOVEMENT, PlayerFacing.of(player).mode());

            body.removeESMount(ESMount.BODY);
            ESLevelRuntime.buildNow(player);
            assertTrue(helper, "the body taken off", PlayerFacing.of(player) == null);

            body.addESMount(new ESMount(ESMount.BODY, PlayerPrefab.ID, ESMountFlags.SKIN));
            ESLevelRuntime.buildNow(player);
            PlayerFacingComponent built = PlayerFacing.of(player);
            assertTrue(helper, "a body again", built != null);
            assertTrue(helper, "the blade not built again", ESEntityRuntime.instance(player, mount) == blade);
            assertEq(helper, "⭐ the body built under it faces as the blade says", Mode.MOVEMENT, built.mode());

            body.removeESMount(mount);
            ESLevelRuntime.buildNow(player);
            assertTrue(helper, "the blade taken off", ESEntityRuntime.instance(player, mount) == null);
            assertEq(helper, "⭐ that body faces as its own settings said", Mode.VANILLA, built.mode());
            assertEq(helper, "⭐ and turns as they said", ownRate, built.turningRate());
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }

    /** The blade's facing switched off while worn gives the turn back; switched on again, takes it again. */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void theBladesFacingSwitchedOffAndOnGivesTheTurnBackAndTakesItAgain(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        try {
            PlayerFacingComponent facing = PlayerFacing.of(player);
            facing.setMode(Mode.CAMERA);
            facing.setTurningRate(777f);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CinderfallItems.ZUIJIN.get()));
            player.doTick();
            ESLevelRuntime.buildNow(player);
            PrefabInstance blade = ESEntityRuntime.instance(player, HeldWeapons.MOUNT);
            WielderFacingComponent says =
                    blade == null ? null : blade.root().getComponent(WielderFacingComponent.class);
            assertTrue(helper, "the blade worn", says != null);
            assertEq(helper, "held: as the blade says", Mode.MOVEMENT, facing.mode());

            says.setEnabled(false);
            assertEq(helper, "⭐ switched off: as before", Mode.CAMERA, facing.mode());
            assertEq(helper, "⭐ turning as before", 777f, facing.turningRate());

            says.setEnabled(true);
            assertEq(helper, "⭐ switched on: as the blade says again", Mode.MOVEMENT, facing.mode());
            assertEq(helper, "turning as it says", says.turningRate(), facing.turningRate());
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }

    /** Picking another slot that holds the blade too changes nothing: the blade worn stays, not built again. */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void fromOneBladeToAnotherTheWornOneStays(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        try {
            IESEntity body = IESEntity.of(player);
            player.getInventory().setItem(0, new ItemStack(CinderfallItems.ZUIJIN.get()));
            player.getInventory().setItem(1, new ItemStack(CinderfallItems.ZUIJIN.get()));
            player.getInventory().selected = 0;
            player.doTick();
            ESLevelRuntime.buildNow(player);
            ESMount worn = body.esMount(HeldWeapons.MOUNT);
            PrefabInstance blade = ESEntityRuntime.instance(player, HeldWeapons.MOUNT);
            assertTrue(helper, "the blade worn", worn != null && blade != null);

            player.getInventory().selected = 1;
            player.doTick();
            ESLevelRuntime.buildNow(player);
            assertTrue(helper, "⭐ the same mount", body.esMount(HeldWeapons.MOUNT) == worn);
            assertTrue(helper, "⭐ the same tree", ESEntityRuntime.instance(player, HeldWeapons.MOUNT) == blade);
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }

    /**
     * Something else worn where a held weapon goes stays while no weapon of ours is held, and a weapon taken into the
     * hand replaces it: one weapon at a time.
     */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void anotherMountThereIsLeftUntilAWeaponReplacesIt(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        try {
            IESEntity body = IESEntity.of(player);
            ResourceLocation other = ResourceLocation.fromNamespaceAndPath("es_examples_test", "not_a_weapon");
            body.addESMount(new ESMount(HeldWeapons.MOUNT, other, ESMountFlags.ADDITIVE));

            HeldWeapons.sync(player);
            assertEq(helper, "an empty hand leaves it on", other, body.esMount(HeldWeapons.MOUNT).prefab());

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CinderfallItems.ZUIJIN.get()));
            HeldWeapons.sync(player);
            assertEq(helper, "the blade held replaces it", HeldWeapons.ZUIJIN, body.esMount(HeldWeapons.MOUNT).prefab());

            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            HeldWeapons.sync(player);
            assertTrue(helper, "and goes as the blade goes", body.esMount(HeldWeapons.MOUNT) == null);
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }

    /**
     * The blade is made for the built-in player: held by a player wearing another body, or none, it is not put on;
     * taking the built-in player off takes it off too, and putting it back on puts the blade back. The body's change is
     * told as it is, the hand unchanged: nothing else asks.
     */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void withoutTheBuiltInPlayerTheBladeIsNotWorn(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        try {
            IESEntity body = IESEntity.of(player);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CinderfallItems.ZUIJIN.get()));
            player.doTick();
            assertTrue(helper, "worn over the built-in player", body.esMount(HeldWeapons.MOUNT) != null);

            body.removeESMount(ESMount.BODY);
            // where a change of mounts is told, as the trees are about to be built for it
            ESLevelRuntime.buildNow(player);
            assertTrue(helper, "⭐ the built-in player taken off: the blade too", body.esMount(HeldWeapons.MOUNT) == null);

            ResourceLocation other = ResourceLocation.fromNamespaceAndPath("es_examples_test", "another_body");
            body.addESMount(new ESMount(ESMount.BODY, other, ESMountFlags.SKIN));
            ESLevelRuntime.buildNow(player);
            assertTrue(helper, "another body: not put on", body.esMount(HeldWeapons.MOUNT) == null);

            body.addESMount(new ESMount(ESMount.BODY, PlayerPrefab.ID, ESMountFlags.SKIN));
            ESLevelRuntime.buildNow(player);
            ESMount worn = body.esMount(HeldWeapons.MOUNT);
            assertTrue(helper, "⭐ the built-in player back on, the blade still in hand: worn again", worn != null);
            assertEq(helper, "the blade", HeldWeapons.ZUIJIN, worn.prefab());
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }

    /**
     * Mounts are kept over a death, the hand is not: a player who died holding the blade comes back wearing it with
     * nothing in hand, and no change of hand says so. It is taken off as the player comes back.
     */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void aPlayerRespawningEmptyHandedHasTheBladeTakenOff(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ServerPlayer respawned = null;
        try {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CinderfallItems.ZUIJIN.get()));
            player.doTick();
            assertTrue(helper, "worn before", IESEntity.of(player).esMount(HeldWeapons.MOUNT) != null);

            respawned = helper.getLevel().getServer().getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
            assertTrue(helper, "a new player, nothing in hand",
                    respawned != player && respawned.getMainHandItem().isEmpty());
            IESEntity body = IESEntity.of(respawned);
            assertTrue(helper, "its body kept", body.esMount(ESMount.BODY) != null);
            assertTrue(helper, "⭐ the blade taken off as it came back", body.esMount(HeldWeapons.MOUNT) == null);
            helper.succeed();
        } finally {
            leave(helper, respawned != null ? respawned : player);
        }
    }

    /**
     * Coming back keeping everything (leaving the End; or a death with keepInventory): the blade still in hand, it stays
     * on, and the new player's body is heard as the old one's was.
     */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void aPlayerComingBackWithTheBladeKeepsItAndIsHeard(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ServerPlayer respawned = null;
        try {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CinderfallItems.ZUIJIN.get()));
            player.doTick();
            assertTrue(helper, "worn before", IESEntity.of(player).esMount(HeldWeapons.MOUNT) != null);

            respawned = helper.getLevel().getServer().getPlayerList()
                    .respawn(player, true, Entity.RemovalReason.CHANGED_DIMENSION);
            assertTrue(helper, "a new player, the blade in hand",
                    respawned != player && respawned.getMainHandItem().is(CinderfallItems.ZUIJIN.get()));
            IESEntity body = IESEntity.of(respawned);
            assertTrue(helper, "⭐ the blade still worn", body.esMount(HeldWeapons.MOUNT) != null);

            body.removeESMount(ESMount.BODY);
            ESLevelRuntime.buildNow(respawned);
            assertTrue(helper, "⭐ the new player's body heard: taken off, the blade too",
                    body.esMount(HeldWeapons.MOUNT) == null);
            helper.succeed();
        } finally {
            leave(helper, respawned != null ? respawned : player);
        }
    }

    /** A dimension change keeps the player, and what listens to its body: taking the body off there takes the blade. */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void inAnotherDimensionTheBodyIsStillHeard(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        try {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CinderfallItems.ZUIJIN.get()));
            player.doTick();
            ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
            assertTrue(helper, "a nether to go to", nether != null);
            Entity moved = player.changeDimension(new DimensionTransition(
                    nether, player.position(), Vec3.ZERO, 0f, 0f, DimensionTransition.DO_NOTHING));
            assertTrue(helper, "the same player, there", moved == player && player.level() == nether);
            IESEntity body = IESEntity.of(player);
            assertTrue(helper, "the blade still worn", body.esMount(HeldWeapons.MOUNT) != null);

            body.removeESMount(ESMount.BODY);
            ESLevelRuntime.buildNow(player);
            assertTrue(helper, "⭐ the body taken off there: the blade too", body.esMount(HeldWeapons.MOUNT) == null);
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }

    /**
     * A player coming into the game wearing the blade from before, with nothing in hand: no change of hand says so, and
     * it is taken off as they log in.
     */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void aPlayerLoggingInEmptyHandedHasTheBladeTakenOff(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        try {
            IESEntity body = IESEntity.of(player);
            body.addESMount(new ESMount(HeldWeapons.MOUNT, HeldWeapons.ZUIJIN, ESMountFlags.ADDITIVE));
            ESLevelRuntime.buildNow(player);
            assertTrue(helper, "worn, the hand empty", body.esMount(HeldWeapons.MOUNT) != null);

            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
            assertTrue(helper, "⭐ taken off as they come in", body.esMount(HeldWeapons.MOUNT) == null);
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }

    /** A mock player wearing the built-in player, as a new player does. */
    private static ServerPlayer player(GameTestHelper helper) {
        CinderfallTypes.register();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        // a mount is sent to the player and to every player tracking it, mock players included, whose connections take
        // no attachments until told they do
        for (ServerPlayer each : helper.getLevel().getServer().getPlayerList().getPlayers()) {
            ChannelAttributes.getOrCreateCommonChannels(each.connection.getConnection(), ConnectionProtocol.PLAY)
                    .add(SyncAttachmentsPayload.TYPE.id());
        }
        IESEntity.of(player).addESMount(new ESMount(ESMount.BODY, PlayerPrefab.ID, ESMountFlags.SKIN));
        // nothing ticks a mock player's body into being, where its facing settings live
        ESLevelRuntime.buildNow(player);
        return player;
    }

    private static void leave(GameTestHelper helper, ServerPlayer player) {
        IESEntity body = IESEntity.of(player);
        for (ESMount mount : List.copyOf(body.esMounts())) {
            body.removeESMount(mount.id());
        }
        helper.getLevel().getServer().getPlayerList().remove(player);
    }
}
