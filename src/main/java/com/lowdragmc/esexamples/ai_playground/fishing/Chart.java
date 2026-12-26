package com.lowdragmc.esexamples.ai_playground.fishing;

import com.lowdragmc.esexamples.ai_playground.fishing.rules.Change;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fight.Gear;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fisher;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage.Page;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage.Phase;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage.Ware;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.StringJoiner;
import java.util.UUID;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * What of a voyage changes seldom and everybody may know: who sails, the weather, the album, the pearls and what was bought
 * for them. It is the bottle's state, so who comes later has it as well.
 *
 * @param number counts the voyages in this bottle; 0 before the first
 * @param since the voyage's tick at which the phase began
 * @param bag how much each of the crew has to be weighed, pearls
 */
public record Chart(int number, Phase phase, int since, Change weather, int pearls, List<Integer> wares, List<Integer> planks, List<Page> album,
        List<Sailor> crew, int landed, int lost, @Nullable Kind heaviest, float weight, int took) {

    /** One of the crew, by the number they fish under. The boat is −1 for the pier. */
    public record Sailor(int who, UUID player, String name, int boat, int seat, int bag) {}

    public static final Chart NONE = new Chart(0, Phase.FISHING, 0, Change.still(0f), 0, List.of(0, 0, 0), List.of(3, 3), noPages(), List.of(), 0, 0, null, 0f, 0);

    private static List<Page> noPages() {
        return Arrays.asList(new Page[Kind.values().length]);
    }

    /** @param crew who fishes under each number, null where there is nobody */
    static Chart of(int number, Voyage voyage, UUID[] crew, String[] names) {
        List<Sailor> sailors = new ArrayList<>();
        for (Fisher one : voyage.fishers) {
            if (one != null && crew[one.who] != null) {
                int bag = 0;
                for (Fisher.Catch caught : one.bag) {
                    bag += caught.pearls();
                }
                sailors.add(new Sailor(one.who, crew[one.who], names[one.who], one.boat, one.seat, bag));
            }
        }
        List<Integer> planks = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            planks.add(voyage.sunk[i] > 0 ? 0 : voyage.planks[i]);
        }
        return new Chart(number, voyage.phase, voyage.tick - voyage.since, voyage.weather, voyage.pearls, Arrays.stream(voyage.wares).boxed().toList(), planks,
                Arrays.asList(voyage.album.clone()), sailors, voyage.landed, voyage.lost, voyage.heaviest, voyage.weight, voyage.took);
    }

    @Nullable
    public Sailor sailor(Player player) {
        for (Sailor sailor : crew) {
            if (sailor.player.equals(player.getUUID())) {
                return sailor;
            }
        }
        return null;
    }

    @Nullable
    public Sailor sailor(int who) {
        for (Sailor sailor : crew) {
            if (sailor.who == who) {
                return sailor;
            }
        }
        return null;
    }

    /** Who sits there, or null. */
    @Nullable
    public Sailor on(int boat, int seat) {
        for (Sailor sailor : crew) {
            if (sailor.boat == boat && sailor.seat == seat) {
                return sailor;
            }
        }
        return null;
    }

    public int found() {
        return (int) album.stream().filter(page -> page != null).count();
    }

    public int step(Ware ware) {
        return wares.get(ware.ordinal());
    }

    public Gear gear() {
        return Voyage.gear(step(Ware.LINE), step(Ware.REEL));
    }

    // ---- as one line of text

    String write() {
        StringJoiner out = new StringJoiner(";");
        out.add("" + number).add("" + phase.ordinal()).add("" + since);
        out.add(weather.from() + "," + weather.to() + "," + weather.start() + "," + weather.ticks());
        out.add("" + pearls).add(numbers(wares)).add(numbers(planks));
        StringJoiner pages = new StringJoiner(",");
        album.forEach(page -> pages.add(page == null ? "" : page.count() + "/" + page.size() + "/" + page.who()));
        out.add(pages.toString());
        StringJoiner sailors = new StringJoiner(",");
        crew.forEach(one -> sailors.add(one.who + "/" + one.player + "/" + one.name + "/" + one.boat + "/" + one.seat + "/" + one.bag));
        out.add(sailors.toString());
        out.add("" + landed).add("" + lost).add("" + (heaviest == null ? -1 : heaviest.ordinal())).add("" + weight).add("" + took);
        return out.toString();
    }

    private static String numbers(List<Integer> list) {
        StringJoiner out = new StringJoiner(",");
        list.forEach(number -> out.add("" + number));
        return out.toString();
    }

    static Chart read(String text) {
        String[] in = text.split(";", -1);
        if (in.length < 14) {
            return NONE;
        }
        String[] sky = in[3].split(",");
        List<Page> album = new ArrayList<>();
        for (String page : in[7].split(",", -1)) {
            String[] part = page.split("/");
            album.add(part.length < 3 ? null : new Page(Integer.parseInt(part[0]), Float.parseFloat(part[1]), Integer.parseInt(part[2])));
        }
        List<Sailor> crew = new ArrayList<>();
        for (String one : in[8].split(",")) {
            String[] part = one.split("/");
            if (part.length == 6) {
                crew.add(new Sailor(Integer.parseInt(part[0]), UUID.fromString(part[1]), part[2], Integer.parseInt(part[3]), Integer.parseInt(part[4]),
                        Integer.parseInt(part[5])));
            }
        }
        int heaviest = Integer.parseInt(in[11]);
        return new Chart(Integer.parseInt(in[0]), Phase.values()[Integer.parseInt(in[1])], Integer.parseInt(in[2]),
                new Change(Float.parseFloat(sky[0]), Float.parseFloat(sky[1]), Integer.parseInt(sky[2]), Integer.parseInt(sky[3])),
                Integer.parseInt(in[4]), numbers(in[5]), numbers(in[6]), album, crew, Integer.parseInt(in[9]), Integer.parseInt(in[10]),
                heaviest < 0 ? null : Kind.at(heaviest), Float.parseFloat(in[12]), Integer.parseInt(in[13]));
    }

    private static List<Integer> numbers(String text) {
        List<Integer> list = new ArrayList<>();
        for (String number : text.split(",")) {
            list.add(Integer.parseInt(number));
        }
        return list;
    }
}
