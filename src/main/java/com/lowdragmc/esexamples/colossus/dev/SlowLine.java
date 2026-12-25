package com.lowdragmc.esexamples.colossus.dev;

import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;

/** Makes this client's line to its server slow, both ways: each packet waits, and none overtakes another. */
public final class SlowLine extends ChannelDuplexHandler {

    private static final String NAME = "es_examples_colossus_slow";

    private final int each;
    private final int jitter;
    private long lastIn;
    private long lastOut;

    private SlowLine(int each, int jitter) {
        this.each = each;
        this.jitter = jitter;
    }

    /** {@code trip} there and back, milliseconds, and up to {@code jitter} more each way; 0 for as fast as it is. */
    public static void set(int trip, int jitter) {
        Channel channel = Minecraft.getInstance().getConnection().getConnection().channel();
        channel.eventLoop().execute(() -> {
            if (channel.pipeline().get(NAME) != null) {
                channel.pipeline().remove(NAME);
            }
            if (trip > 0) {
                channel.pipeline().addBefore("packet_handler", NAME, new SlowLine(trip / 2, jitter));
            }
        });
    }

    private long due(long last) {
        return Math.max(last, System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(each + (long) (Math.random() * jitter)));
    }

    @Override
    public void channelRead(ChannelHandlerContext context, Object message) {
        lastIn = due(lastIn);
        context.executor().schedule(() -> context.fireChannelRead(message), lastIn - System.nanoTime(), TimeUnit.NANOSECONDS);
    }

    @Override
    public void write(ChannelHandlerContext context, Object message, ChannelPromise promise) {
        lastOut = due(lastOut);
        context.executor().schedule(() -> context.writeAndFlush(message, promise), lastOut - System.nanoTime(), TimeUnit.NANOSECONDS);
    }
}
