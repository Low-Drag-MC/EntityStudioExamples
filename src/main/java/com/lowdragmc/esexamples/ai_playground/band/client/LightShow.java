package com.lowdragmc.esexamples.ai_playground.band.client;

import com.lowdragmc.entitystudio.runtime.light.LightComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.band.Monster;
import com.lowdragmc.esexamples.ai_playground.band.Place;
import com.lowdragmc.esexamples.ai_playground.band.StageLook;
import com.lowdragmc.esexamples.ai_playground.band.StageRoom;
import com.lowdragmc.esexamples.ai_playground.band.rules.Part;
import com.lowdragmc.esexamples.ai_playground.band.rules.Song;
import com.lowdragmc.esexamples.ai_playground.band.rules.Song.Tone;
import com.lowdragmc.photon.client.postfx.PhotonPostFX;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The lights of a show, out of the song itself: three pairs of lamps whose colours, aims and beats change with its parts, the
 * shell's ribs that are its sound, and flashes. All of it goes onto the {@link Board}.
 */
final class LightShow {

    /** What one part of a song is lit with: the pairs in front, in the middle and behind, and the ribs from the hinge to the rim. */
    private record Colours(Vector3f front, Vector3f middle, Vector3f back, Vector3f low, Vector3f high) {}

    /** What the lamps do. */
    private enum Way {
        /** Quietly on whoever leads. */
        RESTS,
        /** From side to side over the band. */
        SWEEPS,
        /** Up and out over those who listen, crossing one another. */
        FANS,
        /** One pair after another, a beat each. */
        CHASES
    }

    private static final Vector3f WHITE = rgb(0xFFF2DC);

    /** By song, in the order its parts take them. */
    private static final List<List<Colours>> SONGS = List.of(
            List.of(colours(0xFFC070, 0x4CE090, 0x2E9CE8, 0x1E8C6A, 0xD8FF70),
                    colours(0x74F0A0, 0xFFB040, 0xFF6A5C, 0x2AB060, 0xFFE060),
                    colours(0xFF8E50, 0xFFD060, 0x36E0B8, 0xE0602C, 0xFFE878),
                    colours(0x60D0FF, 0x8CF070, 0xF070C0, 0x2060C0, 0x80FFD0)),
            List.of(colours(0xFF60D0, 0x6A70FF, 0x30E0FF, 0x5030E0, 0xFF60E0),
                    colours(0x40E8FF, 0xFF50B0, 0xA050FF, 0x20A0E0, 0xC070FF),
                    colours(0xFFC850, 0xFF50A0, 0x5080FF, 0xE03090, 0xFFD860),
                    colours(0xB060FF, 0x40F0C0, 0xFF6090, 0x7030E0, 0x60FFE0)),
            List.of(colours(0xFF6030, 0xFFE0B0, 0xFF2020, 0xC02010, 0xFFA030),
                    colours(0xB0D8FF, 0xFF4020, 0x5070FF, 0x2040C0, 0xD0F0FF),
                    colours(0xFFB030, 0xFF3818, 0xFFF0D0, 0xE03008, 0xFFF090),
                    colours(0x9060FF, 0xB0E0FF, 0xFF3050, 0x5018C0, 0xE0A0FF)));

    /** How long the lid's lamps take from one colour to the next. */
    private static final float FADES = 5f;

    private final Board board;
    private final Place place;
    private final ESObject[] heads = new ESObject[StageRoom.HEADS.size()];
    private final ESObject[] beams = new ESObject[StageRoom.HEADS.size()];
    private final ESObject mirrors;
    private final LightComponent front;

    /**
     * The cymbals of a chorus come faster than anybody's eyes should be flashed at: after one bright flash the others are
     * soft for so many seconds, and lightning takes longer still.
     */
    private static final float RESTS = 1.4f;
    private static final float SOFTLY = 0.3f;
    private static final float STORMS = 2.9f;

    private final Vector3f[] now = new Vector3f[5];
    private final Vector3f[] aims = new Vector3f[3];
    private final float[] strong = new float[3];
    private final float[] levels = new float[11];
    private final Vector3f flash = new Vector3f(1f);
    private float flashes;
    private float lightning;
    private float ball;
    private final Vector3f leads = new Vector3f();
    private float spot;
    private float wild;
    private float time;
    private float flashed = -10f;
    private float struck = -10f;

