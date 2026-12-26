package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.esexamples.ai_playground.fishing.Chart;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Those who sit in the boats, as they are drawn: with their hips on the very seat of the boat of this frame, however it
 * lies, and leaning with it, though less than it does. Where their entities are matters to nobody's eyes.
 */
final class Riders {

    /** From the feet of who stands to the hips, blocks: about there the model of who sits is bent. */
    static final float HIPS = 0.7f;
    /** How much of the boat's tilt goes into who sits in it. */
    private static final float LEANS = 0.7f;

    private Riders() {}

    static void register(IEventBus bus) {
        // before EntityStudio draws them in this same event; the renderer takes its own pose off the stack again
        bus.addListener(EventPriority.HIGH, RenderLivingEvent.Pre.class, event -> {
            if (event.getEntity() instanceof Player player && player.isPassenger()) {
                for (SeaView view : SeaView.shown()) {
                    Chart.Sailor sailor = view.chart().sailor(player);
                    if (sailor != null && sailor.boat() >= 0 && player.getVehicle() == view.bottle().hostEntity() && view.boats[sailor.boat()].isKnown()) {
                        if (player == Minecraft.getInstance().player && view.leapEye.isInHead()) {
                            event.setCanceled(true);
                        } else {
                            event.getPoseStack().mulPose(moved(view, player, sailor, event.getPartialTick()));
                        }
                        return;
                    }
                }
            }
        });
    }

    /** How the picture of who sits there is moved from where their entity is, about its feet. */
    static Matrix4f moved(SeaView view, Player player, Chart.Sailor sailor, float partial) {
        Vec3 off = seat(view, sailor.boat(), sailor.seat(), partial).subtract(player.getPosition(partial));
        BoatLook boat = view.boats[sailor.boat()];
        Quaternionf level = view.place().facing(boat.yaw(partial), 0f, 0f);
        Quaternionf lies = view.place().facing(boat.yaw(partial), boat.pitch(partial) * LEANS, boat.roll(partial) * LEANS);
        return new Matrix4f().translate((float) off.x, (float) off.y, (float) off.z).rotate(lies.mul(level.conjugate())).translate(0f, -HIPS, 0f);
    }

    /** Where the hips of who sits there are in this frame. */
    static Vec3 seat(SeaView view, int boat, int seat, float partial) {
        BoatLook look = view.boats[boat];
        float[] at = Voyage.SEAT[seat];
        // the boat's prefab looks along −z
        Vector3f on = view.place().facing(look.yaw(partial), look.pitch(partial), look.roll(partial)).transform(new Vector3f(-at[0], at[1], -at[2]));
        return view.place().level(look.at(partial)).add(on.x, on.y, on.z);
    }
}
