package com.lowdragmc.esexamples.ai_playground.band.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TallyTest {

    private static void perfect(Tally tally, int times) {
        for (int i = 0; i < times; i++) {
            tally.hit(Grade.PERFECT);
        }
    }

    @Test
    void everyTenInARowCountForMore() {
        Tally tally = new Tally();
        perfect(tally, 9);
        assertEquals(1, tally.times());
        assertEquals(900, tally.score());
        perfect(tally, 1);
        assertEquals(2, tally.times());
        assertEquals(0f, tally.toNext());
        perfect(tally, 30);
        assertEquals(4, tally.times());
        assertEquals(1f, tally.toNext());
        tally.miss();
        assertEquals(1, tally.times());
        assertEquals(0, tally.row());
        assertEquals(40, tally.longest());
    }

    @Test
    void aStrayKeyEndsTheRowOnlyWhereItIsMinded() {
        Tally tally = new Tally();
        perfect(tally, 5);
        tally.stray(false);
        assertEquals(5, tally.row());
        tally.stray(true);
        assertEquals(0, tally.row());
        assertEquals(2, tally.strays());
    }

    @Test
    void theGreatCroakDoublesAllForAWhile() {
        Tally tally = new Tally();
        assertFalse(tally.croak());
        perfect(tally, (int) Tally.CROAK_NEEDS);
        assertTrue(tally.isReady());
        int before = tally.times();
        assertTrue(tally.croak());
        assertEquals(2 * before, tally.times());
        assertFalse(tally.isReady());
        perfect(tally, 5);
        tally.advance(Tally.CROAKS + 0.01f, 0);
        assertFalse(tally.isCroaking());
        assertEquals(0f, tally.charge());
    }

    @Test
    void aNoteIsDueOnceItHasCome() {
        List<Note> notes = List.of(new Note(1f, 0, 0f, Part.DRUMS), new Note(2f, 1, 3f, Part.BASS), new Note(2f, 2, 0f, Part.BASS));
        assertEquals(0, Tally.due(notes, 0.9f));
        assertEquals(1, Tally.due(notes, 1f));
        assertEquals(3, Tally.due(notes, 2f));
        assertEquals(3, Tally.due(notes, 100f));
        assertEquals(0, Tally.due(List.of(), 100f));
    }

    @Test
    void aRunWithoutAFaultGivesTheMost() {
        List<Note> notes = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            notes.add(new Note(i, i % 4, i % 7 == 0 ? 0.5f : 0f, Part.GUITAR));
        }
        Tally tally = new Tally();
        for (Note note : notes) {
            tally.hit(Grade.PERFECT);
            tally.advance(note.hold(), 1);
        }
        int most = Tally.most(notes);
        assertEquals(most, tally.score(), 2);
        assertEquals(5, Tally.stars(tally.score(), most));
        assertEquals(0, Tally.stars(0, most));
        for (int star = 0; star < 5; star++) {
            assertEquals(star + 1, Tally.stars(Tally.needs(star, most), most));
            assertEquals(star, Tally.stars(Tally.needs(star, most) - 1, most));
        }
    }
}
