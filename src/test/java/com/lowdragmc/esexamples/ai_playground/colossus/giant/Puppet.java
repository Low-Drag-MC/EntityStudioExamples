package com.lowdragmc.esexamples.ai_playground.colossus.giant;

import com.lowdragmc.esexamples.ai_playground.colossus.body.Body;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Rig;

/** A giant that keeps its rest pose in every clip and only goes and turns as the table says. */
final class Puppet {

    final Body body = Body.shipped();
    final Rig rig = Rig.of(body);
    final Timeline timeline = new Timeline();
    final Poser poser = new Poser(rig, body, this::take, timeline);
    final Blows blows = new Blows(body, poser);
    final Aim aim = new Aim(body, rig, this::take, "stomp", "slam", "swat");
    private int id;

    Puppet() {
        timeline.add(Act.of("sleep", 0));
    }

    private Take take(String clip, int frame) {
        Take take = new Take(rig.size());
        for (int i = 0; i < rig.size(); i++) {
            int parent = rig.parent(i);
            take.at[i].set(parent < 0 ? rig.at(i) : new org.joml.Vector3f(rig.at(i)).sub(rig.at(parent)));
            take.turn[i].set(rig.turn(i));
        }
        Body.Clip info = body.clip(clip);
        float gone = frame / (float) info.ticks();
        take.at[0].z -= info.moments().getOrDefault("travel", 0f) * gone;
        take.turn[0].premul(new org.joml.Quaternionf().rotationY((float) Math.toRadians(info.moments().getOrDefault("turn", 0f)) * gone));
        return take;
    }

    Act perform(Act act) {
        Poser.Place place = poser.place(act.start());
        Act next = act.numbered(++id, place.x(), place.z(), place.yaw());
        timeline.add(next);
        return next;
    }
}
