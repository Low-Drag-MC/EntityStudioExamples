package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.fx.FxHandle;
import com.lowdragmc.entitystudio.runtime.input.ActionSource;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.gravity.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Cue;
import com.lowdragmc.esexamples.ai_playground.gravity.FoeComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.GeneralComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Keys;
import com.lowdragmc.esexamples.ai_playground.gravity.KitComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.LooseComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Mark;
import com.lowdragmc.esexamples.ai_playground.gravity.Parts;
import com.lowdragmc.esexamples.ai_playground.gravity.Shown;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Match;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Reach;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Weapon;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** A player's guns as they are seen, by themselves and by others; and for the player of this machine, what they do. */
final class KitLook implements Shown {

    /** The gold thread is drawn as so many straight lines. */
    private static final int THREAD = 12;

    private final KitComponent kit;
    private final Notices notices = new Notices();
    @Nullable
    private Side aimed;
    private final Hands hands;
    private final Grip grip;
    private final Eyes eyes;
    private final Gun[] seen;
    private final Gun[] held;
    private final Map<String, Boolean> before = new HashMap<>();
    private final float[] wait = new float[Weapon.values().length];
    private final List<PrefabInstance> thread = new ArrayList<>();
    @Nullable
    private ArenaLook room;
    @Nullable
    private FxHandle hum;
    @Nullable
    private Loop humming;
    private Weapon inHand = Weapon.PULSE;
    private float time;
    private float health = KitComponent.HEALTH;
    private boolean greeted;

    /** One of the guns, and what of it moves. */
    private static final class Gun {
        final Weapon weapon;
        final ESObject object;
        final List<MeshRendererBase> glows;
        @Nullable
        final ESObject drum;
        @Nullable
        final ESObject wound;
        final List<ESObject> sticks = new ArrayList<>();
        float turned;
        float wanted;
        float open = 7f;

        Gun(Weapon weapon, ESObject guns) {
            this.weapon = weapon;
            object = guns.findByName(weapon.name().toLowerCase());
            glows = Colours.glows(object);
            drum = object.findByName(Parts.DRUM);
            wound = object.findByName(Parts.WOUND);
            for (String side : new String[] {"l", "r"}) {
                ESObject stick = object.findByName(Parts.STICK + side);
                if (stick != null) {
                    sticks.add(stick);
                }
            }
        }

        void show(boolean shown, float ready, boolean holds, float seconds) {
            if (object.isVisible() != shown) {
                object.setVisible(shown);
            }
            if (!shown) {
                return;
            }
            Colours.paint(glows, Colours.of(weapon), 0.12f + 0.85f * ready * ready + (holds ? 0.8f : 0f));
            if (drum != null) {
                // the next orb comes round as the gun gets ready
                turned += (wanted - turned) * Math.min(1f, seconds * 9f);
                drum.transform().localRotation(new Quaternionf().rotationZ((float) Math.toRadians(turned)));
            }
            if (wound != null) {
                wanted += seconds * (holds ? 540f : 0f);
                turned += (wanted - turned) * Math.min(1f, seconds * 8f);
                wound.transform().localRotation(new Quaternionf().rotationX((float) Math.toRadians(turned)));
                float to = holds ? 2.2f : 7f + 5f * (1f - ready);
                open += (to - open) * Math.min(1f, seconds * 16f);
                for (int i = 0; i < sticks.size(); i++) {
                    float side = i == 0 ? -1f : 1f;
                    sticks.get(i).transform().localRotation(new Quaternionf().rotationY((float) Math.toRadians(-open * side)));
                }
            }
        }

        void shot() {
            wanted += weapon == Weapon.ORB ? 60f : 240f;
        }
    }

    KitLook(KitComponent kit) {
        this.kit = kit;
        ESObject root = kit.owner().root();
        ESObject view = kit.view.resolve(root);
        hands = new Hands(kit, view);
        eyes = new Eyes(hands::holdBefore);
        seen = guns(view);
        ESObject inHand = kit.held.resolve(root);
        held = guns(inHand);
        grip = new Grip(kit, inHand);
        if (isMine()) {
            eyes.open();
        }
    }

    private static Gun[] guns(ESObject on) {
        Weapon[] weapons = Weapon.values();
        Gun[] guns = new Gun[weapons.length];
        for (Weapon weapon : weapons) {
            guns[weapon.ordinal()] = new Gun(weapon, on);
        }
        return guns;
    }

    private boolean isMine() {
        return kit.hostEntity() == Minecraft.getInstance().player;
    }

    Notices notices() {
        return notices;
    }

    Eyes eyes() {
        return eyes;
    }

    KitComponent kit() {
        return kit;
    }

    @Nullable
    ArenaLook room() {
        return room;
    }

    /** The side whose panel the crosshair is on, null beside all of them. */
    @Nullable
    Side aimed() {
        return aimed;
    }

    /** How far the room is on the way to answering another panel, from 0 to 1. */
    float charge() {
        return room == null ? 1f : room.charge();
    }