    LightShow(PrefabInstance stage, PrefabInstance show, Place place, Board board) {
        this.board = board;
        this.place = place;
        for (int i = 0; i < heads.length; i++) {
            heads[i] = stage.root().findByName("head" + i);
            beams[i] = show.root().findByName("beam" + i);
        }
        mirrors = show.root().findByName("mirrors");
        front = stage.root().findByName("Front").getComponent(LightComponent.class);
        for (int i = 0; i < now.length; i++) {
            now[i] = new Vector3f(WHITE);
        }
        for (int i = 0; i < aims.length; i++) {
            aims[i] = StageRoom.at(0f, 5f, 1.8f);
        }
    }

    private static Colours colours(int front, int middle, int back, int low, int high) {
        return new Colours(rgb(front), rgb(middle), rgb(back), rgb(low), rgb(high));
    }

    /** As light is counted, not as a screen shows it. */
    private static Vector3f rgb(int hex) {
        return new Vector3f(
                (float) Math.pow((hex >> 16 & 255) / 255f, 2.2), (float) Math.pow((hex >> 8 & 255) / 255f, 2.2),
                (float) Math.pow((hex & 255) / 255f, 2.2));
    }

    void flash(int colour, float strength) {
        float may = time - flashed < RESTS ? strength * SOFTLY : strength;
        if (may > flashes) {
            flash.set(rgb(colour));
            flashes = may;
            if (may == strength) {
                flashed = time;
            }
        }
    }

    void lightning() {
        if (time - struck > STORMS) {
            struck = time;
            lightning = 1f;
        }
    }

    /** How wild it is, smoothed: 0 to 1. */
    float wild() {
        return wild;
    }

    /**
     * @param show how far it is a show, 0 to 1
     * @param night how far the night has fallen
     * @param song what is played now, or null between songs
     * @param croak the great croak, 0 to 1
     */
    void frame(float seconds, float show, float night, float beat, @Nullable Song song, int number, float at, float mood, float croak) {
        time += seconds;
        Song.Section part = song == null ? null : song.partAt(at);
        float energy = part == null ? 0.25f : part.energy();
        wild += (Math.max(energy * (0.55f + 0.45f * mood), croak) - wild) * Math.min(1f, 3f * seconds);
        int which = song == null ? 0 : song.parts().indexOf(part);
        List<Colours> all = SONGS.get(number);
        Colours colours = all.get(which % all.size());
        float fades = 1f - (float) Math.exp(-FADES * seconds);
        List<Vector3f> to = List.of(colours.front, colours.middle, colours.back, colours.low, colours.high);
        for (int i = 0; i < now.length; i++) {
            now[i].lerp(to.get(i), fades);
        }

        flashes *= (float) Math.exp(-7f * seconds);
        lightning *= (float) Math.exp(-5f * seconds);
        float kick = song == null ? 0f : song.struck("kick", at, 0.28f);
        float snare = song == null ? 0f : song.struck("snare", at, 0.25f);
        float crash = song == null ? 0f : song.struck("crash", at, 0.6f);
        lamps(seconds, show, beat, song, part, which, at, energy, croak, kick, snare, crash);
        ribs(seconds, song, at, show, croak, beat);

        boolean dances = number == 1 && song != null && energy > 0.5f;
        ball = Math.clamp(ball + (dances ? seconds : -seconds) / 1.2f, 0f, 1f);
        mirrors.setVisible(ball > 0.01f);
        float hangs = ball * ball * (3f - 2f * ball);
        Vector3f ballAt = new Vector3f(StageRoom.MIRRORS).add(0f, 4.5f * (1f - hangs), 0f);
        mirrors.transform().localPosition(ballAt.x, ballAt.y, ballAt.z);
        mirrors.transform().localRotation(new Quaternionf().rotationY(-time * 0.32f));

        board.set(StageLook.Board.SHOW, show, beat - 64f * (float) Math.floor(beat / 64f), wild, croak);
        board.set(StageLook.Board.NIGHT, night, hangs * show, lightning, mood);
        board.set(StageLook.Board.FLASH, flash, flashes * show);
        leads(seconds, part, show);
    }

