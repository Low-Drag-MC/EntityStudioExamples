package com.lowdragmc.esexamples.vehicle.client;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.esexamples.vehicle.riding.DriverComponent;
import net.minecraft.client.player.Input;
import net.minecraft.world.phys.Vec2;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

/**
 * The walk up to a car's door ({@link DriverComponent#walkPush}) as the player's movement keys: their push for the tick
 * put in place of the keys', after the keys were read and before the player moves by them. A movement key of the
 * player's own ends the walk.
 */
public final class WalkUpInput {

    private WalkUpInput() {}

    public static void onMovementInput(MovementInputUpdateEvent event) {
        DriverComponent driver = ESEntityRuntime.find(event.getEntity(), DriverComponent.class);
        if (driver == null || !driver.isWalkingUp()) {
            return;
        }
        Input input = event.getInput();
        boolean own = input.forwardImpulse != 0f || input.leftImpulse != 0f || input.jumping || input.shiftKeyDown;
        Vec2 push = driver.walkPush(event.getEntity(), own);
        if (push == null) {
            return;
        }
        input.leftImpulse = push.x;
        input.forwardImpulse = push.y;
        input.up = input.down = input.left = input.right = false;
        input.jumping = false;
        input.shiftKeyDown = false;
    }
}
