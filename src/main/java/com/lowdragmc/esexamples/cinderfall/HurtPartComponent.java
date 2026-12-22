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
 * the body's armour and defences. It keeps what it has taken lately ({@link #pain}).
 */
public class HurtPartComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":hurt_part";

    @Configurable(name = "es_examples_cinderfall.hurt_part.damage", tips = "es_examples_cinderfall.hurt_part.damage.tips")
    @ConfigNumber(range = {0, 100}, wheel = 0.05)
    private float damage = 1f;

    /** How fast pain is over, damage a tick. */
    private static final float EASES = 0.4f;

    @Nullable
    private transient Subscription blows;

    private transient float pain;
    /** The body's tick {@link #pain} was as it says. */
    private transient int painAt;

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
            if (struck != null && struck.owner() == owner()) {
                incoming.setAmount(incoming.amount() * damage);
                pain = pain() + incoming.amount();
            }
        });
    }

    /** What this part has been struck for of late, on the server: each blow's damage, easing off as time goes. */
    public float pain() {
        Entity host = hostEntity();
        int now = host == null ? painAt : host.tickCount;
        pain = Math.max(0f, pain - EASES * Math.max(0, now - painAt));
        painAt = now;
        return pain;
    }

    public void soothe() {
        pain = 0f;
    }

    @Override
    public void onDisable() {
        if (blows != null) {
            blows.close();
            blows = null;
        }
    }
}
