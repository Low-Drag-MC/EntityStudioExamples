package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.core.montage.MontageInstance;
import com.lowdragmc.entitystudio.core.montage.MontagePlayer;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.player.PlayerSkinComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimLayerOverlayComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESObjectRef;
import com.lowdragmc.entitystudio.runtime.prefab.FirstPersonRender;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.script.MontagePlays;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigList;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Has what is drawn under this object, a weapon, and the arms of the body it is worn by seen by whoever looks out of
 * that body: in the level, where they are, their pose being made for it ({@link FirstPersonUpdate}). The rest of the
 * body is not seen. Neither is any of it on something whose own hold the wearer's hands, a wheel or reins; there the
 * weapon's stance gives up the body's layers too, on every client: what holds the hands may need the same one. Nor
 * while a screen shows the body from without, which is posed for that then.
 *
 * <p>On the wearer's own machine it plays {@link #hands} beside the body's montages.
 */
public class FirstPersonHoldComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":first_person_hold";

    /** What one of {@link #hands} is called, after the name of the body's montage it goes with. */
    public static final String HANDS = "_fp";

    /**
     * An effect is as large however small what it is on is drawn: under the first of its size it is left out, until the
     * second.
     */
    private static final float NO_ROOM = 0.62f;

    private static final float ROOM = 0.72f;
    /** Seconds there has to be room before it is back: a swing past a wall has it for a moment only. */
    private static final float ROOM_FOR = 0.25f;

    @Configurable(name = "es_examples_cinderfall.first_person_hold.ends",
            tips = "es_examples_cinderfall.first_person_hold.ends.tips")
    @ConfigList(canReorder = false)
    private List<ESObjectRef> ends = new ArrayList<>();

    /**
     * None of them on the server: the poses blows are cut from are laid of every montage a body plays there, and these
     * have the arms elsewhere.
     */
    @Configurable(name = "es_examples_cinderfall.first_person_hold.hands",
            tips = "es_examples_cinderfall.first_person_hold.hands.tips")
    @ConfigList(canReorder = false)
    @ESAssetRef(ESAssetKinds.MONTAGE_ID)
    private List<AssetRef> hands = new ArrayList<>();

    /** A montage the body plays, and the play of the hands' that goes with it. */
    private record Beside(MontageInstance body, int hands) {}

    @Nullable
    private transient PlayerSkinComponent body;

    @Nullable
    private transient AnimationBlueprintComponent animation;

    private final transient List<Beside> beside = new ArrayList<>();
    /** Of each of the body's montages that has one, the hands'. */
    private final transient Map<String, String> handsOf = new HashMap<>();

    private final transient List<MeshRendererBase> arms = new ArrayList<>();
    /** Those of {@link #arms} this has shown. */
    private final transient List<MeshRendererBase> shown = new ArrayList<>();
    /** The weapon's stance, while this has it switched off. */
    private final transient List<AnimLayerOverlayComponent> stance = new ArrayList<>();

    private transient boolean stands = true;
    private transient boolean held;
    private transient boolean effects;
    private transient float room = 1f;
    private transient float roomFor;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public void updateFrame(float deltaSeconds) {
        if (!(hostEntity() instanceof LivingEntity host) || !host.level().isClientSide()) {
            return;
        }
        PlayerSkinComponent worn = ESEntityRuntime.findCached(host, PlayerSkinComponent.class);
        if (worn != body) {
            hideArms();
            beside.clear();
            body = worn;
            animation = worn == null ? null : MontagePlays.blueprintOf(worn.owner().root());
            arms.clear();
            armsOf(worn, arms);
            handsOf.clear();
            hands.forEach(each -> handsOf.put(each.ref().replace(HANDS + ".", "."), each.ref()));
        }
        boolean holds = FirstPersonUpdate.holds(host);
        if (holds != stands) {
            stands(holds);
        }
        boolean seen = holds && !FirstPersonView.isDoll(host);
        if (seen != held) {
            held = seen;
            showWeapon(seen);
        }
        roomFor = room > ROOM ? roomFor + deltaSeconds : 0f;
        boolean glows = seen && (effects ? room > NO_ROOM : roomFor > ROOM_FOR);
        if (glows != effects) {
            effects = glows;
            FirstPersonView.showEffects(owner(), glows);
        }
        // in third person too, for the view to come back to wherever in a move the hands are
        if (holds && (host instanceof Player player && player.isLocalPlayer() || FirstPersonView.isOutOf(host))) {
            playHands();
        } else {
            stopHands();
        }
        if (!seen) {
            hideArms();
            return;
        }
        // every frame: something else that shows them, a seat with a wheel, hides them again as it is done
        for (MeshRendererBase arm : arms) {
            if (arm.firstPersonRender() == FirstPersonRender.HIDE) {
                arm.perspectiveSettings().firstPerson = FirstPersonRender.WORLD;
                if (!shown.contains(arm)) {
                    shown.add(arm);
                }
            }
        }
    }

    @Override
    public void onDisable() {
        hideArms();
        if (held) {
            showWeapon(false);
        }
        if (effects && owner() != null) {
            FirstPersonView.showEffects(owner(), false);
        }
        if (!stands) {
            stands(true);
        }
        stopHands();
        held = effects = false;
        room = 1f;
        roomFor = 0f;
        body = null;
        animation = null;
        arms.clear();
    }

    public FirstPersonHoldComponent setEnds(ESObject... ends) {
        this.ends = new ArrayList<>(Stream.of(ends).map(ESObjectRef::new).toList());
        return this;
    }

    public FirstPersonHoldComponent setHands(List<String> montages) {
        hands = new ArrayList<>(montages.stream().map(AssetRef::of).toList());
        return this;
    }

    /** What of the weapon reaches furthest: kept out of the walls. */
    List<ESObject> ends() {
        List<ESObject> found = new ArrayList<>(ends.size());
        for (ESObjectRef each : ends) {
            ESObject end = each.resolve(owner().root());
            if (end != null) {
                found.add(end);
            }
        }
        return found;
    }

    /** How much of its size it has room for before its wearer's eyes, of 1. */
    void setRoom(float room) {
        this.room = room;
    }

    /** Beside each montage of the body's that has one the hands', from wherever in it the body is, until it is stopped. */
    private void playHands() {
        if (animation == null) {
            return;
        }
        MontagePlayer player = animation.montages();
        // what is played here is added at the end
        for (int i = 0, plays = player.instances().size(); i < plays; i++) {
            MontageInstance each = player.instances().get(i);
            String ref = each.isActive() ? handsOf.get(each.assetRef()) : null;
            if (ref == null || beside.stream().anyMatch(known -> known.body() == each)) {
                continue;
            }
            Montage montage = owner().tree().assets().get(ESAssetKinds.MONTAGE, ref);
            int played = montage == null ? -1 : player.play(montage, ref, each.playRate(), each.position(), true);
            if (played > 0) {
                player.setAside(played);
                player.syncFollow(montage, ref, player, each.montage(), each.assetRef());
            }
            beside.add(new Beside(each, played));
        }
        beside.removeIf(each -> {
            if (each.body().isActive()) {
                return false;
            }
            player.stopInstance(each.hands(), each.body().blendTime());
            return true;
        });
    }

    private void stopHands() {
        for (Beside each : beside) {
            MontagePlayer player = animation.montages();
            MontageInstance played = player.instance(each.hands());
            if (played != null) {
                // first: what goes on being told where its body's is can be started again by it
                player.syncStopFollowing(played.montage(), played.assetRef());
                player.stopInstance(each.hands(), -1f);
            }
        }
        beside.clear();
    }

    private void stands(boolean on) {
        stands = on;
        if (!on && owner() != null) {
            owner().root().getComponentsInChildren(AnimLayerOverlayComponent.class, stance);
            stance.removeIf(each -> !each.isEnabled());
        }
        stance.forEach(each -> each.setEnabled(on));
        if (on) {
            stance.clear();
        }
    }

    private void showWeapon(boolean on) {
        ESObject self = owner();
        if (self == null) {
            return;
        }
        for (MeshRendererBase each : self.getComponentsInChildren(MeshRendererBase.class, new ArrayList<>())) {
            each.perspectiveSettings().firstPerson = on ? FirstPersonRender.WORLD : FirstPersonRender.HIDE;
        }
    }

    private void hideArms() {
        for (MeshRendererBase arm : shown) {
            arm.perspectiveSettings().firstPerson = FirstPersonRender.HIDE;
        }
        shown.clear();
    }

    private static void armsOf(@Nullable PlayerSkinComponent body, List<MeshRendererBase> dest) {
        ESObject on = body == null ? null : body.owner();
        if (on == null) {
            return;
        }
        for (List<ESObjectRef> each : List.of(body.wideArms(), body.slimArms())) {
            for (ESObjectRef ref : each) {
                ESObject object = ref.resolve(on.root());
                MeshRendererBase arm = object == null ? null : object.getComponent(MeshRendererBase.class);
                if (arm != null) {
                    dest.add(arm);
                }
            }
        }
    }
}
