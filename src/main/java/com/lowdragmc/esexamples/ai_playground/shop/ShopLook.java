package com.lowdragmc.esexamples.ai_playground.shop;

/** The parameters of the shop's own materials, some of which change while it is played. */
public final class ShopLook {

    /** The picture of how open, how rough and how metal a surface is, in red, green and blue. */
    public static final String SURFACE = "Surface";
    /** 1 for what has its light baked into its corners' colours: the house and all that is fixed in it. */
    public static final String BAKED = "Baked";
    /** How far what moves is inside, out of the sky's light and in the lamps': 0 to 1. */
    public static final String INDOORS = "Indoors";
    /** The light round its outline: a colour, and in its alpha how strong. */
    public static final String RIM = "Rim";
    /** What glass and water look like: a colour, and in its alpha how thick. */
    public static final String TINT = "Tint";
    /** What shines through or out of glass: a colour, and in its alpha how strong. */
    public static final String SHINE = "Shine";
    /** How long ago something fell into the water, from 0, just now, to 1, still again. */
    public static final String SPLASH = "Splash";

    private ShopLook() {}
}
