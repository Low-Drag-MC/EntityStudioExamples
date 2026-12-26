package com.lowdragmc.esexamples.ai_playground.shop.client;

import com.lowdragmc.esexamples.ai_playground.shop.KeeperBody.Mood;

/**
 * What a mood is made of, in the parts of an owl's face.
 *
 * @param lid how far the upper lids are down and the lower ones up: 0 open, 1 shut
 * @param low the same of the lower lids
 * @param pupil how wide its pupils are, 1 as they are made
 * @param brow drawn together, in degrees; below 0 they hang
 * @param back how far its tufts are laid back, in degrees; below 0 they stand up
 * @param wide how far they are spread
 * @param tilt how far its head is laid on one side, in degrees
 * @param puff how far it is blown up
 * @param slim how thin it makes itself
 */
record Face(float lid, float low, float pupil, float brow, float back, float wide, float tilt, float puff, float slim) {

    private static final Face CALM = new Face(0.16f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 0f);
    private static final Face SHUT = new Face(1f, 0.25f, 0.9f, 0f, 14f, 6f, 0f, 0.15f, 0f);

    static Face of(Mood mood) {
        return switch (mood) {
            case CALM -> CALM;
            case PLEASED -> new Face(0.10f, 0.42f, 1.12f, -4f, -6f, 5f, 5f, 0.10f, 0f);
            case GREEDY -> new Face(0f, 0f, 1.55f, -8f, -16f, 0f, 0f, 0f, 0.10f);
            case THINKING -> new Face(0.34f, 0.12f, 0.8f, 9f, 6f, 4f, 24f, 0f, 0f);
            case OFFENDED -> new Face(0.55f, 0.10f, 0.72f, 16f, 30f, 8f, -7f, 0.25f, 0f);
            case LAUGHING -> new Face(0.66f, 0.80f, 1f, -8f, -4f, 8f, 0f, 0.20f, 0f);
            case ANGRY -> new Face(0.32f, 0.06f, 0.60f, 24f, 44f, 14f, 0f, 1f, 0f);
            case SHOCKED -> new Face(0f, 0f, 0.42f, -14f, -30f, -4f, 0f, 0f, 1f);
            case SLEEPY -> new Face(0.80f, 0.20f, 0.95f, -2f, 16f, 8f, 4f, 0.2f, 0f);
            case SAD -> new Face(0.30f, 0f, 1.25f, -20f, 24f, 16f, 9f, 0f, 0.15f);
        };
    }

    static Face asleep() {
        return SHUT;
    }

    Face to(Face other, float part) {
        return new Face(
                lid + (other.lid - lid) * part, low + (other.low - low) * part, pupil + (other.pupil - pupil) * part,
                brow + (other.brow - brow) * part, back + (other.back - back) * part, wide + (other.wide - wide) * part,
                tilt + (other.tilt - tilt) * part, puff + (other.puff - puff) * part, slim + (other.slim - slim) * part);
    }
}
