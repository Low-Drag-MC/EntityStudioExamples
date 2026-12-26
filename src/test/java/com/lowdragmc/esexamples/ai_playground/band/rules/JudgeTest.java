package com.lowdragmc.esexamples.ai_playground.band.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowdragmc.esexamples.ai_playground.band.rules.Judge.Event;
import com.lowdragmc.esexamples.ai_playground.band.rules.Judge.State;
import com.lowdragmc.esexamples.ai_playground.band.rules.Judge.What;
import java.util.List;
import org.junit.jupiter.api.Test;

class JudgeTest {

    private static Note note(double at, int lane, double hold) {
        return new Note((float) at, lane, (float) hold, Part.DRUMS);
    }

    @Test
    void theNearerAKeyTheBetterTheGrade() {
        Judge judge = new Judge(List.of(note(1, 0, 0), note(2, 0, 0), note(3, 0, 0), note(4, 0, 0)));
        assertEquals(Grade.PERFECT, judge.press(0, 1.03f).grade());
        assertEquals(Grade.GOOD, judge.press(0, 1.92f).grade());
        Event ok = judge.press(0, 3.12f);
        assertEquals(Grade.OK, ok.grade());
        assertEquals(0.12f, ok.off(), 1e-4f);
        assertEquals(What.STRAY, judge.press(0, 3.8f).what());
        assertEquals(State.COMING, judge.state(3));
    }

    @Test
    void aKeyIsForItsOwnStringOnly() {
        Judge judge = new Judge(List.of(note(1, 2, 0)));
        assertEquals(What.STRAY, judge.press(1, 1f).what());
        assertEquals(What.HIT, judge.press(2, 1f).what());
    }

    @Test
    void twoNearNotesAreHitInTurn() {
        Judge judge = new Judge(List.of(note(1, 0, 0), note(1.12, 0, 0)));
        assertEquals(0, judge.press(0, 1.05f).note());
        assertEquals(1, judge.press(0, 1.08f).note());
        assertEquals(What.STRAY, judge.press(0, 1.10f).what());
    }

    @Test
    void whatGoesByIsMissedOnce() {
        Judge judge = new Judge(List.of(note(1, 0, 0), note(1, 1, 0), note(5, 0, 0)));
        judge.press(1, 1f);
        assertTrue(judge.advance(1.13f).isEmpty());
        List<Event> events = judge.advance(1.2f);
        assertEquals(1, events.size());
        assertEquals(What.MISSED, events.getFirst().what());
        assertEquals(0, events.getFirst().note());
        assertTrue(judge.advance(1.3f).isEmpty());
        assertEquals(2, judge.first());
    }

    @Test
    void aLongNoteIsKeptToItsEndOrLetGo() {
        Judge judge = new Judge(List.of(note(1, 0, 1), note(3, 0, 1), note(5, 0, 1)));
        judge.press(0, 1f);
        assertEquals(0, judge.held(0));
        // a little early is near enough
        assertEquals(What.KEPT, judge.release(0, 1.9f).what());
        judge.press(0, 3f);
        assertEquals(What.DROPPED, judge.release(0, 3.5f).what());
        assertEquals(State.DROPPED, judge.state(1));
        judge.press(0, 5f);
        List<Event> events = judge.advance(6.01f);
        assertEquals(What.KEPT, events.getFirst().what());
        assertNull(judge.release(0, 6.1f));
        assertTrue(judge.isOver());
    }
}
