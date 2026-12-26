package com.lowdragmc.esexamples.ai_playground.shop;

import java.util.Arrays;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * Something the keeper has said.
 *
 * @param to the number of the entity it is said to, or -1
 * @param args numbers, or {@code @} and a good's id
 * @param count counts what it says
 */
public record Speech(Line line, int way, int to, List<String> args, int count) {

    static String save(@Nullable Speech speech) {
        return speech == null ? "" : speech.count + "|" + speech.line.name() + "|" + speech.way + "|" + speech.to
                + (speech.args.isEmpty() ? "" : "|" + String.join("|", speech.args));
    }

    @Nullable
    static Speech load(String text) {
        if (text.isEmpty()) {
            return null;
        }
        String[] parts = text.split("\\|");
        return new Speech(
                Line.valueOf(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]),
                List.copyOf(Arrays.asList(parts).subList(4, parts.length)), Integer.parseInt(parts[0]));
    }
}
