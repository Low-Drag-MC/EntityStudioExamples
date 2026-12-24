package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigList;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import com.lowdragmc.lowdraglib2.configurator.ui.Configurator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The music of a creature's fight, stage by stage: the first of its stages whose tag the body holds is the one it is in,
 * and every client whose player is on the creature's ground plays that one's ({@code client/BossMusic}). Nothing is sent
 * for it: the tags are what the body's ability system tells everybody anyway, so somebody who comes later hears what the
 * others do, but for a piece played once, which there is no coming in on halfway.
 *
 * <p>Its ground is that of its {@link LairComponent}, and {@link #beyond} blocks more; without one, so many blocks round
 * the body.
 */
public class BattleMusicComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":battle_music";

    private static final int LONG_AGO = 1_000_000;

    /** Those in this client's level; weakly, so that none of them can keep a level that was left. */
    private static final Set<BattleMusicComponent> HERE = Collections.newSetFromMap(new WeakHashMap<>());

    @Configurable(name = "es_examples_cinderfall.battle_music.stages",
            tips = "es_examples_cinderfall.battle_music.stages.tips")
    @ConfigList(configuratorMethod = "stageRow", addDefaultMethod = "newStage")
    private List<MusicStage> stages = new ArrayList<>();

    @Configurable(name = "es_examples_cinderfall.battle_music.beyond",
            tips = "es_examples_cinderfall.battle_music.beyond.tips")
    @ConfigNumber(range = {0, 256}, wheel = 1)
    private float beyond = 16f;

    /** On a client: the stage its body is in, and for how long. */
    @Nullable
    private MusicStage stage;

    private int stageTicks;
    /** Whether the body's state has been told here: one it was in by then began at a time unknown. */
    private boolean told;

    /** Where the music is heard: so far round a place, up and down too. */
    public record Ground(Level level, Vec3 middle, double radius, double height) {

        public boolean holds(Entity body) {
            double x = body.getX() - middle.x;
            double z = body.getZ() - middle.z;
            return body.level() == level && x * x + z * z <= radius * radius
                    && Math.abs(body.getY() - middle.y) <= height;
        }
    }

    @Override
    public String type() {
        return TYPE;
    }

    public void setStages(List<MusicStage> stages) {
        this.stages = new ArrayList<>(stages);
    }

    public List<MusicStage> stages() {
        return List.copyOf(stages);
    }

    public void setBeyond(float beyond) {
        this.beyond = Math.max(0f, beyond);
    }

    @Override
    public void onEnable() {
        listed();
    }

    // on the first enabling there may be no level around it yet
    @Override
    public void onBeginPlay() {
        listed();
    }

    private void listed() {
        if (level() != null && level().isClientSide() && hostEntity() != null) {
            HERE.add(this);
        }
    }

    @Override
    public void onDisable() {
        HERE.remove(this);
    }

    @Override
    public void updateTick(float deltaSeconds) {
        if (!HERE.contains(this) || ground() == null) {
            return;
        }
        stageTicks = Math.min(stageTicks + 1, LONG_AGO);
        MusicStage now = stageNow();
        if (now != stage) {
            stage = now;
            stageTicks = told ? 0 : LONG_AGO;
        }
        told = true;
    }

    /** The stage its body is in; null when none of them is. On a client. */
    @Nullable
    public MusicStage stage() {
        return stage;
    }

    /** How many ticks ago that began; very many when it already was in it as this client was told of the body. */
    public int stageTicks() {
        return stageTicks;
    }

    /** The nearest whose ground {@code listener} is on; null for none. On a client. */
    @Nullable
    public static BattleMusicComponent heardBy(Entity listener) {
        BattleMusicComponent nearest = null;
        double least = Double.MAX_VALUE;
        for (BattleMusicComponent music : HERE) {
            Ground ground = music.level() == listener.level() ? music.ground() : null;
            if (ground != null && ground.holds(listener)) {
                double far = ground.middle.distanceToSqr(listener.position());
                if (far < least) {
                    least = far;
                    nearest = music;
                }
            }
        }
        return nearest;
    }

    /** Null while it is not known: its home is told a moment after its body. */
    @Nullable
    public Ground ground() {
        Entity host = hostEntity();
        if (host == null) {
            return null;
        }
        LairComponent lair = ESEntityRuntime.find(host, LairComponent.class);
        if (lair == null) {
            return new Ground(host.level(), host.position(), beyond, beyond);
        }
        return lair.isSettled()
                ? new Ground(host.level(), lair.centre(), lair.leashRadius() + beyond, lair.height() + beyond)
                : null;
    }

    /** The stage its body is in by its tags this moment, on either side; null when none of them is. */
    @Nullable
    public MusicStage stageNow() {
        AbilitySystemComponent system = AbilitySystems.of(hostEntity());
        for (MusicStage stage : stages) {
            GameplayTag during = stage.during();
            if (during.isNone() || system != null && system.hasTag(during)) {
                return stage;
            }
        }
        return null;
    }

    private Configurator stageRow(Supplier<MusicStage> getter, Consumer<MusicStage> setter) {
        return getter.get().configurator();
    }

    private MusicStage newStage() {
        return new MusicStage();
    }
}
