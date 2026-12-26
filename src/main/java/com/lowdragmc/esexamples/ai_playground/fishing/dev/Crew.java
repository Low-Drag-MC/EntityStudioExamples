package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import com.lowdragmc.esexamples.ai_playground.fishing.BottleComponent;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingAct.Action;
import com.lowdragmc.esexamples.ai_playground.fishing.Hands;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Bottle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fisher;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;
import net.neoforged.neoforge.network.registration.ChannelAttributes;

/**
 * Stand-ins for the others of a crew, on the server of this very game: each does with its hands what it was last told, so
 * that one can be looked at while it does. All of it on the server's thread.
 */
final class Crew {

    private static final List<Crew> ALL = new ArrayList<>();
    private static boolean listens;

    final ServerPlayer player;
    private final BottleComponent bottle;
    private int strokes;
    private int ahead;
    private int turn;
    private boolean reels;
    private float yaw;
    private float pitch;

    private Crew(ServerPlayer player, BottleComponent bottle) {
        this.player = player;
        this.bottle = bottle;
    }

    /** One more, by that name, on the pier at (x, z). */
    static Crew join(BottleComponent bottle, String name, float x, float z) {
        ServerLevel level = (ServerLevel) bottle.level();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        ChannelAttributes.getOrCreateCommonChannels(connection, ConnectionProtocol.PLAY).add(SyncAttachmentsPayload.TYPE.id());
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setNoGravity(true);
        Vec3 by = bottle.place().origin();
        player.setPos(by.x + 9, by.y, by.z);
        bottle.act(player, Action.ENTER, 0, 0f);
        Crew one = new Crew(player, bottle);
        one.stands(x, z);
        ALL.add(one);
        if (!listens) {
            listens = true;
            NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> List.copyOf(ALL).forEach(Crew::tick));
        }
        return one;
    }

    static Crew named(String name) {
        return ALL.stream().filter(one -> one.player.getGameProfile().getName().equals(name)).findFirst().orElseThrow();
    }

    static void allGone() {
        for (Crew one : ALL) {
            one.bottle.act(one.player, Action.LEAVE, 0, 0f);
            one.player.getServer().getPlayerList().remove(one.player);
        }
        ALL.clear();
    }

    int who() {
        return bottle.game().who(player.getUUID());
    }

    Fisher fisher() {
        return bottle.voyage().fishers[who()];
    }

    void stands(float x, float z) {
        player.setPos(bottle.place().level(x, Bottle.DECK, z));
    }

    /** Onto that seat, wherever the boat is. */
    void sits(int boat, int seat) {
        Voyage voyage = bottle.voyage();
        voyage.board(who(), boat, seat);
        player.startRiding(bottle.hostEntity(), true);
    }

    /** Out of the boat. */
    void lands() {
        bottle.voyage().goAshore(who());
        player.stopRiding();
    }

    void rows(int ahead, int turn) {
        this.ahead = ahead;
        this.turn = turn;
    }

    void reels(boolean on) {
        reels = on;
    }

    /** Which way it looks: off the bow for who sits, along the rules' yaw for who stands. */
    void looks(float yaw, float pitch) {
        this.yaw = yaw;
        this.pitch = pitch;
    }

    void casts(float power) {
        bottle.act(player, Action.CAST, 0, power);
    }

    private void tick() {
        if (player.isRemoved() || bottle.voyage() == null || who() < 0) {
            return;
        }
        Fisher one = fisher();
        float to = one.boat >= 0 ? bottle.voyage().boats[one.boat].yaw + yaw : yaw;
        int keys = (ahead > 0 ? Hands.AHEAD : ahead < 0 ? Hands.BACK : 0) | (turn > 0 ? Hands.LEFT : turn < 0 ? Hands.RIGHT : 0) | (reels ? Hands.REELS : 0);
        boolean rows = one.boat >= 0 && one.seat == 0;
        bottle.hands(player, new Hands(bottle.hostEntity().getId(), rows ? ++strokes : 0, keys, (float) Math.IEEEremainder(to, 2 * Math.PI), pitch));
        player.setYRot(bottle.place().yaw(to));
        player.setXRot((float) -Math.toDegrees(pitch));
        player.setYHeadRot(player.getYRot());
    }
}