    private void aim() {
        aimed = null;
        if (room != null && Eyes.isFirstPerson()) {
            Vector3d eye = room.arena.toRoom(eyes.at());
            Vector3f way = eyes.way();
            double far = Room.trace(eye, way, Weapon.PULSE_RANGE);
            Room.Panel panel = Room.panelAt(new Vector3d(way).mul(far).add(eye));
            aimed = panel == null ? null : panel.side();
        }
    }

    /** The gun in the player's hands: their own word goes before the server's. */
    Weapon inHand() {
        return isMine() ? inHand : kit.weapon();
    }

    /** From 0, just shot, to 1, ready. */
    float ready(Weapon weapon) {
        return isMine() ? 1f - Math.clamp(wait[weapon.ordinal()] * 20f / weapon.interval(), 0f, 1f) : 1f;
    }

    @Override
    public void tick() {
        ArenaComponent arena = kit.arena();
        ArenaLook now = arena != null && arena.shown() instanceof ArenaLook look ? look : null;
        if (now != null && now != room) {
            now.board.show(kit.owner().root());
        }
        room = now;
        if (!isMine()) {
            return;
        }
        if (room != null && !greeted) {
            greeted = true;
            if (arena.phase() == Match.Phase.READY && arena.wave() <= 1) {
                notices.take(Cue.READY, -1, 1);
            }
        }
        notices.tick();
        aim();
        hands.tick();
        if (kit.isUp() && kit.health() > health + 0.5f) {
            Effects.tell("heal", 0.6f);
            notices.healed();
        }
        health = kit.health();
        // the guns are the first slots of the hotbar, and the wheel goes round them
        var inventory = Minecraft.getInstance().player.getInventory();
        int guns = Weapon.values().length;
        if (inventory.selected >= guns) {
            inventory.selected = inHand == Weapon.PULSE ? guns - 1 : 0;
        }
        Weapon chosen = Weapon.at(inventory.selected);
        if (chosen != inHand) {
            inHand = chosen;
            hands.draw();
            kit.askToTake(chosen);
            Effects.tell("draw_" + chosen.name().toLowerCase(), 0.6f);
        }
    }

    @Override
    public void frame(float seconds) {
        seconds = Math.min(seconds, 0.1f);
        time += seconds;
        for (int i = 0; i < wait.length; i++) {
            boolean waited = wait[i] > 0f;
            wait[i] = Math.max(0f, wait[i] - seconds);
            if (waited && wait[i] == 0f && i == Weapon.ORB.ordinal() && inHand == Weapon.ORB && isMine()) {
                Effects.tell("orb_ready", 0.45f);
            }
        }
        show(seen, seconds);
        show(held, seconds);
        if (!isMine() || !Eyes.isFirstPerson()) {
            grip.frame(seconds);
        }
        showThread();
        if (room != null) {
            shade();
        }
        if (!isMine()) {
            return;
        }
        hands.frame(seconds);
        if (Minecraft.getInstance().screen != null) {
            before.clear();
            return;
        }
        boolean pressed = pressed(Keys.FIRE);
        if (kit.isUp() && wait[inHand.ordinal()] <= 0f && (pressed || held(Keys.FIRE) && inHand != Weapon.TETHER)) {
            shoot();
        }
        if (pressed(Keys.DROP)) {
            kit.askToDrop();
        }
        if (pressed(Keys.AGAIN)) {
            kit.askForAnother();
        }
        if (pressed(Keys.LEAVE)) {
            kit.askToLeave();
        }
    }

    private void show(Gun[] guns, float seconds) {
        for (Gun gun : guns) {
            gun.show(gun.weapon == inHand() && kit.isUp(), ready(gun.weapon), kit.holding() != null, seconds);
        }
    }

    private static boolean held(String action) {
        return ActionSource.Holder.get().state(action).value().x() != 0f;
    }

    private boolean pressed(String action) {
        boolean now = held(action);
        return !Boolean.TRUE.equals(before.put(action, now)) && now;
    }

    private void shoot() {
        ArenaComponent arena = kit.arena();
        if (arena == null || room == null) {
            return;
        }
        wait[inHand.ordinal()] = inHand.interval() / 20f;
        hands.kick(inHand);
        seen[inHand.ordinal()].shot();
        held[inHand.ordinal()].shot();
        grip.kick(inHand);
        // what the crosshair is on, as it is drawn: while the view comes over that is not where the player's angles say
        boolean own = Eyes.isFirstPerson();
        Vec3 look = kit.hostEntity().getViewVector(1f);
        Vector3d from = own ? eyes.at() : Mark.over(kit.hostEntity(), KitComponent.EYES);
        Vector3f way = own ? eyes.way() : new Vector3f((float) look.x, (float) look.y, (float) look.z);
        boolean takes = inHand == Weapon.TETHER;
        Mark.Hit hit = Mark.trace(
                arena,
                from,
                way,
                takes ? Weapon.TETHER_RANGE : Weapon.PULSE_RANGE,
                takes ? 0.4f : Weapon.PULSE_RADIUS,
                mark -> !takes || !(mark instanceof FoeComponent));
        kit.askToShoot(inHand, from, way, hit.mark() == null ? null : hit.mark().hostEntity());
        if (inHand == Weapon.PULSE) {
            room.show().pulse(muzzle(), hit.at(), true);
            if (hit.mark() instanceof FoeComponent foe) {
                notices.hit(false);
                if (!(foe instanceof GeneralComponent)) {
                    Effects.tell("hit", 0.5f);
                }
                if (foe.shown() instanceof FoeLook shown) {
                    shown.rocked(way, 2.6f);
                }
            }
        } else if (takes && kit.holding() == null && hit.mark() == null) {
            Effects.tell("tether_miss", 0.6f);
        }
    }

