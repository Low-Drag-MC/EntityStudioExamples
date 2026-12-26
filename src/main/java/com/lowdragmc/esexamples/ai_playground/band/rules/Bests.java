package com.lowdragmc.esexamples.ai_playground.band.rules;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The most points of each player for each song and level: {@code <player>/<song>/<level>}. There is room for about a
 * thousand; after that what has not been played for the longest time is forgotten.
 */
public final class Bests {

    /** How long a text in a save can be, in bytes: of a longer one nothing is saved. All that is written here is ASCII. */
    static final int ROOM = 65_535;

    /** What was played last is the last. */
    private final Map<String, Integer> points = new LinkedHashMap<>();

    /** The most points for {@code key}, or 0. */
    public int of(String key) {
        return points.getOrDefault(key, 0);
    }

    /** {@code key} was played for {@code now} points: what was better before stays. */
    public void add(String key, int now) {
        int most = Math.max(of(key), now);
        points.remove(key);
        points.put(key, most);
        while (save().length() > ROOM) {
            points.remove(points.keySet().iterator().next());
        }
    }

    public String save() {
        return String.join(";", points.entrySet().stream().map(each -> each.getKey() + "=" + each.getValue()).toList());
    }

    public void load(String text) {
        points.clear();
        for (String each : text.split(";")) {
            int at = each.indexOf('=');
            if (at > 0) {
                points.put(each.substring(0, at), Integer.parseInt(each.substring(at + 1)));
            }
        }
    }
}
