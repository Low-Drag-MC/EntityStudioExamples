package com.lowdragmc.esexamples.cinderfall.test;

import com.lowdragmc.entitystudio.client.fx.LivePhotonFx;
import com.lowdragmc.entitystudio.client.fx.PhotonFxInstance;
import com.lowdragmc.entitystudio.client.fx.PhotonFxPlayerComponent;
import com.lowdragmc.entitystudio.client.fx.PhotonFxSource;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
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
 * the wielder's body by the label of the notify that started them, and the gameplay cues' on the wielder (a blow's is
 * the wielder's, shown where the blade met the body) and, for the log, on the body struck. Client only.
 */
public final class FxSeen {
    private final Map<String, Set<PhotonFxInstance>> moves = new HashMap<>();
    private final Set<PhotonFxInstance> cuesOnWielder = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<PhotonFxInstance> cuesOnStruck = Collections.newSetFromMap(new IdentityHashMap<>());

    public void look(@Nullable Entity wielder, @Nullable Entity struck) {
        for (PhotonFxInstance each : alive(wielder)) {
            if (each.source() instanceof PhotonFxSource.Notify notify) {
                moves.computeIfAbsent(notify.label(), label -> Collections.newSetFromMap(new IdentityHashMap<>()))
                        .add(each);
            } else if (each.source() instanceof PhotonFxSource.Script) {
                cuesOnWielder.add(each);
            }
        }
        for (PhotonFxInstance each : alive(struck)) {
            if (each.source() instanceof PhotonFxSource.Script) {
                cuesOnStruck.add(each);
            }
        }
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
        LivePhotonFx live = tree == null ? null : LivePhotonFx.existing(tree);
        return live == null ? List.of() : live.all();
    }

    public int count(String label) {
        Set<PhotonFxInstance> seen = moves.get(label);
        return seen == null ? 0 : seen.size();
    }

    public int cuesOnWielder() {
        return cuesOnWielder.size();
    }

    @Override
    public String toString() {
        List<String> parts = new ArrayList<>();
        moves.forEach((label, seen) -> parts.add(label + "×" + seen.size()));
        Collections.sort(parts);
        return parts + ", cues on the wielder " + cuesOnWielder.size() + ", on the body struck " + cuesOnStruck.size();
    }
}
