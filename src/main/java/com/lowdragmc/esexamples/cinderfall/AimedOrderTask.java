package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.util.Subscription;
import com.lowdragmc.entitystudio.runtime.ability.AbilityActivation;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilityTask;
import com.lowdragmc.entitystudio.runtime.ability.ScopedPredictionWindow;
import com.lowdragmc.entitystudio.runtime.ability.TargetDataHandle;
import java.util.function.Consumer;
import org.jetbrains.annotations.Nullable;

/**
 * The one order of a move ({@link AimedOrder}), carried out on both sides: given where the body is steered ({@link
 * #give}), it is carried out there at once, as a prediction, and on the server as it arrives. What it carries out (a
 * montage, a cue) is under the same prediction key on both, so the player's client does not play it twice.
 */
final class AimedOrderTask implements AbilityTask {

    private final AbilityActivation run;
    private final Consumer<AimedOrder> carryOut;

    @Nullable
    private Subscription listening;

    private boolean waitingOnPlayer;
    private boolean over;

    AimedOrderTask(AbilityActivation run, Consumer<AimedOrder> carryOut) {
        this.run = run;
        this.carryOut = carryOut;
    }

    @Override
    public void activate() {
        if (!run.isForRemoteClient()) {
            return;
        }
        AbilitySystemComponent system = run.system();
        listening = system.addTargetDataSetListener(run.spec().handle(), run.activationKey(), this::arrived);
        if (!system.callReplicatedTargetDataDelegatesIfSet(run.spec().handle(), run.activationKey())) {
            waitingOnPlayer = true;
            run.notifyTaskWaitingOnPlayerData();
        }
    }

    private void arrived(TargetDataHandle data, GameplayTag tag) {
        run.system().consumeClientReplicatedTargetData(run.spec().handle(), run.activationKey());
        if (!data.isEmpty() && data.get(0) instanceof AimedOrder order && order.isSound()) {
            carryOut(order);
        }
    }

    /** Where the body is steered: carried out here, and sent to the server. Nothing the second time. */
    void give(AimedOrder order) {
        if (over || !run.system().isLocallyControlled()) {
            return;
        }
        AbilitySystemComponent system = run.system();
        boolean predicting = run.isPredictingClient();
        try (ScopedPredictionWindow ignored = ScopedPredictionWindow.client(system, predicting)) {
            if (predicting) {
                system.sendServerSetReplicatedTargetData(
                        run.spec().handle(),
                        run.activationKey(),
                        TargetDataHandle.of(order),
                        GameplayTag.NONE,
                        system.scopedPredictionKey());
            }
            carryOut(order);
        }
    }

    boolean isOver() {
        return over;
    }

    private void carryOut(AimedOrder order) {
        if (over || !run.shouldBroadcastTaskDelegates()) {
            return;
        }
        over = true;
        waitingOnPlayer = false;
        carryOut.accept(order);
        run.endTask(this);
    }

    @Override
    public void cancel() {
        if (listening != null) {
            listening.close();
            listening = null;
        }
        waitingOnPlayer = false;
        over = true;
    }

    @Override
    public boolean isWaitingOnRemotePlayerData() {
        return waitingOnPlayer;
    }
}
