package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.script.ScriptClass;
import com.lowdragmc.entitystudio.core.util.Subscription;
import com.lowdragmc.entitystudio.runtime.collision.Body;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.collision.Overlap;
import com.lowdragmc.entitystudio.runtime.combat.EsDamage;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Hurts and throws what the car runs into, by how fast it was going: put beside a volume that reports overlaps (a
 * trigger across the car's nose). Below {@link #minimumSpeed} nothing happens, so a car nudging a sheep along does it
 * no harm.
 *
 * <p>The server's: health is. The damage is the driver's doing when there is one, so a kill is theirs and a mob turns
 * on them; with nobody driving, the car's own.
 */
@ScriptClass(category = "es_examples_vehicle.vehicle")
public class VehicleImpactComponent extends ESComponent {

    public static final String TYPE = "es_examples_vehicle:vehicle_impact";

    @Configurable(name = "es_examples_vehicle.vehicle_impact.min_speed", tips = "es_examples_vehicle.vehicle_impact.min_speed.tips")
    @ConfigNumber(range = {0f, 100f})
    public float minimumSpeed = 3f;

    @Configurable(name = "es_examples_vehicle.vehicle_impact.damage", tips = "es_examples_vehicle.vehicle_impact.damage.tips")
    @ConfigNumber(range = {0f, 100f})
    public float damagePerSpeed = 1f;

    @Configurable(name = "es_examples_vehicle.vehicle_impact.knockback", tips = "es_examples_vehicle.vehicle_impact.knockback.tips")
    @ConfigNumber(range = {0f, 10f})
    public float knockbackPerSpeed = 0.15f;

    /** A registered damage type id; empty, the driver's attack (a player's) or a plain hit. */
    @Configurable(name = "es_examples_vehicle.vehicle_impact.damage_type", tips = "es_examples_vehicle.vehicle_impact.damage_type.tips")
    public String damageType = "";

    private transient Subscription overlaps;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public void onEnable() {
        ESObject self = owner();
        ColliderComponent volume = self == null ? null : self.getComponent(ColliderComponent.class);
        if (volume == null || level() == null || level().isClientSide) {
            return;
        }
        overlaps = volume.onBeginOverlap(this::struck);
    }

    @Override
    public void onDisable() {
        if (overlaps != null) {
            overlaps.close();
            overlaps = null;
        }
    }

    private void struck(Overlap overlap) {
        Entity car = hostEntity();
        Entity other = Body.ownerOf(overlap.other());
        if (car == null || other == car || !(other instanceof LivingEntity) || car.hasPassenger(other)) {
            return;
        }
        if (!(ESEntityRuntime.mover(car) instanceof VehicleMovementComponent mover)) {
            return;
        }
        float speed = Math.abs(mover.getForwardSpeed());
        if (speed < minimumSpeed) {
            return;
        }
        Entity driver = car.getControllingPassenger();
        float dealt = EsDamage.apply(
                other, (speed - minimumSpeed) * damagePerSpeed, driver != null ? driver : car, car, damageType);
        if (dealt > 0f) {
            EsDamage.knockBack(other, speed * knockbackPerSpeed, car.position());
        }
    }
}
