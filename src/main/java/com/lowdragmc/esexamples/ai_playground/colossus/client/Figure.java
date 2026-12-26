package com.lowdragmc.esexamples.ai_playground.colossus.client;

import com.lowdragmc.entitystudio.core.montage.DynamicMontage;
import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.player.PlayerAnimLayers;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.KitComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.Parts;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb.Phase;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Field;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Tuning;
import com.lowdragmc.esexamples.ai_playground.colossus.climb.ClimberMovement;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** How somebody in the arena looks and sounds beyond walking and climbing, for everybody who sees them. */
final class Figure {

    /** Blocks from one hand to the next. */
    private static final float ARM_LENGTH = 0.62f;
    /** Ticks between two beats of a heart that can hardly hold on. */
    private static final int HEART = 18;

    private final Looks looks;
    private final ArenaComponent arena;
    private final Player player;
    private final KitComponent kit;
    private final Blade blade;

    private Phase phase = Phase.OFF;
    private int charge;
    private int roll;
    private int plunges = -1;
    private int downs = -1;
    private float health = Float.NaN;

    /** The clip that plays over their walking and climbing, or null. */
    @Nullable
    private String plays;

    private int stops;
    /** How far they have climbed since a hand was last heard, and where they were. */
    private float climbed;

    private final Vector3f was = new Vector3f();
    private int beats;

    Figure(Looks looks, ArenaComponent arena, Player player, ClimberMovement mover) {
        kit = mover.owner().getComponent(KitComponent.class);
        blade = new Blade(mover.owner().findByName(Parts.SWORD));
        this.looks = looks;
        this.arena = arena;
        this.player = player;
    }

    KitComponent kit() {
        return kit;
    }

    private Vector3f chest() {
        Vec3 at = player.position().subtract(arena.origin());
        return new Vector3f((float) at.x, (float) at.y + Tuning.CHEST, (float) at.z);
    }

    /** They are out of the arena or in another kit: what their arms were held up for is over. */
    void rest() {
        play(null, "", 0);
    }

    void tick(ClimberMovement mover) {
        Climb c = mover.climb();
        if (c.phase != phase) {
            Cue cue = switch (c.phase) {
                case CLIMB -> phase == Phase.STAND ? null : Cue.GRAB;
                case HOP -> Cue.HOP;
                case SLIDE -> Cue.SLIP;
                case STAND -> phase == Phase.OFF ? Cue.LAND : null;
                case OFF -> null;
            };
            if (cue != null) {
                looks.play(cue, chest());
            }
        }
        blade.tick(c.charge);
        climbed = c.phase == Phase.CLIMB && phase == Phase.CLIMB ? climbed + was.distance(c.at) : 0f;
        was.set(c.at);
        if (climbed > ARM_LENGTH) {
            climbed = 0f;
            looks.play(Cue.CLIMB, chest());
        }
        beats = c.on() && c.phase != Phase.STAND && c.grip < Tuning.GRIP / 4 ? beats + 1 : 0;
        if (beats % HEART == 1 && player == Minecraft.getInstance().player) {
            looks.play(Cue.TIRED, chest());
        }
        if (c.charge > 0 && charge == 0) {
            looks.play(Cue.RAISE, chest());
        }
        if (plunges >= 0 && c.plunges > plunges) {
            plunged(c);
        } else if (c.roll > 0 && roll == 0) {
            looks.play(Cue.ROLL, chest());
            play(Parts.ROLL, PlayerAnimLayers.SLOT_FULL_BODY, Tuning.ROLL_TICKS);
        }
        boolean clings = c.phase == Phase.CLIMB && c.charge == 0 && arena.shaking(arena.clock(), c.bone) > Tuning.SHAKEN;
        if (stops > 0) {
            stops--;
        }
        if (c.charge > 0) {
            play(Parts.RAISE, PlayerAnimLayers.SLOT_UPPER_BODY, 0);
        } else if (clings) {
            play(Parts.CLING, PlayerAnimLayers.SLOT_UPPER_BODY, 0);
        } else if (stops == 0) {
            play(null, "", 0);
        }
        phase = c.phase;
        charge = c.charge;
        roll = c.roll;
        plunges = c.plunges;

        if (kit.health() < health - 0.5f) {
            looks.play(Cue.HURT, chest());
        }
        if (downs >= 0 && kit.downs() > downs) {
            looks.play(Cue.STRUCK_DOWN, chest());
            if (player == Minecraft.getInstance().player) {
                Eye.look(-chest().x, -chest().z);
            }
        }
        health = kit.health();
        downs = kit.downs();
    }

    private void plunged(Climb c) {
        play(Parts.PLUNGE, PlayerAnimLayers.SLOT_UPPER_BODY, Tuning.RECOVER_TICKS);
        if (c.plungeSeal < 0) {
            looks.play(Cue.HOP, chest());
            return;
        }
        Field.Mark mark = arena.seals().get(c.plungeSeal);
        boolean shut = !arena.health().isOpen(c.plungeSeal) && !arena.health().isBroken(c.plungeSeal);
        looks.struck(mark, shut ? Cue.CLANG : Cue.PLUNGE);
    }

    /** Plays a clip instead of the one before, for so many ticks; 0 for as long as it is asked for. */
    private void play(@Nullable String clip, String slot, int ticks) {
        if (clip == null ? plays == null : clip.equals(plays) && ticks == 0) {
            return;
        }
        AnimationBlueprintComponent body = ESEntityRuntime.find(player, AnimationBlueprintComponent.class);
        if (body == null) {
            return;
        }
        plays = clip;
        stops = ticks;
        if (clip == null) {
            body.montages().stop(0.15f, null);
            return;
        }
        String ref = new DynamicMontage(Parts.clip(clip), slot, 0.06f, 0.15f, clip.equals(Parts.CLING) ? 60f : 1f).ref();
        Montage montage = body.owner().tree().assets().get(ESAssetKinds.MONTAGE, ref);
        if (montage != null) {
            body.montages().play(montage, ref, 1f, 0f, true);
        }
    }
}