    /** Where the gun in the view ends. */
    Vector3d muzzle() {
        return isMine() && Eyes.isFirstPerson() ? hands.muzzle(eyes, inHand) : grip.muzzle(inHand());
    }

    /** They have shot, as their server says: of the player of this machine that was seen before. */
    void shot(Weapon weapon) {
        if (!isMine()) {
            grip.kick(weapon);
            held[weapon.ordinal()].shot();
        }
    }

    void hurt(Vector3d from, float damage) {
        Vector3f way = eyes.turned().conjugate().transform(Reach.way(eyes.at(), from));
        notices.hurt(damage, (float) Math.toDegrees(Math.atan2(way.x, -way.z)));
        Effects.shake(eyes.at(), Math.min(1.2f, damage / 16f));
        // the last of it is said by the cue for all
        Effects.tell(kit.health() - damage <= 0f ? "down" : "hurt", 0.8f);
        if (room != null) {
            room.lights.flash(room.arena.toRoom(eyes.at()), Colours.HARM, 5f, 1.5f, 0.2f);
        }
    }

    /** What the others see of the player's shadow, and what they themselves do of theirs. */
    private void shade() {
        Vec3 at = kit.hostEntity().getPosition(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        Vector3f up = Eyes.up(kit.hostEntity());
        for (float high : new float[] {0.3f, 1f}) {
            room.body(new Vector3d(at.x + high * up.x, at.y + high * up.y, at.z + high * up.z), 0.32f);
        }
    }

    /** The thread between the sticks and what they hold: it winds about its own line, tight in the middle of nothing. */
    private void showThread() {
        Entity holding = kit.holding();
        if (holding == null || room == null) {
            letGo();
            return;
        }
        if (thread.isEmpty()) {
            for (int i = 0; i < THREAD; i++) {
                PrefabInstance piece = LocalPrefabs.spawn(kit.level(), Parts.THREAD, kit.hostEntity().position(), new Quaternionf(), null);
                if (piece == null) {
                    return;
                }
                room.board.show(piece.root());
                Colours.paint(Colours.glows(piece.root()), Colours.TETHER, 1f);
                thread.add(piece);
            }
            LooseComponent loose = ESEntityRuntime.find(holding, LooseComponent.class);
            hum = loose == null ? null : Effects.on(loose.owner().root(), "held", 1f);
            humming = new Loop("tether_loop", holding, 0.7f);
            Minecraft.getInstance().getSoundManager().play(humming);
        }
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        Vector3d from = muzzle();
        Vec3 to = holding.getPosition(partial);
        Vector3f way = new Vector3f((float) (to.x - from.x), (float) (to.y - from.y), (float) (to.z - from.z));
        Vector3f across = new Vector3f(way).cross(Eyes.up(kit.hostEntity()));
        if (across.lengthSquared() < 1e-6f) {
            across.set(1f, 0f, 0f);
        }
        across.normalize();
        Vector3f other = new Vector3f(way).cross(across).normalize();
        Vector3f last = new Vector3f();
        for (int i = 0; i < THREAD; i++) {
            float along = (i + 1f) / THREAD;
            float wide = 0.055f * (float) Math.sin(Math.PI * along);
            float angle = along * 14f - time * 16f;
            Vector3f next = new Vector3f(way).mul(along)
                    .fma(wide * (float) Math.cos(angle), across)
                    .fma(wide * (float) Math.sin(angle), other);
            Vector3f piece = new Vector3f(next).sub(last);
            thread.get(i).place(new Vec3(from.x + last.x, from.y + last.y, from.z + last.z), Show.facing(piece));
            thread.get(i).root().transform().localScale(new Vector3f(0.014f, 0.014f, piece.length()));
            last = next;
        }
        room.lights.shine(room.arena.toRoom(new Vector3d(to.x, to.y, to.z)), Colours.TETHER, 5f, 1.1f + 0.2f * (float) Math.sin(time * 31f));
    }

    private void letGo() {
        thread.forEach(LocalPrefabs::destroy);
        thread.clear();
        if (hum != null) {
            hum.stop(false);
            hum = null;
        }
        if (humming != null) {
            humming.end();
            humming = null;
        }
    }

    @Override
    public void close() {
        eyes.close();
        letGo();
    }
}
