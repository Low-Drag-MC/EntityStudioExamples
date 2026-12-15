package com.lowdragmc.esexamples.vehicle.riding;

import com.lowdragmc.entitystudio.core.script.ScriptCallable;
import com.lowdragmc.entitystudio.core.script.ScriptClass;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESObjectRef;
import com.lowdragmc.entitystudio.runtime.prefab.WorldUIComponent;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigList;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigSetter;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Where somebody stands to get into a body with seats, a car's door: its object is the place, facing the body. It
 * leads to its seats in the order they are taken — a car's left door to the driver's seat, then to the one behind.
 *
 * <p>A player's key ({@link DriverComponent}) gets in by the entry they stand at: the nearest with them in its reach
 * and a seat free, while the body goes no faster than {@link #maxBodySpeed}. The prompt, what the key would do there,
 * is shown on that player's machine and nobody else's.
 *
 * <p>A body with entries is got into only at one of them. One with seats and no entry is got into from anywhere in
 * the key's reach.
 */
@ScriptClass(category = "es_riding")
public class SeatEntryComponent extends ESComponent {

    public static final String TYPE = "es_examples_vehicle:seat_entry";

    /** The prompt's label this writes the seat's {@linkplain SeatComponent#promptText prompt text} into, by id. */
    public static final String PROMPT_TEXT = "seat_prompt";

    @Configurable(name = "es_examples_vehicle.seat_entry.seats", tips = "es_examples_vehicle.seat_entry.seats.tips")
    @ConfigList
    private List<ESObjectRef> seats = new ArrayList<>();

    /** How near a rider's feet must be to the entry, across the ground, blocks. */
    @Configurable(name = "es_examples_vehicle.seat_entry.reach", tips = "es_examples_vehicle.seat_entry.reach.tips")
    @ConfigNumber(range = {0f, 8f})
    public float reach = 2f;

    /** The fastest the body may be going for anybody to get in, blocks a second. */
    @Configurable(name = "es_examples_vehicle.seat_entry.max_body_speed", tips = "es_examples_vehicle.seat_entry.max_body_speed.tips")
    @ConfigNumber(range = {0f, 60f})
    public float maxBodySpeed = 4.3f;

    /** An object of the same prefab shown to a player who would get in here, holding a World UI. */
    @Configurable(name = "es_examples_vehicle.seat_entry.prompt", tips = "es_examples_vehicle.seat_entry.prompt.tips")
    private ESObjectRef prompt = new ESObjectRef();

    /** On a client, the seat the prompt is shown for, or null while it is down. */
    @Nullable
    private transient SeatComponent prompted;

    @Override
    public String type() {
        return TYPE;
    }

    // ---- the seats

    /** The running seats it leads to, in order. */
    public List<SeatComponent> seats() {
        ESObject self = owner();
        List<SeatComponent> found = new ArrayList<>(seats.size());
        if (self == null) {
            return found;
        }
        for (ESObjectRef ref : seats) {
            ESObject object = ref.resolve(self.root());
            SeatComponent seat = object == null ? null : object.getComponent(SeatComponent.class);
            if (seat != null && seat.isActive()) {
                found.add(seat);
            }
        }
        return found;
    }

    /** The first of its seats nobody sits in, or nothing when they are all taken. */
    @Nullable
    @ScriptCallable(pure = true)
    public SeatComponent getFreeSeat() {
        for (SeatComponent seat : seats()) {
            if (seat.isFree()) {
                return seat;
            }
        }
        return null;
    }

    public List<ESObjectRef> seatRefs() {
        return seats;
    }

    @ConfigSetter(field = "seats")
    public void setSeatRefs(@Nullable List<ESObjectRef> refs) {
        seats = refs == null ? new ArrayList<>() : new ArrayList<>(refs);
    }

    /** Where a rider stands to get in, as of the last tick. */
    @Nullable
    public Vec3 position() {
        ESObject self = owner();
        return self == null ? null : self.levelPosition();
    }

    // ---- the prompt, on a client

    @Nullable
    public ESObject promptObject() {
        ESObject self = owner();
        return self == null ? null : prompt.resolve(self.root());
    }

    public ESObjectRef prompt() {
        return prompt;
    }

    @ConfigSetter(field = "prompt")
    public void setPrompt(@Nullable ESObjectRef ref) {
        prompt = ref == null ? new ESObjectRef() : ref;
    }

    /**
     * Shows the prompt saying what getting into {@code seat} is, or takes it down for null. On the client of the
     * player who would get in; told again every tick, so a prompt the server's word switched off comes back.
     */
    public void showPrompt(@Nullable SeatComponent seat) {
        prompted = seat;
        ESObject shown = promptObject();
        if (shown == null) {
            return;
        }
        shown.setEnabled(seat != null);
        if (seat == null) {
            return;
        }
        // the template is built on its first draw: until then there is nothing to write into, and the next tick tries
        WorldUIComponent ui = shown.getComponent(WorldUIComponent.class);
        ModularUI widget = ui == null ? null : ui.userWidget();
        if (widget != null && widget.getElementById(PROMPT_TEXT) instanceof Label label) {
            Component text = seat.promptText();
            if (!text.equals(label.getValue())) {
                label.setValue(text);
            }
        }
    }

    /** On a client, the seat the prompt is up for, or nothing while it is down. */
    @Nullable
    @ScriptCallable(pure = true)
    public SeatComponent getPromptedSeat() {
        return prompted;
    }

    @Override
    public void onDisable() {
        if (prompted != null) {
            showPrompt(null);
        }
    }
}
