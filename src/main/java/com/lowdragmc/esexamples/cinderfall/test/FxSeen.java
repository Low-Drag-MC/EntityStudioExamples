package com.lowdragmc.esexamples.cinderfall.test;

import com.lowdragmc.entitystudio.client.fx.LivePhotonFx;
import com.lowdragmc.entitystudio.client.fx.PhotonFxInstance;
import com.lowdragmc.entitystudio.client.fx.PhotonFxPlayerComponent;
import com.lowdragmc.entitystudio.client.fx.PhotonFxSource;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.runtime.combat.PlainBodyCopies;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * The FX that came alive on this client while watched, each once however many frames it lived: the blade's moves' on
 * the wielder's body by the label of the notify that started them, and the gameplay cues' on the wielder and on the
 * body struck by their tag. Client only.
 */
public final class FxSeen {
    private final Map<String, Set<PhotonFxInstance>> moves = new HashMap<>();
    private final Map<String, Set<PhotonFxInstance>> cuesOnWielder = new HashMap<>();
    private final Map<String, Set<PhotonFxInstance>> cuesOnStruck = new HashMap<>();

    public void look(@Nullable Entity wielder, @Nullable Entity struck) {
        for (PhotonFxInstance each : alive(wielder)) {
            if (each.source() instanceof PhotonFxSource.Notify notify) {
                note(moves, notify.label(), each);
            } else if (each.source() instanceof PhotonFxSource.Script cue) {
                note(cuesOnWielder, cue.tag(), each);
            }
        }
        for (PhotonFxInstance each : alive(struck)) {
            if (each.source() instanceof PhotonFxSource.Script cue) {
                note(cuesOnStruck, cue.tag(), each);
            }
        }
    }

    private static void note(Map<String, Set<PhotonFxInstance>> seen, String name, PhotonFxInstance each) {
        seen.computeIfAbsent(name, any -> Collections.newSetFromMap(new IdentityHashMap<>())).add(each);
    }

    private static int count(Map<String, Set<PhotonFxInstance>> seen, String name) {
        Set<PhotonFxInstance> named = seen.get(name);
        return named == null ? 0 : named.size();
    }

    /** How many FX a notify labelled {@code label} started on the body are playing now. */
    public static int aliveNow(@Nullable Entity body, String label) {
        int count = 0;
        for (PhotonFxInstance each : alive(body)) {
            if (each.isAlive() && each.source() instanceof PhotonFxSource.Notify notify && notify.label().equals(label)) {
                count++;
            }
        }
        return count;
    }

    /** How many FX players on the body's {@code mount} are playing {@code fx} now. */
    public static int playingOn(@Nullable Entity body, String mount, String fx) {
        int count = 0;
        for (PhotonFxInstance each : alive(body, mount)) {
            if (each.isAlive()
                    && each.source() instanceof PhotonFxSource.Component made
                    && made.component() instanceof PhotonFxPlayerComponent player
                    && fx.equals(player.fx())) {
                count++;
            }
        }
        return count;
    }

    private static List<PhotonFxInstance> alive(@Nullable Entity body) {
        return alive(body, ESMount.BODY);
    }

    private static List<PhotonFxInstance> alive(@Nullable Entity body, String mount) {
        PrefabInstance tree = body == null ? null : ESEntityRuntime.instance(body, mount);
        if (tree == null && body != null) {
            // one of Minecraft's own mobs: its cues play around a tree kept for it
            ESObject stage = PlainBodyCopies.stageOf(body);
            tree = stage == null ? null : stage.tree();
        }
        LivePhotonFx live = tree == null ? null : LivePhotonFx.existing(tree);
        return live == null ? List.of() : live.all();
    }

    /** Whether no gameplay cue's FX plays on the body any more. */
    public static boolean noCues(@Nullable Entity body) {
        return alive(body).stream().noneMatch(each -> each.isAlive() && each.source() instanceof PhotonFxSource.Script);
    }

    public int count(String label) {
        return count(moves, label);
    }

    public int onWielder(GameplayTag cue) {
        return count(cuesOnWielder, cue.name());
    }

    public int onStruck(GameplayTag cue) {
        return count(cuesOnStruck, cue.name());
    }

    @Override
    public String toString() {
        return counts(moves) + ", cues on the wielder " + counts(cuesOnWielder) + ", on the body struck "
                + counts(cuesOnStruck);
    }

    private static List<String> counts(Map<String, Set<PhotonFxInstance>> seen) {
        List<String> parts = new ArrayList<>();
        seen.forEach((name, all) -> parts.add(name + "×" + all.size()));
        Collections.sort(parts);
        return parts;
    }
}