    /** A ring of light about whoever has the lead. */
    private void leads(float seconds, @Nullable Song.Section part, float show) {
        Part focus = part == null ? null : part.focus();
        float to = 0f;
        if (focus != null && focus != Part.EXTRA) {
            Vector3f at = Monster.of(focus).at;
            leads.lerp(at, spot < 0.05f ? 1f : 1f - (float) Math.exp(-7f * seconds));
            to = 1f;
        }
        spot += (to - spot) * Math.min(1f, 4f * seconds);
        board.set(StageLook.Board.LEADS, leads.x, leads.z, spot * show, 0f);
    }

    private void lamps(
            float seconds, float show, float beat, @Nullable Song song, @Nullable Song.Section part, int which, float at, float energy, float croak,
            float kick, float snare, float crash) {
        Way way = song == null || energy < 0.42f ? Way.RESTS : energy > 0.78f ? Way.FANS : which % 2 == 0 ? Way.SWEEPS : Way.CHASES;
        if (croak > 0.3f) {
            way = Way.FANS;
        }
        float sum = 0f;
        Vector3f mean = new Vector3f();
        for (int pair = 0; pair < 3; pair++) {
            double swing = Math.PI * beat / 4 + pair * 2.1;
            Vector3f aim = switch (way) {
                case RESTS -> StageRoom.at(-0.6f + 0.6f * pair + 0.35f * (float) Math.sin(time * 0.4 + pair), 4.2f + 1.7f * pair, 1.4f);
                case SWEEPS -> StageRoom.at(3.2f * (float) Math.sin(swing), 4.0f + 1.9f * pair + (float) Math.cos(swing), 1.5f);
                case FANS -> StageRoom.at(
                        (4.2f - 1.6f * pair) * (float) Math.sin(swing), -4f + 3.2f * pair, 5.2f + 2.6f * (float) Math.sin(swing * 0.5 + pair));
                case CHASES -> StageRoom.at(2.6f - 2.6f * (Math.floorMod((int) Math.floor(beat), 3) == pair ? 1 : 0), 4.4f + 1.6f * pair, 1.5f);
            };
            aims[pair].lerp(aim, 1f - (float) Math.exp(-(way == Way.CHASES ? 14f : 5f) * seconds));
            float beats = switch (way) {
                case RESTS -> 0.62f + 0.18f * kick;
                case SWEEPS -> 0.55f + 0.45f * kick + 0.30f * snare;
                case FANS -> 0.60f + 0.55f * (pair % 2 == 0 ? kick : snare) + 0.45f * crash;
                case CHASES -> Math.floorMod((int) Math.floor(beat), 3) == pair ? 1.15f : 0.22f;
            };
            strong[pair] += (beats * (0.85f + 0.4f * wild) - strong[pair]) * (1f - (float) Math.exp(-24f * seconds));
            // a lamp turned out over the crowd leaves the band to another
            float width = way == Way.FANS ? 9f : way == Way.RESTS ? 17f : 13f;
            StageLook.Board lamp = StageLook.Board.values()[StageLook.Board.LAMP_1.ordinal() + pair];
            StageLook.Board aims_ = StageLook.Board.values()[StageLook.Board.AIM_1.ordinal() + pair];
            board.set(lamp, now[pair], strong[pair] * show);
            board.set(aims_, aims[pair], (float) Math.cos(Math.toRadians(width)));
            for (int side : new int[] {0, 1}) {
                int head = pair + 3 * side;
                Vector3f from = StageRoom.HEADS.get(head);
                Vector3f to = new Vector3f(aims[pair]);
                to.x *= side == 0 ? 1f : -1f;
                Quaternionf turned = Place.looking(from, to);
                heads[head].transform().localRotation(turned);
                boolean shines = show > 0.01f;
                beams[head].setVisible(shines);
                if (shines) {
                    float far = way == Way.FANS ? 11f : Math.min(11f, from.distance(to) * 1.12f);
                    float wide = far * (float) Math.tan(Math.toRadians(width * 0.62f));
                    beams[head].transform().localRotation(turned);
                    beams[head].transform().localScale(wide, wide, far);
                }
            }
            mean.fma(strong[pair], now[pair]);
            sum += strong[pair];
        }
        front.color = 0xFF000000 | screen(mean.x / Math.max(sum, 0.01f)) << 16 | screen(mean.y / Math.max(sum, 0.01f)) << 8
                | screen(mean.z / Math.max(sum, 0.01f));
        front.intensity = 1.1f * show * Math.min(1.4f, sum / 2.2f + 0.8f * flashes);
    }

