package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.notify.NotifyContext;
import com.lowdragmc.entitystudio.core.notify.NotifyKind;
import com.lowdragmc.entitystudio.core.notify.NotifyType;
import com.lowdragmc.entitystudio.core.notify.NotifyTypes;
import com.lowdragmc.entitystudio.core.util.Subscription;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.collision.Body;
import com.lowdragmc.entitystudio.runtime.combat.Hit;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.notify.ConfiguredStateNotify;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What a blow feels like as it lands, over the Attack Window whose hits it hears: the sound of it where it struck, and
 * for whoever steers the body the blow caught for a moment in what it struck, and the view jolted. Put before that
 * window in the montage, to be listening as it opens.
 *
 * <p>On the clients, each by its own play of the montage, so it comes with the picture of the blow and not after the
 * server has answered. Only the player whose body it is has the montage held back and the view shaken; that hold is
 * predicted, the server holding its play as long.
 */
public final class ImpactNotify extends ConfiguredStateNotify<ImpactNotify.Open> {

    public static final String ID = CinderfallExample.NS + ":impact";
    public static final NotifyType<ImpactNotify> TYPE =
            NotifyTypes.register(NotifyType.builder(ID, NotifyKind.STATE, ImpactNotify::new)
                    .montageOnly()
                    .color(0xFFFF9A5C)
                    .build());

    /** How slowly the montage goes on while held: not quite still, or the pose would look stuck. */
    private static final float HELD_RATE = 0.04f;
    /** A sweep through a crowd is one sound a body, up to this many. */
    private static final int SOUNDS = 3;

    @Configurable(name = "es_examples_cinderfall.impact.hold", tips = "es_examples_cinderfall.impact.hold.tips")
    @ConfigNumber(range = {0, 0.5}, wheel = 0.01)
    private float hold = 0.06f;

    @Configurable(name = "es_examples_cinderfall.impact.shake", tips = "es_examples_cinderfall.impact.shake.tips")
    @ConfigNumber(range = {0, 5}, wheel = 0.1)
    private float shake = 1f;

    @Configurable(name = "es_examples_cinderfall.impact.sound", tips = "es_examples_cinderfall.impact.sound.tips")
    private String sound = "";

    /** One play's window: what it hears by, and how long the montage is still held. */
    public static final class Open {
        @Nullable
        private Subscription hits;

        @Nullable
        private AbilitySystemComponent steered;

        private boolean struck;
        /** Ticked before: the tick of the frame it began in is over by when a blow of that frame holds it. */
        private boolean ticked;

        private float held;
        private int sounds;
    }

    public ImpactNotify() {}

    public ImpactNotify(float hold, float shake, String sound) {
        this.hold = Math.max(0f, hold);
        this.shake = Math.max(0f, shake);
        this.sound = sound == null ? "" : sound;
    }

    @Override
    public NotifyType<?> type() {
        return TYPE;
    }

    @Nullable
    @Override
    public Open begin(NotifyContext ctx) {
        if (!ctx.env().clientSide() || ctx.env().editorPreview()) {
            return null;
        }
        PrefabInstance tree = ctx.host() instanceof ESObject object ? object.tree() : null;
        Entity body = tree == null ? null : tree.host();
        if (body == null) {
            return null;
        }
        Open open = new Open();
        int play = ctx.montageInstanceId();
        open.steered = ESEntityRuntime.isLocallyControlled(body) ? AbilitySystems.of(body) : null;
        open.hits = Body.of(body).onHit(hit -> {
            if (!hit.authority() && hit.montageInstanceId() == play) {
                struck(open, body, play, hit);
            }
        });
        return open;
    }

    private void struck(Open open, Entity body, int play, Hit hit) {
        if (open.sounds < SOUNDS) {
            open.sounds++;
            playSound(body, hit.point());
        }
        if (open.struck) {
            return;
        }
        open.struck = true;
        if (open.steered == null) {
            return;
        }
        Jolts.knock(body.position(), shake);
        if (hold > 0f && open.steered.abilityPlaying(play) != null) {
            open.held = hold;
            open.steered.currentMontageSetPlayRate(HELD_RATE);
        }
    }

    private void playSound(Entity body, Vec3 at) {
        ResourceLocation id = sound.isEmpty() ? null : ResourceLocation.tryParse(sound);
        SoundEvent event = id == null ? null : BuiltInRegistries.SOUND_EVENT.get(id);
        if (event != null) {
            float pitch = 0.94f + body.getRandom().nextFloat() * 0.12f;
            body.level().playLocalSound(at.x, at.y, at.z, event, SoundSource.PLAYERS, 1f, pitch, false);
        }
    }

    @Override
    public void tick(NotifyContext ctx, @Nullable Open open) {
        if (open == null) {
            return;
        }
        if (!open.ticked) {
            open.ticked = true;
        } else if (open.held > 0f) {
            open.held -= ctx.frameDelta();
            if (open.held <= 0f) {
                letGo(ctx, open);
            }
        }
    }

    @Override
    public void end(NotifyContext ctx, @Nullable Open open) {
        if (open == null) {
            return;
        }
        if (open.hits != null) {
            open.hits.close();
        }
        if (open.held > 0f) {
            letGo(ctx, open);
        }
    }

    /** Going on at its own pace, if it is still what the body plays. */
    private static void letGo(NotifyContext ctx, Open open) {
        open.held = 0f;
        if (open.steered != null && open.steered.abilityPlaying(ctx.montageInstanceId()) != null) {
            open.steered.currentMontageSetPlayRate(1f);
        }
    }
}
