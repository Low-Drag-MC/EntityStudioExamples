package com.lowdragmc.esexamples.cinderfall;

import java.util.Objects;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The example's sound events, each by its id, as montages, cues and components name one. What each sounds like is in
 * {@code assets/es_examples_cinderfall/sounds.json}, which {@code tools/cinderfall/build_sounds.py} makes together with
 * the files; how far each is heard as well, so all of them are played at a volume of 1 or less.
 *
 * <p>A time given below is when the sound is at its loudest, seconds after it starts: started so long before what it is
 * the sound of.
 */
public final class CinderfallSounds {

    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, CinderfallExample.NS);

    // ---- the blade

    /** 0.10. */
    public static final String BLADE_SWING_LIGHT = sound("blade.swing_light");
    /** 0.13. */
    public static final String BLADE_SWING_WIDE = sound("blade.swing_wide");
    /** All the way round: it goes by at 0.14 and at 0.40. */
    public static final String BLADE_SWING_SPIN = sound("blade.swing_spin");
    /** 0.13. */
    public static final String BLADE_SWING_HEAVY = sound("blade.swing_heavy");
    /** It strikes the ground: at once. */
    public static final String BLADE_SLAM = sound("blade.slam");

    public static final String BLADE_HIT = sound("blade.hit");
    public static final String BLADE_HIT_HEAVY = sound("blade.hit_heavy");
    /** Rises for a second; to be stopped when the blow is let go before that. */
    public static final String BLADE_CHARGE = sound("blade.charge");
    /** Charged in full: at once. */
    public static final String BLADE_CHARGE_FULL = sound("blade.charge_full");
    /** A loop, for as long as it is held charged. */
    public static final String BLADE_CHARGE_LOOP = sound("blade.charge_loop");
    /** The charged blow let go: 0.11. */
    public static final String BLADE_RELEASE = sound("blade.release");
    /** The ground tearing open away from the blow. */
    public static final String BLADE_RIFT = sound("blade.rift");

    public static final String BLADE_GUARD_UP = sound("blade.guard_up");
    public static final String BLADE_GUARD_HIT = sound("blade.guard_hit");
    public static final String BLADE_PARRY = sound("blade.parry");
    /** 0.13. */
    public static final String BLADE_RIPOSTE = sound("blade.riposte");
    /** 0.11. */
    public static final String BLADE_DASH = sound("blade.dash");

    public static final String BLADE_EQUIP = sound("blade.equip");
    /** A loop, for as long as its point is on the ground and moving. */
    public static final String BLADE_DRAG_LOOP = sound("blade.drag_loop");

    // ---- whoever fights

    /** Heavy breath and a heart: stamina has run out. */
    public static final String PLAYER_EXHAUSTED = sound("player.exhausted");
    /** There is not the stamina for that. */
    public static final String PLAYER_DENY = sound("player.deny");

    public static final String PLAYER_HURT_HEAVY = sound("player.hurt_heavy");

    // ---- the dragon's voice

    /** 0.3. */
    public static final String DRAGON_ROAR = sound("dragon.roar");
    /** The whole of its voice, reared up: 5 s. */
    public static final String DRAGON_ROAR_GREAT = sound("dragon.roar_great");
    /** On fire. */
    public static final String DRAGON_ROAR_FURY = sound("dragon.roar_fury");
    /** Before a blow. */
    public static final String DRAGON_GROWL = sound("dragon.growl");

    public static final String DRAGON_SNARL = sound("dragon.snarl");
    /** Low, to itself. */
    public static final String DRAGON_GRUMBLE = sound("dragon.grumble");
    /** Standing, once a breath. */
    public static final String DRAGON_BREATHING = sound("dragon.breathing");

    public static final String DRAGON_SLEEP = sound("dragon.sleep");
    /** Air drawn in for 0.85 s, then the fire. */
    public static final String DRAGON_INHALE = sound("dragon.inhale");

    public static final String DRAGON_HURT = sound("dragon.hurt");
    /** Its poise broken. */
    public static final String DRAGON_BROKEN = sound("dragon.broken");
    /** Trying to get up, 4.5 s. */
    public static final String DRAGON_STRUGGLE = sound("dragon.struggle");

    public static final String DRAGON_DEATH = sound("dragon.death");

    // ---- its body

    /** Jaws shut: 0.05 to 0.15. */
    public static final String DRAGON_BITE = sound("dragon.bite");
    /** 0.10. */
    public static final String DRAGON_CLAW = sound("dragon.claw");
    /** 0.35. */
    public static final String DRAGON_TAIL = sound("dragon.tail");

    public static final String DRAGON_STEP = sound("dragon.step");
    /** Down on its feet. */
    public static final String DRAGON_STOMP = sound("dragon.stomp");
    /** Down on them hard enough to break the floor. */
    public static final String DRAGON_LANDING = sound("dragon.landing");
    /** From high up, with all its weight. */
    public static final String DRAGON_LANDING_GREAT = sound("dragon.landing_great");
    /** Its body falling over. */
    public static final String DRAGON_FALL_DOWN = sound("dragon.fall_down");
    /** Into a stone that breaks. */
    public static final String DRAGON_CRASH = sound("dragon.crash");
    /** 0.15. */
    public static final String DRAGON_WING_FLAP = sound("dragon.wing_flap");
    /** Both wings thrown open: 0.14. */
    public static final String DRAGON_WING_GUST = sound("dragon.wing_gust");
    /** 0.02 its feet, 0.2 its wings. */
    public static final String DRAGON_TAKE_OFF = sound("dragon.take_off");
    /** Falls for 1.15 s; the ground is where it ends. */
    public static final String DRAGON_DIVE = sound("dragon.dive");
    /** Along the floor for 1.2 s. */
    public static final String DRAGON_LANCE = sound("dragon.lance");

    // ---- its fire

    public static final String DRAGON_BREATH_START = sound("dragon.breath_start");
    /** A loop. */
    public static final String DRAGON_BREATH_LOOP = sound("dragon.breath_loop");

    public static final String DRAGON_BREATH_END = sound("dragon.breath_end");
    /** One ball of it spat out. */
    public static final String DRAGON_EMBER_COUGH = sound("dragon.ember_cough");
    /** One coming down for 1.4 s, and bursting where it lands. */
    public static final String DRAGON_EMBER_FALL = sound("dragon.ember_fall");
    /** The floor glowing where fire will sweep it: 4 s and more. */
    public static final String DRAGON_PYRE_GATHER = sound("dragon.pyre_gather");
    /** The great head drawing breath: 2.2 s. */
    public static final String DRAGON_PYRE_BREATH = sound("dragon.pyre_breath");

    public static final String DRAGON_PYRE_BURST = sound("dragon.pyre_burst");
    /** A loop. */
    public static final String DRAGON_PYRE_LOOP = sound("dragon.pyre_loop");
    /** Crouched, the fire coming together: 1.35 s, then the burst. */
    public static final String DRAGON_KINDLE_GATHER = sound("dragon.kindle_gather");

    public static final String DRAGON_KINDLE_BURST = sound("dragon.kindle_burst");
    /** What is left of it going up in embers. */
    public static final String DRAGON_BURN_AWAY = sound("dragon.burn_away");

    // ---- what it does to whom it strikes

    public static final String DRAGON_HIT_REND = sound("dragon.hit_rend");
    public static final String DRAGON_HIT_CRUSH = sound("dragon.hit_crush");
    public static final String DRAGON_HIT_FIRE = sound("dragon.hit_fire");
    /** The dead standing up out of the ash. */
    public static final String DRAGON_RETINUE_RISE = sound("dragon.retinue_rise");

    // ---- its ground: loops, and what the stones of its court do

    public static final String ARENA_LAVA_LOOP = sound("arena.lava_loop");
    public static final String ARENA_LAVAFALL_LOOP = sound("arena.lavafall_loop");
    public static final String ARENA_CROWN_LOOP = sound("arena.crown_loop");
    public static final String ARENA_BRAZIER_LOOP = sound("arena.brazier_loop");
    public static final String ARENA_WIND_LOOP = sound("arena.wind_loop");
    /** One of them coming up out of the floor. */
    public static final String ARENA_COURT_STONE = sound("arena.court_stone");

    public static final String ARENA_COURT_BREAKS = sound("arena.court_breaks");

    // ---- music

    public static final String MUSIC_LAIR = sound("music.lair");
    /** Laid out along its entrance ({@code dev/DragonStage}), and on until {@link #MUSIC_ENTRANCE_SECONDS}. */
    public static final String MUSIC_ENTRANCE = sound("music.entrance");
    /** How long that is: to the bar {@link #MUSIC_FIGHT} comes in on. */
    public static final float MUSIC_ENTRANCE_SECONDS = 22.12f;

    public static final String MUSIC_FIGHT = sound("music.fight");
    public static final String MUSIC_FIGHT_ABLAZE = sound("music.fight_ablaze");
    public static final String MUSIC_VICTORY = sound("music.victory");
    /** How long that is. */
    public static final float MUSIC_VICTORY_SECONDS = 50.19f;

    static {
        for (String bow : new String[] {
            "draw", "draw_full", "hold", "loose_light", "loose_heavy", "loose_perfect", "fly", "hit_flesh", "hit_stone",
            "hit_heavy", "dodge", "perfect_dodge", "hunt_draw", "hunt_loose", "hunt_split", "hunt_hit", "rain_cast",
            "rain_open", "rain_arrow", "rain_land", "rain_spear", "rain_verdict", "equip", "deny"
        }) {
            sound("bow." + bow);
        }
    }

    private CinderfallSounds() {}

    /** {@code name}'s id. */
    public static String id(String name) {
        return CinderfallExample.NS + ":" + name;
    }

    /** The event one of the ids above names. */
    public static SoundEvent event(String id) {
        return Objects.requireNonNull(BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.parse(id)), id);
    }

    private static String sound(String name) {
        String id = id(name);
        SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.parse(id)));
        return id;
    }

    static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