    private static int screen(float light) {
        return Math.clamp(Math.round(255f * (float) Math.pow(Math.clamp(light, 0f, 1f), 1 / 2.2)), 0, 255);
    }

    /** From the middle out: drums and bass, guitar, voice, and the brass at the rims. */
    private void ribs(float seconds, @Nullable Song song, float at, float show, float croak, float beat) {
        float[] to = new float[6];
        if (song != null) {
            to[0] = Math.max(song.struck("kick", at, 0.42f), 0.5f * sounds(song, Part.BASS, at, 26, 52, 0.5f));
            to[1] = Math.max(sounds(song, Part.BASS, at, 26, 52, 0.45f), 0.8f * song.struck("tom", at, 0.35f));
            to[2] = Math.max(sounds(song, Part.GUITAR, at, 40, 74, 0.4f), 0.4f * song.struck("kick", at, 0.3f));
            to[3] = Math.max(sounds(song, Part.VOICE, at, 60, 84, 0.3f), 0.8f * sounds(song, Part.GUITAR, at, 56, 90, 0.4f));
            to[4] = Math.max(song.struck("snare", at, 0.32f), 0.55f * sounds(song, Part.VOICE, at, 66, 84, 0.3f));
            to[5] = Math.max(0.55f * song.struck("hat", at, 0.2f), song.struck("crash", at, 0.9f));
        }
        float all = 0f;
        for (int i = 0; i < levels.length; i++) {
            int out = Math.abs(i - 5);
            float idle = 0.06f + 0.05f * (float) Math.sin(time * 1.3 + i * 0.9) + (song == null ? 0.07f * (1f + (float) Math.sin(time * 0.8 - out)) : 0f);
            float wave = croak * (0.75f + 0.25f * (float) Math.sin(beat * Math.PI * 2 - out * 0.8));
            float level = Math.max(Math.max(idle, wave), Math.min(1f, 0.10f + 0.92f * to[out]));
            levels[i] += (level - levels[i]) * (1f - (float) Math.exp(-(level > levels[i] ? 40f : 6.5f) * seconds));
            all += levels[i] / levels.length;
            board.set(StageLook.Board.values()[StageLook.Board.LEVELS_1.ordinal() + i / 4], i % 4, levels[i]);
        }
        Vector3f low = croak > 0f ? new Vector3f(now[3]).lerp(rgb(0x20D040), 0.7f * croak) : now[3];
        Vector3f high = croak > 0f ? new Vector3f(now[4]).lerp(rgb(0xD0FF80), 0.7f * croak) : now[4];
        board.set(StageLook.Board.RIB_LOW, low, 1f);
        board.set(StageLook.Board.RIB_HIGH, high, 1f);
        board.set(StageLook.Board.RIBS, new Vector3f(low).lerp(high, 0.35f), show * (0.30f + 1.5f * all));
    }

    /** How strongly {@code part} is heard at {@code at}: more for high tones, less the longer one lasts. */
    private static float sounds(Song song, Part part, float at, int low, int high, float fades) {
        List<Tone> tones = song.tunes().get(part);
        int last = Song.last(tones, at);
        if (last < 0) {
            return 0f;
        }
        Tone tone = tones.get(last);
        float gone = at - tone.at();
        float height = 0.55f + 0.45f * Math.clamp((tone.pitch() - low) / (float) (high - low), 0f, 1f);
        float rings = gone < tone.length() ? Math.max(0.55f, 1f - gone / fades * 0.45f) : 0.55f * Math.max(0f, 1f - (gone - tone.length()) / 0.2f);
        return height * rings;
    }

    /** Lets what is bright glow, as it does in the dark: for the picture that is drawn now. */
    void glows(float show) {
        if (show > 0.02f) {
            PhotonPostFX.submit(
                    PhotonPostFX.parsePath("bloom_effect"), Map.of("Threshold", 0.82f, "Strength", 0.30f + 0.25f * wild), show);
        }
    }
}
