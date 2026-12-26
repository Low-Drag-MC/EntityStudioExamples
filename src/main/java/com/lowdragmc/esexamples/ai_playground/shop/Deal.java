package com.lowdragmc.esexamples.ai_playground.shop;

import com.lowdragmc.esexamples.ai_playground.shop.rules.Good;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Haggle;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Haggle.Answer;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Haggle.Topic;
import org.jetbrains.annotations.Nullable;

/**
 * The haggling over the counter as the clients know it.
 *
 * @param customer the entity's number
 * @param least what the keeper would take: told to the clients for its eyes, which give it away
 * @param praised a bit for each {@link Topic} it was praised for
 * @param answer the last thing it said to an offer or the like
 * @param count counts the answers
 */
public record Deal(int customer, Good good, int ask, int least, int offered, boolean firm, boolean flawShown, int praised, Answer answer, int count) {

    static Deal of(int customer, Haggle haggle, Answer answer, int count) {
        int praised = 0;
        for (Topic topic : Topic.values()) {
            praised |= haggle.hasPraised(topic) ? 1 << topic.ordinal() : 0;
        }
        return new Deal(
                customer, haggle.good(), haggle.ask(), haggle.least(), haggle.offered(), haggle.isFirm(), haggle.flawShown(), praised,
                answer, count);
    }

    public boolean hasPraised(Topic topic) {
        return (praised >> topic.ordinal() & 1) != 0;
    }

    /** Whether the keeper has made up its mind. */
    public boolean isOver() {
        return answer == Answer.SOLD || answer == Answer.LETS_GO || answer == Answer.PUTS_AWAY;
    }

    static String save(@Nullable Deal deal) {
        return deal == null ? "" : deal.customer + " " + deal.good.ordinal() + " " + deal.ask + " " + deal.least + " " + deal.offered
                + " " + (deal.firm ? 1 : 0) + " " + (deal.flawShown ? 1 : 0) + " " + deal.praised + " " + deal.answer.ordinal() + " "
                + deal.count;
    }

    @Nullable
    static Deal load(String line) {
        if (line.isEmpty()) {
            return null;
        }
        String[] parts = line.split(" ");
        int[] n = new int[10];
        for (int i = 0; i < n.length; i++) {
            n[i] = Integer.parseInt(parts[i]);
        }
        return new Deal(n[0], Good.values()[n[1]], n[2], n[3], n[4], n[5] == 1, n[6] == 1, n[7], Answer.values()[n[8]], n[9]);
    }
}
