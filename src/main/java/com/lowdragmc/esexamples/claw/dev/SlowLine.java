package com.lowdragmc.esexamples.claw.dev;

import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;

/** Holds back every message of this client's connection, both ways, as a line to a server far off does. For tests. */
public final class SlowLine extends ChannelDuplexHandler {

    private static final String NAME = "es_examples_claw_slow";

    private final int millis;
    private final int uneven;
    private final Random random = new Random(3);
    private final Queue<Runnable> in = new ArrayDeque<>();
    private final Queue<Runnable> out = new ArrayDeque<>();
    private long lastIn;
    private long lastOut;

    private SlowLine(int millis, int uneven) {
        this.millis = millis;
        this.uneven = uneven;
    }

    /** From now on each message takes {@code millis} longer, and up to {@code uneven} more. */
    public static void on(int millis, int uneven) {
        off();
        channel().pipeline().addBefore("packet_handler", NAME, new SlowLine(millis, uneven));
    }

    public static void off() {
        if (channel().pipeline().get(NAME) != null) {
            channel().pipeline().remove(NAME);
        }
    }

    private static Channel channel() {
        return Minecraft.getInstance().getConnection().getConnection().channel();
    }

    /** When a message may go on. */
    private long later(long last) {
        return Math.max(last, System.nanoTime() + (millis + (uneven > 0 ? random.nextInt(uneven) : 0)) * 1_000_000L);
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object message) {
        lastIn = later(lastIn);
        in.add(() -> ctx.fireChannelRead(message));
        goesOn(ctx, in, lastIn);
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object message, ChannelPromise promise) {
        lastOut = later(lastOut);
        out.add(() -> ctx.writeAndFlush(message, promise));
        goesOn(ctx, out, lastOut);
    }

    /** Lets the first that waits go on, whichever it is by then: so none overtakes another. */
    private static void goesOn(ChannelHandlerContext ctx, Queue<Runnable> waiting, long when) {
        ctx.executor().schedule(() -> waiting.remove().run(), when - System.nanoTime(), TimeUnit.NANOSECONDS);
    }
}
