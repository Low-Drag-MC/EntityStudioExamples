package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import java.util.List;

/** What a side is told to do, by a player or by the computer: there is no other way to change anything. */
public sealed interface Order {

    /** To a place, not minding anybody. */
    record Move(List<Integer> units, float x, float z) implements Order {}

    /** To a place, fighting whoever is met. */
    record Advance(List<Integer> units, float x, float z) implements Order {}

    record Attack(List<Integer> units, int target) implements Order {}

    /** To a pile; what workers carry of other goods they bring home first. */
    record Gather(List<Integer> units, int pile) implements Order {}

    /** Home with what they carry. */
    record Deliver(List<Integer> units) implements Order {}

    /** A new building, its first cell given. */
    record Build(List<Integer> units, BuildingType type, int column, int row) implements Order {}

    /** Go on with a building, or mend it. */
    record Help(List<Integer> units, int building) implements Order {}

    record Stop(List<Integer> units) implements Order {}

    record Hold(List<Integer> units) implements Order {}

    record Train(int building, UnitType type) implements Order {}

    /** Takes the i-th out of a queue; what it cost comes back. */
    record Cancel(int building, int index) implements Order {}

    /** Where who is trained there goes; {@code target} is a pile or enemy there, or 0. */
    record Rally(int building, float x, float z, int target) implements Order {}

    /** Pulls a building of one's own down; of an unfinished one the cost comes back. */
    record Raze(int building) implements Order {}
}
