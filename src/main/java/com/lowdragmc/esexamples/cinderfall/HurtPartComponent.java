package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.util.Subscription;
import com.lowdragmc.entitystudio.runtime.collision.Body;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * How much a blow on the collider beside this hurts its body: the damage times {@link #damage}. On the server, before
 * the body's armour and defences.
 */
public class HurtPartComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":hurt_part";

    @Configurable(name = "es_examples_cinderfall.hurt_part.damage", tips = "es_examples_cinderfall.hurt_part.damage.tips")
    @ConfigNumber(range = {0, 100}, wheel = 0.05)
    private float damage = 1f;

    @Nullable
    private transient Subscription blows;

    public HurtPartComponent() {}

    public HurtPartComponent(float damage) {
        setDamage(damage);
    }

    @Override
    public String type() {
        return TYPE;
    }

    public void setDamage(float damage) {
        this.damage = Math.max(0f, damage);
    }

    @Override
    public void onEnable() {
        Entity host = hostEntity();
        if (host == null || host.level().isClientSide()) {
            return;
        }
        blows = Body.of(host).onDamageIncoming(incoming -> {
            HitResult hit = incoming.info().hit();
            ColliderComponent struck = hit == null ? null : hit.volume();
            if (damage != 1f && struck != null && struck.owner() == owner()) {
                incoming.setAmount(incoming.amount() * damage);
            }
        });
    }

    @Override
    public void onDisable() {
        if (blows != null) {
            blows.close();
            blows = null;
        }
    }
}
