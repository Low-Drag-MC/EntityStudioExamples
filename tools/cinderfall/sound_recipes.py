"""What the example's sounds are made of (see soundlab.py for the words used). Paths are those of sound_sources.json.

How loud (Sound.loud) goes by what the thing is, against Minecraft's own: its explosion is at -8, a dragon's growl at -7,
an anvil at -6, a mace's smash at -11, a sword's sweep at -13, a bow at -18, a trident thrown at -17, elytra at -23.
"""

from soundlab import Air, Cut, Ring, S, Sound, Sub, Track

JC = 'oga-jc-sounds-fantasy-sfx-pack-vol-1/fantasy_sfx_pack_vol_1/Fantasy SFX Pack Vol 1/'
WEAPONS = 'oga-fantasy-weapons-and-apparel-sfx-library/weapons-apparel/sfx/'
HITS = 'oga-37-hitspunches/independent_nu_ljudbank-hits_and_punches/hits/'
WET = 'oga-fleshy-bone-breaksnap-sfx/wet_breaks/'
BONES = 'oga-deep-bone-crackbreak-sfx/deep_breaks/'
SPLATS = 'oga-8-wet-squish-slurp-impacts/independent_nu_ljudbank-wet_squish_slurp_impacts/impsplat/'
ROCKS = 'oga-75-cc0-breaking-falling-hit-sfx/sfx_breaking_and_falling/'
HORROR = 'oga-horror-sound-effects-library/Horror Sound Library/Horror Sound Library/Wav/'
FANTASY = 'oga-fantasy-sound-effects-library/Fantasy Sound Library/Fantasy Sound Library/Wav/'
BEASTS = 'oga-monster-or-beast-sounds/monsters_or_beasts/Monsters or Beasts/'
STAFF = 'oga-fire-staff-sound-effects/legit_audio_fire_staff_-_free_0/LEGIT Audio_FIRE STAFF - FREE/Wavs/'
QUENDEL = ('oga-free-cinematic-sound-effects/gregor_quendel_-_free_cinematic_sound_effects_-_mp3/'
           'Gregor Quendel - Designed Series - Free Downloads/')
NOX = 'nox-essentials/Essentials_Series_NOX_SOUND/'
KENNEY = 'oga-interface-sounds/kenney_interfaceSounds/Audio/'
FS = 'fsd50k/'
RED = 'usc-red-gold/'


def film(name):
    return f'usc-sse/{name}_CS_USC.wav'


def each(path, numbers):
    """The files of a numbered run: # is where the number goes."""
    return [path.replace('#', str(n)) for n in numbers]


def cuts(path, *spans):
    """Several cuts of one recording."""
    return [(path, span) for span in spans]


# ---- layers used over and over

HEAVY_SWINGS = each(JC + 'Single_Fantasy SFX Pack Vol 1_Heavy Sword_Swing_#.wav', ('01', '02', '03'))
LIGHT_SWINGS = each(JC + 'Single_Fantasy SFX Pack Vol 1_Sword_Swing_#.wav', ('01', '02', '03'))
LARGE_SWORD = cuts(RED + 'R26-31-Large Sword Whooshes.wav', (5.86, 6.25), (7.80, 8.18), (9.86, 10.24), (11.82, 12.20),
                   (13.74, 14.12), (17.70, 18.10))
SWORDS = cuts(RED + 'R26-29-Sword Whooshes.wav', (5.45, 5.95), (7.0, 7.45), (8.88, 9.25), (10.68, 11.05), (12.5, 12.9))
METAL_HITS = each(JC + 'Single_Fantasy SFX Pack Vol 1_Heavy Sword_Hit_Metal_#.wav', ('01', '02', '03'))
TORCH = cuts(RED + 'R27-33-Torch Pulled Back and Forth.wav', (1.39, 2.74), (5.86, 7.18), (9.60, 10.96), (3.80, 4.42))
QUICK_TORCH = cuts(FS + 'fire/426206_by_Torch-Swinging-Quickly-1.wav', (0.08, 0.50), (3.18, 3.60))
CRACKLE = cuts(FS + 'fire/418274_cc0_Fire-Wood-Crackle-Dry.wav', (0.0, 2.2), (4.0, 6.2), (8.0, 10.2), (12.0, 14.2))
HEAVY_CRACKLE = film('FIREBurn_Heavy fire crackle')
DEBRIS = each(ROCKS + 'bfh1_rock_falling_0#.ogg', (1, 3, 9, 2)) + [ROCKS + 'bfh1_rock_breaking_01.ogg']
STONE_FALLS = cuts(film('ROCKCrsh_Heavy stone falling onto stone'), (0.18, 0.95), (2.60, 3.30), (4.50, 5.30),
                   (6.62, 7.62), (8.22, 9.22))
BIG_HITS = each(HITS + 'hit#.mp3.flac', (21, 22, 24, 35, 37))
BODY_HITS = each(HITS + 'hit#.mp3.flac', (23, 25, 36, 20, 34))
PUNCHY = FS + 'explosion/251759_cc0_BOOMING-PUNCHY-EXPLOSION-close-big-SCHOEPS-MK41.wav'
IGNITE = [FS + 'fire/386379_cc0_Torch-Ignite-flame-on.wav', FS + 'fire/386163_cc0_Gas-furnace-Ignition-tight.wav']
SLASHES = each('oga-fleshy-fight-sounds/fleshy_fight_sounds/sword-#.wav', ('1a', 'arm-2a', '1b', 'arm-2b'))
RINGS = cuts(RED + 'R27-03-Large Sword Rings.wav', (2.56, 4.2), (5.36, 7.0), (20.28, 22.0), (37.68, 39.3))
GONG = FS + 'metal/411574_by_Alto-Gong-Metal-Hit-B-H6-XY.wav'
CLASHES = each(WEAPONS + 'sword-knife-clash-#.wav', ('04', '06', '10', '41'))
ANVIL = FS + 'metal/386111_cc0_Anvil-Lokomo-125-kg-Hammer-on-3mm-steel-1-time.wav'
HORN = FS + 'metal/386102_cc0_Anvil-Lokomo-A-100-kg-Hammer-on-horn-1-time.wav'
SCRAPES = FS + 'rock/340608_cc0_Steel-Disk-Scraping-Concrete-2.wav'
DRAWS = cuts(RED + 'R26-24-Drawing Sword from Sheath.wav', (3.87, 4.66), (10.16, 11.0), (6.75, 7.34))
CHAIN = each('oga-rpg-sound-pack/rpg_sound_pack/RPG Sound Pack/inventory/#.wav',
             ('chainmail1', 'chainmail2', 'armor-light'))

BOW_SHOTS = each(JC + 'Single_Fantasy SFX Pack Vol 1_Bow_Arrow_Shoot_#.wav', ('01', '02'))
FLY_BYS = cuts(FS + 'bow/394004_cc0_Arrows-Fly-By.wav', (0.14, 0.36), (0.36, 0.62), (0.78, 1.08), (1.20, 1.44),
               (1.44, 1.72))
ICE_HITS = each(JC + 'Single_Fantasy SFX Pack Vol 1_Ice Shard  Projectile_Impact_#.wav', ('01', '02', '03'))
GLASS_D6 = FS + 'gapfill/255648_cc0_Wine-Glass-Hit-D6.wav'
GLASS_HUM = FS + 'gapfill/256222_cc0_Wine-Glass-Sustained-Note-Bb3.wav'  # a D at 1.26 times its speed, an A at 1.888
CHIMES_UP = (FS + 'gapfill/414559_by_Bar-Chimes-Sweep-Up.wav', (0.9, 4.5))
CHIMES_DOWN = (FS + 'gapfill/414558_by_Bar-Chimes-Sweep-Down.wav', (0.5, 5.0))

ROARS = cuts(film('CREAMnstr_Monster Growls and roars; slowed animal growl'), (20.45, 23.95), (26.93, 30.0),
             (56.26, 59.5), (1.05, 3.9))
TREX = (FS + 'dragon/96223_by_Trex-roar.wav', (0.38, 4.6))
CHEST_ROAR = ('oga-cc0-deep-monster-roar/monster_roar.wav', (0.15, 7.0))
BLOCKS = cuts(FS + 'impact/93959_by_Concrete-block-hitting-the-ground.wav', (1.08, 1.7), (10.55, 11.2), (12.68, 13.4),
              (17.14, 18.0), (19.74, 20.5), (6.2, 6.9), (14.86, 15.5))
FLAPS = each(FS + 'wing/#.wav', ('244976_cc0_Wing-Flap-Flag-Flapping-4a', '244977_cc0_Wing-Flap-Flag-Flapping-3a',
                                 '244978_cc0_Wing-Flap-Flag-Flapping-2a', '244979_cc0_Wing-Flap-Flag-Flapping-1a'))
BIRD_BEATS = cuts(film('CREAAvian_Giant fantasy bird wings flapping'), (0.05, 0.85), (0.85, 1.75), (2.15, 3.1), (3.2, 4.1))
LOW_WHOOSHES = [FS + 'whoosh/60002_cc0_Swoosh-15-Windy.wav', FS + 'whoosh/60007_cc0_Swipe-Whoosh.wav',
                FS + 'whoosh/59992_cc0_Swosh-Sword-Swing.wav', FS + 'whoosh/60013_cc0_Clean-Whoosh-Sound.wav']
BLASTS = [FS + 'explosion/245372_cc0_HQ-Explosion.wav', FS + 'fire/421881_by_Designed-Fire-Impacts-Complex.wav',
          PUNCHY]

# the hall the fight is in: stone, wide, open to the sky
HALL = (1.1, -17.0, 3500)
WIDE_HALL = (1.8, -14.0, 3000)


SOUNDS = {

    # ---- the blade: a slab of steel with embers in it

    # one-handed speed, two-handed weight: loudest .10 s in, gone by .45
    'blade.swing_light': Sound([
        S(HEAVY_SWINGS, at=0.10, peak=True, pitch=0.94),
        S(LARGE_SWORD, at=0.10, peak=True, gain=-5, pitch=0.8, hp=180),
        S(QUICK_TORCH, at=0.12, peak=True, gain=-13, hp=120),
        Air(0.4, [(0, 700), (0.1, 3800), (0.4, 900)], gain=-19, env=[(0, -24), (0.1, 0), (0.3, -30)]),
    ], variations=4, loud=-13.5, pitches=(0.94,), reach=24),

    # the full round of the blade: loudest .13 s in, .7 long
    'blade.swing_wide': Sound([
        S(HEAVY_SWINGS, at=0.13, peak=True, pitch=0.68),
        S(LARGE_SWORD, at=0.12, peak=True, gain=-5, pitch=0.6, hp=120),
        S(TORCH[:3], at=0.17, peak=True, gain=-10, pitch=1.25, hp=120),
        Air(0.7, [(0, 500), (0.13, 2600), (0.65, 500)], gain=-18, env=[(0, -26), (0.13, 0), (0.55, -30)]),
    ], variations=3, loud=-12.5, pitches=(0.93,), reach=28),

    # once round and round again: at .14 and .40
    'blade.swing_spin': Sound([
        S(HEAVY_SWINGS, at=0.14, peak=True, gain=-1, pitch=0.86, env=[(0, 0), (0.25, 0), (0.42, -30)]),
        S(HEAVY_SWINGS[1:] + HEAVY_SWINGS[:1], at=0.40, peak=True, pitch=0.76),
        S(LARGE_SWORD, at=0.14, peak=True, gain=-6, pitch=0.74, hp=120),
        S(LARGE_SWORD[2:], at=0.40, peak=True, gain=-6, pitch=0.64, hp=120),
        S(TORCH[:3], at=0.32, peak=True, gain=-11, hp=120),
    ], variations=3, loud=-12.5, reach=28),

    # two hands and the whole back: loudest .13 s in, .9 long
    'blade.swing_heavy': Sound([
        S(HEAVY_SWINGS, at=0.13, peak=True, pitch=0.52),
        S(FS + 'whoosh/425704_cc0_Woosh-Low-Short-01.wav', at=0.13, peak=True, gain=-5, pitch=0.9),
        S(LARGE_SWORD, at=0.12, peak=True, gain=-6, pitch=0.45, hp=100),
        S(TORCH[:3], at=0.17, peak=True, gain=-8, hp=100),
        Air(0.9, [(0, 350), (0.13, 1800), (0.8, 300)], gain=-18, env=[(0, -26), (0.13, 0), (0.75, -30)]),
    ], variations=3, loud=-11.5, reach=32),

    # steel first, then the weight, then the stones, then the embers
    'blade.slam': Sound([
        S(METAL_HITS, strike=True, gain=-6, pitch=0.7, lp=6500),
        S(BIG_HITS, strike=True, at=0.005),
        S(PUNCHY, strike=True, at=0.012, gain=-3, pitch=0.85, lp=3500, env=[(0, 0), (0.6, -4), (1.6, -40)]),
        Sub(110, 36, 0.8, gain=-4),
        S(STONE_FALLS, strike=True, at=0.05, gain=-7, pitch=0.8),
        S(DEBRIS, at=0.22, gain=-12),
        S(DEBRIS[2:] + DEBRIS[:2], at=0.45, gain=-16, pitch=0.85),
        S(CRACKLE, at=0.15, gain=-18, hp=1200, env=[(0, 0), (1.0, -6), (1.8, -40)]),
    ], variations=3, loud=-9.0, space=HALL, reach=40),

    # into a body: the thump, the cut, the steel
    'blade.hit': Sound([
        S(BODY_HITS, strike=True, lp=9000, env=[(0, 0), (0.12, 0), (0.5, -40)]),
        S(SLASHES, strike=True, gain=-4, hp=150),
        S(each(WET + 'Wet Break #.wav', (2, 4, 8, 3, 7)), strike=True, at=0.02, gain=-9,
          env=[(0, 0), (0.15, -3), (0.4, -36)]),
        S(METAL_HITS, strike=True, gain=-12, pitch=0.8, env=[(0, 0), (0.12, -14), (0.3, -40)]),
        Sub(120, 55, 0.22, gain=-7),
    ], variations=4, loud=-11.0, pitches=(0.94,), reach=24),

    # through plate and bone
    'blade.hit_heavy': Sound([
        S(BIG_HITS, strike=True, env=[(0, 0), (0.2, 0), (0.8, -40)]),
        S(each(BONES + 'Deep Break #.wav', (1, 6, 2, 8)), strike=True, at=0.02, gain=-7),
        S(each(SPLATS + 'impactsplat0#.mp3.flac', (2, 3, 6, 8)), strike=True, at=0.01, gain=-7),
        S(SLASHES, strike=True, gain=-6, pitch=0.8),
        S(METAL_HITS, strike=True, gain=-10, pitch=0.62, env=[(0, 0), (0.3, -14), (0.6, -40)]),
        Sub(95, 38, 0.5, gain=-3),
    ], variations=4, loud=-9.5, reach=32, space=(0.7, -20.0, 3500)),

    # a second of the embers drawn into the blade; it can be stopped at any moment
    'blade.charge': Sound([
        Air(1.0, [(0, 260), (1.0, 2600)], width=1.6, gain=-4, env=[(0, -30), (0.5, -12), (1.0, 0)]),
        S(JC + 'Single_Fantasy SFX Pack Vol 1_Fireball_Buildup.wav', gain=-3, pitch=[(0, 0.8), (1.0, 1.25)],
          env=[(0, -8), (0.96, 0)]),
        S(FS + 'fire/244926_cc0_fire-whoosh.wav', reverse=True, at=0.97, peak=True, gain=-7, pitch=1.3, hp=110),
        S((HEAVY_CRACKLE, (2.0, 3.2)), gain=-13, hp=700, env=[(0, -20), (1.0, 0)]),
        Ring([(98, 0, 9), (147, -4, 9), (196.5, -8, 9)], 1.0, gain=-9, fade=(0.5, 0.03),
             pitch=[(0, 0.85), (1.0, 1.12)]),
    ], variations=1, loud=-15.0, bend=0, reach=24, out=0.02),

    # it has taken all it can: the ping and the flame that jumps up it
    'blade.charge_full': Sound([
        S(HORN, strike=True, gain=-5, pitch=1.12, env=[(0, 0), (1.3, -40)]),
        S(GONG, strike=True, gain=-4, pitch=1.19, env=[(0, 0), (1.5, -40)]),
        S(IGNITE[0], gain=-2),
        S(JC + 'Single_Fantasy SFX Pack Vol 1_Fireball Launch_01.wav', at=0.10, peak=True, gain=-5, pitch=1.2),
        Sub(140, 60, 0.25, gain=-8),
    ], variations=1, loud=-12.0, space=(0.9, -20.0, 5000), bend=0, reach=24),

    'blade.charge_loop': Sound([
        S((FS + 'fire/395883_cc0_flame-in-furnace.wav', (2.0, 9.0)), gain=-2, hp=60),
        S((HEAVY_CRACKLE, (1.0, 8.0)), gain=-8, hp=600),
        S((QUENDEL + 'Gregor Quendel - Designed Circuits - Free Sounds/Gregor Quendel - Designed Circuits - Hum 06.mp3',
           (1.5, 8.5)), gain=-11, pitch=1.5),
        S((QUENDEL + 'Gregor Quendel - Designed Circuits - Free Sounds/Gregor Quendel - Designed Circuits - Hum 06.mp3',
           (3.0, 9.5)), gain=-11, at=2.6, pitch=1.5),
    ], variations=1, loud=-22.0, looped=(4.0, 1.0), bend=0, reach=16),

    # what was held, let go into the swing
    'blade.release': Sound([
        S(HEAVY_SWINGS, at=0.10, peak=True, gain=-3, pitch=0.6),
        S(each(JC + 'Single_Fantasy SFX Pack Vol 1_Fireball Launch_#.wav', ('02', '03')), at=0.11, peak=True, gain=-1,
          pitch=0.9),
        S(FS + 'fire/421879_by_Designed-Fire-Swooshes-Bursts-evolving.wav', at=0.13, peak=True, gain=-5, pitch=1.3,
          env=[(0, 0), (0.8, -4), (1.8, -40)]),
        Sub(100, 45, 0.5, at=0.07, gain=-6),
    ], variations=2, loud=-10.5, space=HALL, reach=32),

    # the ground tearing open away from him: 1.6 s
    'blade.rift': Sound([
        S(BIG_HITS, strike=True, gain=-3),
        S(cuts(film('NATDAval_Boulders crashing down mountain [two speeds]'), (0.5, 3.0), (6.0, 8.5)), gain=-3,
          env=[(0, 0), (1.0, -3), (2.2, -40)]),
        S(cuts(film('NATDVolc_Volcano explosion with debris and lava; 3'), (0.10, 2.6), (8.9, 11.4)), at=0.04, gain=-4,
          env=[(0, 0), (1.2, -6), (2.4, -40)]),
        S(DEBRIS, at=0.35, gain=-11), S(DEBRIS[1:], at=0.65, gain=-12), S(DEBRIS[3:], at=0.95, gain=-14),
        Sub(75, 32, 1.4, gain=-3, attack=0.02),
        S(HEAVY_CRACKLE, at=0.3, gain=-15, hp=500, env=[(0, 0), (1.0, 0), (2.2, -40)]),
    ], variations=2, loud=-9.0, space=HALL, reach=40),

    # a cut that goes on without the blade: loudest .12 s in, and away
    'blade.eclipse_cast': Sound([
        S(HEAVY_SWINGS, at=0.12, peak=True, gain=-1, pitch=0.72),
        S(LARGE_SWORD, at=0.12, peak=True, gain=-4, pitch=0.62, hp=120),
        S(each(JC + 'Single_Fantasy SFX Pack Vol 1_Fireball Launch_#.wav', ('03', '01')), at=0.13, peak=True, gain=-5,
          pitch=0.72, env=[(0, 0), (0.7, -8), (1.3, -40)]),
        S(RINGS, strike=True, at=0.12, gain=-12, pitch=0.8, hp=500, env=[(0, 0), (1.2, -40)]),
        Air(1.1, [(0, 500), (0.12, 3200), (1.0, 260)], gain=-15, env=[(0, -26), (0.12, 0), (1.0, -30)]),
        Sub(120, 48, 0.4, at=0.09, gain=-6),
    ], variations=2, loud=-11.5, space=HALL, reach=32),

    # it stays in what it cut and goes round: .45 s
    'blade.eclipse_bites': Sound([
        S(SCRAPES, gain=-2, pitch=1.15, hp=300, env=[(0, -8), (0.05, 0), (0.35, -2), (0.55, -40)]),
        S(METAL_HITS, strike=True, gain=-8, pitch=1.2, env=[(0, 0), (0.2, -20), (0.4, -40)]),
        S(METAL_HITS[1:], strike=True, at=0.10, gain=-9, pitch=1.3, env=[(0, 0), (0.2, -20), (0.4, -40)]),
        S(METAL_HITS[2:], strike=True, at=0.20, gain=-9, pitch=1.25, env=[(0, 0), (0.2, -20), (0.4, -40)]),
        S(CRACKLE, gain=-13, hp=1200, env=[(0, 0), (0.35, 0), (0.6, -40)]),
        Air(0.5, [(0, 1800), (0.4, 3600)], gain=-16, env=[(0, -12), (0.1, 0), (0.45, -30)]),
    ], variations=2, loud=-15.0, reach=24),

    # the light goes out: struck, then hollow, and the embers of it
    'blade.eclipse': Sound([
        S(BIG_HITS, strike=True, gain=-1),
        S(METAL_HITS, strike=True, gain=-6, pitch=0.6, lp=6000),
        S(PUNCHY, strike=True, at=0.02, gain=-2, pitch=0.7, lp=2600, env=[(0, 0), (0.5, -4), (1.6, -40)]),
        S(GONG, strike=True, at=0.02, gain=-7, pitch=0.42, env=[(0, 0), (1.0, -8), (2.4, -40)]),
        S(FS + 'fire/244926_cc0_fire-whoosh.wav', reverse=True, at=0.62, peak=True, gain=-9, pitch=0.8, hp=90),
        Sub(120, 28, 1.3, gain=-2),
        S(HEAVY_CRACKLE, at=0.25, gain=-17, hp=900, env=[(0, 0), (0.8, -4), (1.8, -40)]),
    ], variations=2, loud=-8.5, space=WIDE_HALL, reach=48),

    'blade.guard_up': Sound([
        S(CHAIN, gain=-6),
        S(cuts(RED + 'R27-01-Large Sword Stab and Slide.wav', (18.16, 18.72), (25.5, 26.05), (21.85, 22.42)), gain=0,
          pitch=0.75, lp=7000),
        S(WEAPONS + 'seax-sheathe-02.wav', at=0.14, gain=-3),
    ], variations=2, loud=-20.0, reach=16),

    # caught on the flat of the blade: it does not ring, his arms take it
    'blade.guard_hit': Sound([
        S(METAL_HITS, strike=True, pitch=0.78, env=[(0, 0), (0.4, -12), (0.8, -40)]),
        S(cuts(RED + 'R26-33-Single Large Sword Hits.wav', (0.73, 1.45), (14.24, 14.95), (27.47, 28.2)), strike=True,
          gain=-6, pitch=0.6),
        S(BODY_HITS, strike=True, gain=-4, lp=1500, env=[(0, 0), (0.1, 0), (0.45, -40)]),
        Sub(130, 60, 0.25, gain=-6),
    ], variations=3, loud=-10.0, pitches=(0.93,), space=(0.6, -20.0, 4000), reach=32),

    # turned aside: a hard bright strike that goes on singing
    'blade.parry': Sound([
        S(METAL_HITS, strike=True, gain=-1, pitch=1.05),
        S(ANVIL, strike=True, gain=-7, pitch=1.2, env=[(0, 0), (0.6, -14), (1.6, -40)]),
        S(CLASHES, strike=True, gain=-8, pitch=0.8, env=[(0, 0), (1.2, -12), (2.0, -40)]),
        S(GONG, strike=True, gain=-5, pitch=1.5, env=[(0, 0), (0.8, -6), (2.2, -40)]),
        S(HITS + 'hit25.mp3.flac', strike=True, gain=-7, lp=900, env=[(0, 0), (0.08, 0), (0.35, -40)]),
        Sub(160, 70, 0.18, gain=-9),
    ], variations=2, loud=-8.5, space=(1.3, -18.0, 6000), bend=0.25, reach=40),

    # the blow that answers it
    'blade.riposte': Sound([
        S(HEAVY_SWINGS, at=0.0, gain=-7, pitch=0.8),
        S(BIG_HITS, strike=True, at=0.13, env=[(0, 0), (0.2, 0), (0.8, -40)]),
        S(SLASHES, strike=True, at=0.13, gain=-3, pitch=0.8),
        S(each(BONES + 'Deep Break #.wav', (6, 1)), strike=True, at=0.15, gain=-6),
        S(IGNITE[0], at=0.14, gain=-5),
        S(RINGS, strike=True, at=0.13, gain=-10, hp=400, env=[(0, 0), (1.4, -40)]),
        Sub(105, 40, 0.5, at=0.13, gain=-3),
    ], variations=2, loud=-9.0, space=HALL, reach=32),

    'blade.dash': Sound([
        S([FS + 'whoosh/395019_cc0_Long-Medium-Swish.wav', FS + 'whoosh/60002_cc0_Swoosh-15-Windy.wav',
           FS + 'whoosh/60013_cc0_Clean-Whoosh-Sound.wav'], at=0.11, peak=True, gain=-1, pitch=0.85),
        S(TORCH[:3], at=0.16, peak=True, gain=-6, pitch=1.3, hp=150),
        S(CHAIN, gain=-9), S(CRACKLE, at=0.1, gain=-20, hp=1500, env=[(0, 0), (0.5, -30)]),
    ], variations=3, loud=-15.0, reach=20),

    'blade.equip': Sound([
        S(DRAWS, gain=0, pitch=0.7),
        S(RINGS, strike=True, at=0.34, gain=-6, pitch=0.8, hp=400, env=[(0, 0), (0.6, -8), (1.6, -40)]),
        S(IGNITE[0], at=0.34, gain=-7),
        S(CHAIN, at=0.03, gain=-10),
    ], variations=2, loud=-16.0, reach=16),

    # its point on the stones behind him: grinding, never twice the same
    'blade.drag_loop': Sound([
        S((SCRAPES, (0.35, 3.3)), gain=-3, pitch=0.62, lp=5000, eq=((900, 5, 1.6),)),
        S((SCRAPES, (0.6, 3.2)), at=3.9, gain=-3, pitch=0.6, lp=5000, eq=((900, 5, 1.6),), fade=(0.5, 0.3)),
        S((RED + 'R16-43-Metal Rattling and Dragging.wav', (9.0, 16.0)), gain=-4, pitch=0.9, fade=(0.2, 0.3)),
        S((RED + 'G43-08-Large Rock Rolls Down Hill.wav', (4.0, 11.0)), gain=-12, fade=(0.2, 0.3)),
    ], variations=1, loud=-25.0, looped=(5.0, 1.0), bend=0, reach=16),

    # ---- the bow: wood and string, and starlight that answers in D

    # drawn in full .90 s in
    'bow.draw': Sound([
        S(each(JC + 'Single_Fantasy SFX Pack Vol 1_Bow_Arrow_Draw_#.wav', ('01', '02')), gain=0),
        S(cuts(WEAPONS + 'sheath-squeeze-04.wav', (0.05, 0.65), (0.75, 1.35)), at=0.15, gain=-8, pitch=0.7, lp=5000),
        S((GLASS_HUM, (6.0, 8.0)), gain=-9, pitch=[(0, 0.95), (0.9, 1.26)], env=[(0, -26), (0.9, 0), (1.05, -40)]),
        S(cuts(FS + 'magic/422073_by_space-chimes-dust-01.wav', (0.4, 1.4), (1.6, 2.6)), gain=-15,
          env=[(0, -20), (0.9, 0), (1.0, -30)]),
    ], variations=2, loud=-19.0, bend=0.2, reach=16),

    # the star in it lights: now
    'bow.draw_full': Sound([
        S(GLASS_D6, gain=-2, lp=7000, env=[(0, 0), (1.0, -40)]),
        S(GLASS_D6, gain=-2, pitch=0.5, lp=7000, env=[(0, 0), (1.0, -40)]),
        S(GLASS_D6, at=0.03, gain=-8, pitch=0.749, env=[(0, 0), (1.0, -40)]),
        S('oga-shimmer-glitter-magic/shimmer_1.flac', gain=-11),
        S(JC + 'Single_Fantasy SFX Pack Vol 1_Bow_Arrow_Draw_02.wav', gain=-9, env=[(0, 0), (0.15, -40)]),
    ], variations=1, loud=-16.0, bend=0, space=(0.8, -20.0, 7000), reach=16),

    'bow.hold': Sound([
        S((GLASS_HUM, (4.5, 11.5)), gain=0, pitch=1.26),
        S((GLASS_HUM, (6.0, 13.0)), gain=-6, pitch=1.888),
        S(cuts(FS + 'magic/422070_by_space-chimes-dust-07.wav', (0.1, 6.0)), gain=-14, fade=(0.5, 0.8)),
        Air(6.5, [(0, 2400), (3, 3000), (6.5, 2400)], gain=-22),
    ], variations=1, loud=-27.0, looped=(4.0, 1.0), bend=0, reach=12),

    # shot after shot, .42 s apart
    'bow.loose_light': Sound([
        S(BOW_SHOTS, strike=True, at=0.01, gain=0),
        S([FS + 'bow/394178_cc0_Longbow-Release-1.wav', FS + 'bow/394185_cc0_Arrow-Loose.wav'], strike=True, at=0.01,
          gain=-5),
        S(FLY_BYS, at=0.06, peak=True, gain=-8, pitch=1.1),
        S(cuts(FS + 'magic/422076_by_space-chimes-dust-04.wav', (0.0, 0.5), (0.9, 1.4), (2.1, 2.6)), at=0.02, gain=-12,
          env=[(0, 0), (0.45, -30)]),
        Sub(170, 90, 0.12, gain=-9),
    ], variations=4, loud=-14.5, pitches=(1.05,), reach=24),

    'bow.loose_heavy': Sound([
        S(BOW_SHOTS, strike=True, at=0.01, gain=0, pitch=0.8),
        S(FS + 'bow/394178_cc0_Longbow-Release-1.wav', strike=True, at=0.01, gain=-4, pitch=0.8),
        S(each(JC + 'Single_Fantasy SFX Pack Vol 1_Ice Shard Projectile_Launch_#.wav', ('01', '02', '03')), at=0.0,
          gain=-5, pitch=1.1, env=[(0, 0), (0.5, -6), (1.3, -40)]),
        S(cuts(film('WEAPArro_Five arrows whoosh by'), (1.30, 1.75), (3.54, 3.92), (4.87, 5.25)), at=0.12, peak=True,
          gain=-5, pitch=0.8),
        Sub(130, 48, 0.4, gain=-3),
    ], variations=3, loud=-12.0, space=HALL, reach=32),

    # let go in the moment it lit
    'bow.loose_perfect': Sound([
        S(BOW_SHOTS, strike=True, at=0.01, gain=-1, pitch=0.75),
        S(FS + 'bow/394178_cc0_Longbow-Release-1.wav', strike=True, at=0.01, gain=-5, pitch=0.75),
        S(each(JC + 'Single_Fantasy SFX Pack Vol 1_Electric Spell_Launch_#.wav', ('01', '03')), at=0.10, peak=True,
          gain=-6, lp=9000),
        S(GLASS_D6, at=0.01, gain=-6, env=[(0, 0), (1.4, -40)]),
        S(GLASS_D6, at=0.03, gain=-9, pitch=1.26, env=[(0, 0), (1.2, -40)]),
        S(GLASS_D6, at=0.05, gain=-10, pitch=1.498, env=[(0, 0), (1.2, -40)]),
        S(CHIMES_UP, at=0.05, gain=-13, pitch=1.4, env=[(0, 0), (0.5, 0), (1.5, -40)]),
        Sub(140, 42, 0.55, gain=-1),
    ], variations=2, loud=-10.5, space=HALL, bend=0.1, reach=40),

    # the arrow going by, heard from it
    'bow.fly': Sound([
        S(FLY_BYS, at=0.14, peak=True, gain=0, pitch=0.8),
        S(cuts(FS + 'magic/422077_by_space-chimes-dust-08.wav', (0.2, 0.9), (1.2, 1.9), (2.4, 3.1)), gain=-12),
        Air(0.6, [(0, 3500), (0.14, 2400), (0.6, 900)], gain=-9, env=[(0, -20), (0.14, 0), (0.6, -36)]),
    ], variations=3, loud=-18.0, reach=16),

    'bow.hit_flesh': Sound([
        S(each('oga-fleshy-fight-sounds/fleshy_fight_sounds/piercing-#.wav', ('1a', 'arm-2a', '1b', 'arm-2b')),
          strike=True, gain=-4),
        S([FS + 'bow/387478_by_Dart-Thud-1.wav', FS + 'bow/387479_by_Dart-Thud-3.wav'], strike=True, gain=0,
          env=[(0, 0), (0.05, 0), (0.3, -40)]),
        S(cuts(film('WEAPArro_Shooting person with arrow'), (4.5, 4.98), (7.54, 8.0)), strike=True, gain=-5),
        S(ICE_HITS, strike=True, gain=-14, pitch=1.3, env=[(0, 0), (0.4, -30)]),
    ], variations=4, loud=-14.0, pitches=(0.95,), reach=24),

    'bow.hit_stone': Sound([
        S(each(JC + 'Single_Fantasy SFX Pack Vol 1_Dagger_Hit_Metal_#.wav', ('01', '02', '03')), strike=True, gain=-4),
        S('oga-impact/qubodupImpact/qubodupImpact/qubodupImpactStone.flac', strike=True, gain=-3, pitch=1.3,
          env=[(0, 0), (0.25, -40)]),
        S(DEBRIS[:3], at=0.05, gain=-12),
        S(ICE_HITS, strike=True, gain=-11, pitch=1.4, env=[(0, 0), (0.6, -36)]),
    ], variations=3, loud=-15.0, reach=24),

    # a star breaking on it
    'bow.hit_heavy': Sound([
        S(BODY_HITS, strike=True, gain=0, env=[(0, 0), (0.12, 0), (0.6, -40)]),
        S(ICE_HITS, strike=True, gain=-3),
        S(each('oga-fleshy-fight-sounds/fleshy_fight_sounds/piercing-#.wav', ('arm-2a', 'arm-2b', '1a')), strike=True,
          gain=-6, pitch=0.8),
        S(each(JC + 'Single_Fantasy SFX Pack Vol 1_Electric Spell_Hit_#.wav', ('02', '03', '01')), strike=True, gain=-9),
        S(GLASS_D6, gain=-12, pitch=0.749, env=[(0, 0), (0.9, -40)]),
        Sub(120, 45, 0.45, gain=-2),
    ], variations=3, loud=-10.5, space=(0.8, -20.0, 6000), reach=32),

    'bow.dodge': Sound([
        S([FS + 'whoosh/60013_cc0_Clean-Whoosh-Sound.wav', FS + 'whoosh/60007_cc0_Swipe-Whoosh.wav',
           FS + 'whoosh/60004_cc0_Fast-Sword-Swing-Sound.wav'], at=0.10, peak=True, gain=0),
        S(JC + 'Single_Fantasy SFX Pack Vol 1_Teleport_In.wav', gain=-8, hp=250, pitch=1.3,
          env=[(0, 0), (0.5, -8), (0.9, -40)]),
        S(cuts(FS + 'magic/422073_by_space-chimes-dust-01.wav', (0.0, 0.8), (1.0, 1.8), (2.0, 2.8)), at=0.05, gain=-12,
          env=[(0, 0), (0.75, -36)]),
    ], variations=3, loud=-15.5, reach=20),

    # the world holding its breath round one who was not there to be hit
    'bow.perfect_dodge': Sound([
        S(JC + 'Single_Fantasy SFX Pack Vol 1_Teleport_Out.wav', gain=-3, pitch=0.7),
        S(GLASS_D6, gain=-6, pitch=0.749, env=[(0, 0), (1.8, -40)]),
        S(GLASS_D6, at=0.04, gain=-8, pitch=1.122, env=[(0, 0), (1.7, -40)]),
        S(CHIMES_UP, at=0.05, gain=-10, env=[(0, -4), (0.6, 0), (1.9, -40)]),
        Sub(90, 32, 1.1, gain=-1, attack=0.01),
        Air(1.2, [(0, 5000), (0.8, 500), (1.2, 300)], gain=-13, env=[(0, 0), (1.2, -36)]),
    ], variations=1, loud=-12.0, space=WIDE_HALL, bend=0, reach=32),

    # three stars taken onto one string
    'bow.hunt_draw': Sound([
        S(JC + 'Single_Fantasy SFX Pack Vol 1_Bow_Arrow_Draw_01.wav', gain=-4, pitch=0.9),
        S(JC + 'Single_Fantasy SFX Pack Vol 1_Ice Spell_Buildup.wav', gain=-2, pitch=1.15),
        S((GLASS_HUM, (6.0, 8.2)), gain=-5, pitch=[(0, 0.944), (1.0, 1.888)], env=[(0, -20), (1.0, 0), (1.15, -40)]),
        S(CHIMES_UP, gain=-11, pitch=1.2, env=[(0, -12), (0.9, 0), (1.2, -40)]),
    ], variations=1, loud=-16.0, bend=0, reach=24),

    'bow.hunt_loose': Sound([
        S(BOW_SHOTS, strike=True, at=0.01, gain=-2, pitch=0.7),
        S(BOW_SHOTS, strike=True, at=0.05, gain=-5, pitch=0.8), S(BOW_SHOTS, strike=True, at=0.09, gain=-6, pitch=0.9),
        S(each(JC + 'Single_Fantasy SFX Pack Vol 1_Ice Shard Projectile_Launch_#.wav', ('02', '03')), gain=-2,
          env=[(0, 0), (0.6, -4), (1.6, -40)]),
        S(film('FIREWhsh_Flare whoosh'), strike=True, gain=-6, pitch=1.4, env=[(0, 0), (0.9, -36)]),
        Sub(150, 40, 0.6, gain=-1),
    ], variations=2, loud=-10.5, space=HALL, reach=40),

    # one becoming many, on the way
    'bow.hunt_split': Sound([
        S(ICE_HITS, strike=True, gain=0, pitch=1.25),
        S(cuts(FS + 'magic/422071_by_space-chimes-2-03.wav', (0.0, 1.4), (1.0, 2.4)), gain=-6, pitch=1.1,
          env=[(0, 0), (1.2, -36)]),
        S(JC + 'Single_Fantasy SFX Pack Vol 1_Electric Spell_Launch_02.wav', at=0.08, peak=True, gain=-7, pitch=1.2),
        Sub(200, 80, 0.25, gain=-7),
    ], variations=2, loud=-13.0, space=HALL, reach=40),

    # many of them, one after the other
    'bow.hunt_hit': Sound([
        S(ICE_HITS, strike=True, gain=-2, pitch=1.1, env=[(0, 0), (0.25, -6), (0.7, -40)]),
        S(BODY_HITS, strike=True, gain=-2, pitch=1.15, env=[(0, 0), (0.06, 0), (0.3, -40)]),
        S(each('oga-fleshy-fight-sounds/fleshy_fight_sounds/piercing-#.wav', ('1b', 'arm-2b', '1a', 'arm-2a')),
          strike=True, gain=-5),
        S(GLASS_D6, gain=-13, pitch=1.498, env=[(0, 0), (0.4, -40)]),
    ], variations=4, loud=-13.0, pitches=(1.06, 0.94), reach=32),

    # an arrow sent straight up
    'bow.rain_cast': Sound([
        S(BOW_SHOTS, strike=True, at=0.01, gain=0, pitch=0.7),
        S(FS + 'bow/394178_cc0_Longbow-Release-1.wav', strike=True, at=0.01, gain=-4, pitch=0.7),
        Air(1.6, [(0, 900), (1.4, 5200), (1.6, 6000)], width=0.7, gain=-6, env=[(0, -8), (0.15, 0), (1.6, -36)]),
        S(CHIMES_UP, at=0.05, gain=-7, pitch=1.2, env=[(0, 0), (0.8, 0), (1.9, -40)]),
        S(JC + 'Single_Fantasy SFX Pack Vol 1_Magic Shield_Activation_01.wav', at=0.12, peak=True, gain=-6, pitch=1.4,
          env=[(0, 0), (1.8, -40)]),
        Sub(150, 45, 0.5, gain=-2),
    ], variations=1, loud=-11.0, space=WIDE_HALL, bend=0, reach=48),

    # the sky over them opening
    'bow.rain_open': Sound([
        S(QUENDEL + 'Gregor Quendel - Designed Sci-Fi - Free Sounds/02_Effects/'
          'Gregor Quendel - Designed Sci-Fi - Summon_01.mp3', gain=0),
        S((film('DSGNRmbl_Background ominous rumble; loopable'), (0.0, 4.2)), gain=-3,
          env=[(0, -20), (1.0, 0), (3.0, 0), (4.0, -36)]),
        S((FS + 'gapfill/394226_cc0_Haaaa-Epiphany-Choir.wav', (0.4, 4.0)), at=0.3, gain=-2, pitch=1.122),
        S((FS + 'magic/422066_by_space-chimes-01.wav', (0.0, 5.0)), at=0.2, gain=-7,
          env=[(0, 0), (3.0, 0), (4.4, -36)]),
        Sub(48, 34, 3.0, gain=-3, attack=0.6),
    ], variations=1, loud=-12.0, space=WIDE_HALL, bend=0, reach=64),

    # one of very many falling
    'bow.rain_arrow': Sound([
        Air(0.7, [(0, 6500), (0.55, 1600), (0.7, 1300)], width=0.8, gain=0, env=[(0, -26), (0.5, 0), (0.7, -30)]),
        S(FLY_BYS, at=0.50, peak=True, gain=-4),
        S(cuts(FS + 'magic/422074_by_space-chimes-dust-06.wav', (0.0, 0.7), (1.0, 1.7), (2.0, 2.7), (3.0, 3.7)),
          gain=-10),
    ], variations=4, loud=-19.0, pitches=(1.1, 0.9), reach=32),

    'bow.rain_land': Sound([
        S('oga-impact/qubodupImpact/qubodupImpact/qubodupImpactStone.flac', strike=True, gain=-2,
          env=[(0, 0), (0.3, -40)]),
        S(ICE_HITS, strike=True, gain=-2, pitch=1.15, env=[(0, 0), (0.8, -36)]),
        S(DEBRIS, at=0.04, gain=-12),
        Sub(140, 60, 0.2, gain=-5),
    ], variations=4, loud=-15.0, pitches=(1.08, 0.93), reach=32),

    # the one great one coming down: it lands 1.2 s in, and rain_verdict is what it lands with
    'bow.rain_spear': Sound([
        Air(1.25, [(0, 5000), (1.2, 380)], width=1.0, gain=-1, env=[(0, -26), (1.1, 0), (1.25, -24)]),
        S(FS + 'fire/421882_by_Designed-Fire-Swooshes-Blowing-sizzling.wav', gain=-6, hp=200, pitch=1.2,
          env=[(0, -20), (1.1, 0), (1.25, -30)]),
        S(CHIMES_UP, gain=-8, reverse=True, env=[(0, -10), (1.15, 0), (1.25, -30)]),
        S((film('DSGNRmbl_Background ominous rumble; loopable'), (0.0, 1.35)), gain=-5,
          env=[(0, -20), (1.1, 0), (1.25, -30)]),
    ], variations=1, loud=-11.0, bend=0, reach=64),

    'bow.rain_verdict': Sound([
        S((FS + 'explosion/413220_cc0_Energy-explosion-1.wav', (1.95, 5.9)), gain=0, env=[(0, 0), (1.5, -6), (3.8, -40)]),
        S((FS + 'thunder/195738_cc0_thunderclap-unprocessed.wav', (0.5, 3.5)), gain=-6,
          env=[(0, 0), (0.6, -8), (2.8, -40)]),
        S(BIG_HITS, strike=True, gain=-2),
        S(ICE_HITS, strike=True, gain=-5, pitch=0.8),
        S((FS + 'gapfill/394226_cc0_Haaaa-Epiphany-Choir.wav', (0.5, 4.0)), at=0.08, gain=-6, pitch=1.122),
        S(CHIMES_DOWN, at=0.15, gain=-9, env=[(0, 0), (1.5, -6), (3.5, -40)]),
        S(DEBRIS, at=0.5, gain=-14), S(DEBRIS[2:], at=0.9, gain=-16),
        Sub(100, 28, 1.6, gain=0),
    ], variations=1, loud=-7.5, space=WIDE_HALL, bend=0, reach=80),

    'bow.equip': Sound([
        S(WEAPONS + 'arrow-grab-from-quiver-01.wav', gain=0),
        S(cuts(WEAPONS + 'sheath-squeeze-06.wav', (0.1, 0.9), (1.3, 2.1)), at=0.08, gain=-7),
        S('oga-shimmer-glitter-magic/shimmer_1.flac', at=0.25, gain=-5, pitch=0.8),
        S(GLASS_D6, at=0.28, gain=-10, pitch=0.749, env=[(0, 0), (0.9, -40)]),
    ], variations=2, loud=-17.0, bend=0.2, reach=16),

    # the string slack, no star to answer
    'bow.deny': Sound([
        S(BOW_SHOTS, strike=True, gain=-4, pitch=0.6, lp=1200),
        S(KENNEY + 'back_002.ogg', gain=0, pitch=0.8),
        Ring([(147, 0, 0.25), (155, -4, 0.2)], 0.25, gain=-7),
    ], variations=1, loud=-20.0, bend=0, reach=12),

    # ---- the body

    'player.exhausted': Sound([
        S(cuts(NOX + 'Voices_Essentials_NOX_SOUND/Voice_Essential_Male/Voice_Male_Breath/'
               'Voice_Male_V2_Breath_Mouth_Moderate_Sequence_Mono_01.wav', (0.0, 2.6), (5.0, 7.6)), hp=120,
          env=[(0, 0), (1.9, 0), (2.6, -30)]),
        S('oga-heartbeat-sounds/heartbeat_fast_0.wav', at=0.05, gain=-7),
    ], variations=2, loud=-21.0, bend=0.2, reach=12),

    'player.deny': Sound([
        S(KENNEY + 'back_002.ogg', gain=0, pitch=0.8),
        S(CHAIN[2], gain=-9, lp=3500, env=[(0, 0), (0.18, -30)]),
        Sub(150, 90, 0.10, gain=-6),
    ], variations=1, loud=-20.0, bend=0, reach=12),

    # a blow that takes a good part of all the player has. No voice: it is not for the example to say whose it would be,
    # and Minecraft's own is heard with it
    'player.hurt_heavy': Sound([
        S(each(HITS + 'hit#.mp3.flac', ('02', '07', '08')), strike=True),
        S(CHAIN, strike=True, gain=-7, pitch=0.85),
        S(HORROR + 'Stab_Knife_02.wav', strike=True, gain=-14),
        Sub(110, 45, 0.35, gain=-4),
    ], variations=3, loud=-12.0, bend=0.3, reach=20),

    # ---- the dragon. Its voice is several beasts at once: a chest under it, a throat, and breath on top. Heard from
    # all over its ground: a sound fades to nothing over its reach, and the ground is forty blocks across.

    # at whoever stands before it: 2.6 s
    'dragon.roar': Sound([
        S(ROARS, gain=0, pitch=0.80, drive=4, env=[(0, 0), (1.5, -1), (2.9, -40)]),
        S(TREX, gain=-2, pitch=0.86, env=[(0, 0), (1.8, -3), (2.7, -40)]),
        S(CHEST_ROAR, gain=-3, pitch=0.95, env=[(0, 0), (1.5, -4), (2.7, -40)]),
        S(cuts(FANTASY + 'Dragon_Growl_01.wav', (0.1, 2.9)), gain=-4, hp=1500, fade=(0.1, 0.9)),
    ], variations=3, loud=-8.0, space=WIDE_HALL, bend=0.6, reach=64),

    # the whole of its voice: 5 s
    'dragon.roar_great': Sound([
        S(TREX, gain=0, pitch=[(0, 0.72), (0.6, 0.66), (4.0, 0.52)], drive=4, env=[(0, 0), (3.0, -3), (5.2, -40)]),
        S(CHEST_ROAR, gain=-1, pitch=0.72, env=[(0, 0), (3.0, -4), (5.4, -40)]),
        S((film('CREADrgn_Dragon screams (slowed horses_)'), (100.5, 105.1)), at=0.12, gain=-5, pitch=0.92,
          fade=(0.2, 0.8)),
        S((FS + 'dragon/427414_by_Dinosaur-Dragon-Growls.wav', (6.9, 9.6)), at=0.05, gain=-5, pitch=0.62,
          fade=(0.1, 1.2)),
        S(FS + 'dragon/334474_by_Dragon-Growl-03-Close.wav', gain=-9, pitch=0.7, hp=1400, fade=(0.1, 1.0)),
    ], variations=1, loud=-7.5, space=(2.6, -12.0, 3200), bend=0, reach=80),

    # what it is once it burns: higher, hoarser, longer in the throat: 3.4 s
    'dragon.roar_fury': Sound([
        S([HORROR + 'Monster_02.wav', HORROR + 'Monster_04.wav'], gain=-1, pitch=0.68, lp=7000),
        S(TREX, gain=0, pitch=0.80, drive=6, env=[(0, 0), (2.6, -4), (3.6, -40)]),
        S(cuts(film('CREADrgn_Dragon screams (slowed horses_)'), (90.9, 93.3), (9.05, 11.35)), at=0.08, gain=-4,
          pitch=0.78),
        S(CHEST_ROAR, gain=-3, pitch=0.85, env=[(0, 0), (2.4, -4), (3.6, -40)]),
        S(FS + 'fire/323496_cc0_Dragon-Breathing-Fire.wav', gain=-9, hp=600, env=[(0, 0), (2.0, -4), (3.4, -40)]),
    ], variations=2, loud=-7.5, space=WIDE_HALL, bend=0.4, reach=80),

    # before a blow: 1.4 s
    'dragon.growl': Sound([
        S(cuts(FS + 'dragon/334474_by_Dragon-Growl-03-Close.wav', (0.05, 1.5), (1.0, 2.5)), gain=0, pitch=0.92,
          fade=(0.05, 0.4)),
        S(cuts(film('CREADino_Mastodon growls; dinosaur'), (3.76, 5.11), (5.79, 7.02), (0.4, 1.9)), gain=-3, pitch=0.85,
          fade=(0.04, 0.4)),
        S(cuts(FS + 'dragon/427414_by_Dinosaur-Dragon-Growls.wav', (0.2, 1.5), (5.55, 6.6)), gain=-3, pitch=0.9,
          fade=(0.05, 0.5)),
        S(cuts(FS + 'dragon/157890_cc0_Angry-Growl.wav', (0.2, 1.3), (2.25, 3.4), (3.9, 5.1)), gain=-8, pitch=0.8),
    ], variations=4, loud=-11.0, space=HALL, bend=0.8, reach=48),

    # its lips drawn back at them: 1.7 s
    'dragon.snarl': Sound([
        S([HORROR + 'Monster_06.wav', HORROR + 'Monster_01.wav'], gain=-3, pitch=0.62, lp=7500,
          env=[(0, 0), (1.0, -3), (1.9, -40)]),
        S(cuts(FS + 'dragon/326743_cc0_Beast-Roar-from-raw-to-finish.wav', (0.35, 1.5), (3.85, 5.2)), gain=-3,
          pitch=0.72, lp=6000),
        S(cuts(film('CREAMnstr_Monster Growls and roars; slowed animal growl'), (15.78, 17.76), (11.19, 13.44)),
          gain=0, pitch=0.9, env=[(0, 0), (1.0, -3), (1.9, -40)]),
        S(cuts(FS + 'dragon/427414_by_Dinosaur-Dragon-Growls.wav', (5.55, 6.9), (0.2, 1.6)), gain=-3, pitch=0.85),
        S(cuts(FANTASY + 'Dragon_Growl_00.wav', (0.1, 1.9)), gain=-7, hp=1500, fade=(0.02, 0.6)),
    ], variations=2, loud=-9.0, space=HALL, bend=0.5, reach=56),

    # to itself: 2.4 s
    'dragon.grumble': Sound([
        S(cuts(film('CREAMnstr_Deep throated growls of a big cat slowed'), (0.5, 3.4), (11.6, 14.6), (20.6, 23.4)),
          gain=0, pitch=0.92, fade=(0.3, 0.8)),
        S(cuts(FANTASY + 'Dragon_Growl_01.wav', (0.2, 2.6), (1.4, 4.0)), gain=-8, pitch=0.8, fade=(0.3, 0.8)),
        S(cuts(FS + 'dragon/400150_by_Monster-breathing-2.wav', (0.8, 3.4)), gain=-12, fade=(0.3, 0.6)),
    ], variations=3, loud=-14.0, space=HALL, bend=0.6, reach=40),

    # standing there: one breath, in and out
    'dragon.breathing': Sound([
        S(cuts(FS + 'dragon/400150_by_Monster-breathing-2.wav', (0.1, 4.3)), gain=0, pitch=0.85, fade=(0.5, 0.9)),
        S(cuts(film('CREAMnstr_Panther growl slowed down to create a monster'), (1.0, 4.6), (4.6, 8.2)), gain=-7,
          pitch=0.8, fade=(0.8, 1.2)),
    ], variations=2, loud=-24.0, bend=0.6, reach=32),

    # asleep: 3.6 s, and four seconds later again
    'dragon.sleep': Sound([
        S(cuts(film('CREAMnstr_Monster breathing and heartbeat; mystery'), (4.75, 8.0), (12.6, 15.8)), gain=0,
          pitch=0.92, lp=2500, fade=(0.5, 1.0)),
        S(cuts(FS + 'dragon/400150_by_Monster-breathing-2.wav', (0.5, 3.6)), gain=-6, pitch=0.8, fade=(0.5, 0.9)),
    ], variations=2, loud=-17.0, space=HALL, bend=0.5, reach=36),

    # the fire drawn in: .85 s, its end is where the fire starts
    'dragon.inhale': Sound([
        S((FS + 'dragon/423009_by_Dragon-Spit-Fire-1-WAV.wav', (0.05, 1.05)), gain=0, pitch=1.1,
          env=[(0, -10), (0.75, 0), (0.88, -30)]),
        Air(0.88, [(0, 500), (0.85, 3200)], width=1.5, gain=-3, env=[(0, -24), (0.8, 0), (0.88, -30)]),
        S(FS + 'fire/421879_by_Designed-Fire-Swooshes-Bursts-evolving.wav', reverse=True, at=0.82, peak=True, gain=-7,
          pitch=1.6),
    ], variations=1, loud=-13.0, bend=0.3, reach=48, out=0.02),

    # out it comes
    'dragon.breath_start': Sound([
        S(cuts(film('FIREBrst_Flame thrower'), (17.62, 19.7), (6.62, 8.7)), gain=0, env=[(0, 0), (0.7, 0), (1.6, -40)]),
        S(BLASTS, strike=True, gain=-2, pitch=0.9, env=[(0, 0), (0.6, -5), (1.4, -40)]),
        S((FS + 'dragon/94102_by_Fire-breathing-dragon.wav', (1.03, 3.2)), gain=-3, pitch=0.85,
          env=[(0, 0), (0.9, -3), (1.9, -40)]),
        S(IGNITE, strike=True, gain=-5),
        Sub(90, 40, 0.8, gain=-3),
    ], variations=2, loud=-8.5, space=HALL, reach=64),

    # as long as it lasts
    'dragon.breath_loop': Sound([
        S((film('FIREBrst_Flame thrower'), (42.0, 49.0)), gain=0, pitch=0.9),
        S((FS + 'fire/33943_cc0_flamewind.wav', (4.4, 11.0)), gain=-3, fade=(0.1, 0.1)),
        S((FS + 'fire/244230_cc0_Gas-Torch-Burn.wav', (0.5, 7.5)), gain=-7, hp=300),
        S((STAFF + 'LEGIT_FIR_Fire_Staff 4-Audio.wav', (0.3, 7.3)), gain=-6),
        Air(6.6, [(0, 3600), (1.4, 5200), (2.8, 3400), (4.3, 5000), (6.6, 3600)], width=1.6, gain=-13),
    ], variations=1, loud=-10.0, looped=(4.0, 1.5), bend=0, reach=64),

    'dragon.breath_end': Sound([
        S(cuts(film('FIREBrst_Flame thrower'), (19.5, 20.9), (14.1, 15.5)), gain=0, pitch=[(0, 1.0), (1.4, 0.7)],
          env=[(0, 0), (0.3, -5), (1.5, -40)]),
        S(cuts(FS + 'fire/323496_cc0_Dragon-Breathing-Fire.wav', (1.6, 3.6)), gain=-6, fade=(0.02, 0.8)),
        S(CRACKLE, gain=-13, hp=900, env=[(0, 0), (1.6, -30)]),
    ], variations=2, loud=-15.0, reach=48),

    # the jaws shut: on them .05 s in
    'dragon.bite': Sound([
        S(each(BONES + 'Deep Break #.wav', (1, 6, 3)), strike=True, at=0.05, gain=-1, pitch=0.7),
        S(each(WET + 'Wet Break #.wav', (2, 4, 1)), strike=True, at=0.05, gain=-5, pitch=0.8,
          env=[(0, 0), (0.2, -4), (0.5, -36)]),
        S(BODY_HITS, strike=True, at=0.05, gain=0, env=[(0, 0), (0.1, 0), (0.6, -40)]),
        S(FS + 'flesh/400174_by_Flesh-Bite.wav', at=0.03, gain=-6, pitch=0.7, env=[(0, 0), (0.3, -6), (0.7, -40)]),
        S(cuts(FS + 'dragon/326743_cc0_Beast-Roar-from-raw-to-finish.wav', (6.55, 7.3), (3.9, 4.6)), gain=-6, pitch=0.85),
        Sub(130, 50, 0.3, at=0.05, gain=-4),
    ], variations=3, loud=-9.5, space=HALL, reach=40),

    # a foreclaw across: fastest .16 s in
    'dragon.claw': Sound([
        S(HEAVY_SWINGS, at=0.16, peak=True, gain=0, pitch=0.6),
        S([FS + 'whoosh/425704_cc0_Woosh-Low-Short-01.wav', FS + 'whoosh/422512_by_Swinging-staff-whoosh-strong-10.wav'],
          at=0.16, peak=True, gain=-3, pitch=0.7),
        S(LARGE_SWORD, at=0.14, peak=True, gain=-9, pitch=0.55),
        S(cuts(FS + 'dragon/326743_cc0_Beast-Roar-from-raw-to-finish.wav', (3.9, 4.9), (6.55, 7.4)), at=0.0, gain=-6,
          pitch=0.8, env=[(0, 0), (0.5, -8), (1.0, -40)]),
        Sub(95, 45, 0.35, at=0.10, gain=-6, attack=0.05),
    ], variations=3, loud=-10.5, bend=0.7, reach=40),

    # the tail round behind it: fastest .35 s in, 1.3 long
    'dragon.tail': Sound([
        S(cuts(FS + 'whoosh/425701_cc0_Woosh-Low-Long02.wav', (0.0, 2.2)), at=0.35, peak=True, gain=-3, pitch=1.4),
        S([FS + 'whoosh/77938_by_Ropeswoosh-3.wav', FS + 'whoosh/77937_by_Ropeswoosh-2.wav'], at=0.35, peak=True, gain=0,
          pitch=0.62),
        S(HEAVY_SWINGS, at=0.36, peak=True, gain=-1, pitch=0.45),
        S(LOW_WHOOSHES, at=0.35, peak=True, gain=-2, pitch=0.4),
        S(DEBRIS, at=0.45, gain=-15), S(DEBRIS[2:], at=0.7, gain=-17),
        Air(1.2, [(0, 200), (0.35, 1400), (1.1, 250)], gain=-8, env=[(0, -26), (0.35, 0), (1.2, -36)]),
    ], variations=2, loud=-10.0, bend=0.5, reach=48),

    # one foot set down
    'dragon.step': Sound([
        S(BLOCKS, strike=True, gain=-2, pitch=0.8, drive=8),
        S(STONE_FALLS, strike=True, gain=-2, pitch=0.55, env=[(0, 0), (0.15, -4), (0.7, -36)]),
        S(BODY_HITS, strike=True, gain=-4, pitch=0.7, env=[(0, 0), (0.08, 0), (0.45, -40)]),
        S(DEBRIS, at=0.05, gain=-13, env=[(0, 0), (0.25, -8), (0.6, -36)]),
        Sub(78, 34, 0.35, gain=-6, drive=9),
    ], variations=5, loud=-13.5, bend=0.8, pitches=(0.92,), reach=40),

    # all of it down on its feet at once
    'dragon.stomp': Sound([
        S(BIG_HITS, strike=True, gain=0, pitch=0.8),
        S(BLOCKS, strike=True, gain=-2, pitch=0.6),
        S(BLOCKS[3:], strike=True, at=0.09, gain=-5, pitch=0.65),
        S(STONE_FALLS, strike=True, at=0.04, gain=-7, pitch=0.6),
        S(DEBRIS, at=0.15, gain=-13), S(DEBRIS[2:], at=0.4, gain=-16),
        Sub(80, 30, 0.9, gain=-2, drive=8),
    ], variations=3, loud=-9.5, space=HALL, reach=56),

    # out of the air with its forefeet first, the floor breaking under them
    'dragon.landing': Sound([
        S(BIG_HITS, strike=True, gain=0, pitch=0.72),
        S(FS + 'impact/430977_cc0_Big-impact.wav', strike=True, gain=-2, env=[(0, 0), (1.0, -8), (2.6, -40)]),
        S(cuts(film('NATDAval_Boulders crashing down mountain [two speeds]'), (0.5, 3.2), (6.0, 8.7)), at=0.04, gain=-6,
          env=[(0, 0), (1.0, -6), (2.4, -40)]),
        S(STONE_FALLS, strike=True, at=0.03, gain=-5, pitch=0.6),
        S(DEBRIS, at=0.3, gain=-12), S(DEBRIS[2:], at=0.7, gain=-15), S(DEBRIS[1:], at=1.1, gain=-18),
        Sub(90, 28, 1.2, gain=0),
    ], variations=2, loud=-8.0, space=WIDE_HALL, reach=72),

    # from high up with all its weight
    'dragon.landing_great': Sound([
        S(BIG_HITS, strike=True, gain=0, pitch=0.62),
        S(FS + 'impact/255111_cc0_CinematicBoom-Re-created-Rhapsodize.wav', strike=True, gain=0,
          env=[(0, 0), (2.0, -6), (5.0, -40)]),
        S((FS + 'explosion/367622_cc0_Explosion-with-Debris.wav', (0.0, 4.8)), strike=True, gain=-3, pitch=0.8),
        S((film('NATDAval_Landslide starts and stops'), (18.6, 23.0)), at=0.1, gain=-5,
          env=[(0, 0), (1.5, -4), (4.2, -40)]),
        S(STONE_FALLS, strike=True, at=0.05, gain=-5, pitch=0.5), S(STONE_FALLS[2:], strike=True, at=0.5, gain=-9, pitch=0.6),
        S(DEBRIS, at=0.6, gain=-12), S(DEBRIS[2:], at=1.1, gain=-14), S(DEBRIS[1:], at=1.7, gain=-17),
        Sub(85, 24, 2.0, gain=1),
    ], variations=1, loud=-6.5, space=(2.6, -12.0, 2800), bend=0, reach=96),

    # one beat
    'dragon.wing_flap': Sound([
        S(FLAPS, at=0.14, peak=True, gain=0, pitch=0.8),
        S(BIRD_BEATS, at=0.15, peak=True, gain=-1, pitch=0.8, fade=(0.03, 0.3)),
        S('oga-dragon-flap-0/dragonflap.wav', at=0.17, peak=True, gain=-7, pitch=1.4),
        S(LOW_WHOOSHES, at=0.15, peak=True, gain=-1, pitch=0.62),
        Air(0.8, [(0, 300), (0.15, 1500), (0.8, 260)], width=1.6, gain=-6, env=[(0, -24), (0.15, 0), (0.8, -36)]),
    ], variations=4, loud=-12.5, bend=0.8, reach=56),

    # both wings thrown open or shut with everything it has: .14 s in, and the wind of it after
    'dragon.wing_gust': Sound([
        S(FLAPS, at=0.14, peak=True, gain=0, pitch=0.6),
        S(BIRD_BEATS, at=0.15, peak=True, gain=-2, pitch=0.6, fade=(0.03, 0.4)),
        S(LOW_WHOOSHES, at=0.16, peak=True, gain=-1, pitch=0.45),
        S(FS + 'fire/244926_cc0_fire-whoosh.wav', at=0.2, gain=-7, lp=1800, env=[(0, 0), (0.6, -4), (1.8, -40)]),
        S(FS + 'whoosh/425704_cc0_Woosh-Low-Short-01.wav', at=0.2, peak=True, gain=-3, pitch=0.7),
        Air(1.9, [(0, 300), (0.2, 1500), (1.9, 260)], width=1.6, gain=-3, env=[(0, -24), (0.18, 0), (0.8, -8), (1.9, -40)]),
        Sub(80, 32, 0.7, at=0.1, gain=-3, attack=0.03),
    ], variations=2, loud=-9.5, space=HALL, reach=64),

    # off the ground: the push, then the first beat
    'dragon.take_off': Sound([
        S(BLOCKS, strike=True, gain=-4, pitch=0.6),
        S(DEBRIS, at=0.08, gain=-13),
        S(FLAPS, at=0.20, peak=True, gain=0, pitch=0.6),
        S(BIRD_BEATS, at=0.20, peak=True, gain=-2, pitch=0.6, fade=(0.03, 0.4)),
        S(LOW_WHOOSHES, at=0.21, peak=True, gain=-1, pitch=0.5),
        Air(1.5, [(0, 250), (0.22, 1300), (1.5, 300)], width=1.6, gain=-4, env=[(0, -24), (0.2, 0), (1.5, -40)]),
        Sub(75, 34, 0.7, gain=-2),
    ], variations=2, loud=-10.0, space=HALL, reach=64),

    # its fall: 1.15 s, the ground is where it ends
    'dragon.dive': Sound([
        S((FS + 'gapfill/401255_cc0_Jet-Fly-By.wav', (0.4, 2.1)), gain=-2, pitch=1.35, env=[(0, -14), (1.1, 0), (1.2, -30)]),
        Air(1.2, [(0, 2600), (1.15, 380)], width=1.5, gain=0, env=[(0, -20), (1.08, 0), (1.2, -30)]),
        S((film('DSGNRmbl_Background ominous rumble; loopable'), (0.0, 1.3)), gain=-3,
          env=[(0, -18), (1.1, 0), (1.2, -30)]),
        S((FS + 'fire/421882_by_Designed-Fire-Swooshes-Blowing-sizzling.wav', (2.0, 3.2)), gain=-7, hp=150,
          env=[(0, -14), (1.1, 0), (1.2, -30)]),
    ], variations=1, loud=-10.0, bend=0, reach=72, out=0.02),

    # along the floor with all its weight, jaws first: 1.2 s, then what stops it
    'dragon.lance': Sound([
        S(BLASTS, strike=True, gain=-3, pitch=0.8, env=[(0, 0), (0.5, -6), (1.4, -40)]),
        S(FLAPS, at=0.08, peak=True, gain=-2, pitch=0.55),
        Air(1.6, [(0, 500), (0.35, 1900), (1.2, 900), (1.6, 300)], width=1.6, gain=-1,
            env=[(0, -12), (0.3, 0), (1.1, -2), (1.6, -40)]),
        S((RED + 'G43-08-Large Rock Rolls Down Hill.wav', (4.0, 5.8)), gain=-5, env=[(0, -6), (0.5, 0), (1.7, -36)]),
        S((SCRAPES, (0.4, 3.0)), at=0.1, gain=-13, pitch=0.8, lp=5000, env=[(0, -10), (0.6, 0), (1.5, -40)]),
        S((film('CREAMnstr_Monster Growls and roars; slowed animal growl'), (11.19, 13.4)), gain=-4, pitch=0.95,
          fade=(0.05, 0.6)),
        Sub(70, 40, 1.4, gain=-3, attack=0.1),
    ], variations=1, loud=-8.0, space=HALL, bend=0, reach=72),

    # one cough of fire thrown up at the sky
    'dragon.ember_cough': Sound([
        S(each(JC + 'Single_Fantasy SFX Pack Vol 1_Fireball Launch_#.wav', ('01', '02', '03')), at=0.10, peak=True, gain=0,
          pitch=0.75),
        S(BLASTS, strike=True, gain=-4, env=[(0, 0), (0.4, -6), (1.1, -40)]),
        S(cuts(FS + 'dragon/326743_cc0_Beast-Roar-from-raw-to-finish.wav', (3.9, 4.6), (6.55, 7.2)), gain=-3, pitch=0.75),
        Sub(110, 45, 0.4, gain=-4),
    ], variations=3, loud=-9.5, space=HALL, reach=64),

    # one of them on its way down for 1.4 s, and bursting there
    'dragon.ember_fall': Sound([
        Air(1.42, [(0, 3800), (1.35, 700)], width=0.9, gain=-6, env=[(0, -22), (1.3, 0), (1.42, -30)]),
        S((FS + 'fire/421882_by_Designed-Fire-Swooshes-Blowing-sizzling.wav', (4.0, 5.5)), gain=-8, hp=200,
          env=[(0, -16), (1.3, 0), (1.42, -30)]),
        S(each(JC + 'Single_Fantasy SFX Pack Vol 1_Fireball Impact_#.wav', ('01', '02', '03')), at=1.4, strike=True,
          gain=0, pitch=0.8),
        S(BODY_HITS, at=1.4, strike=True, gain=-3, pitch=0.8, lp=2500, env=[(0, 0), (0.1, 0), (0.6, -40)]),
        S(STONE_FALLS, at=1.4, strike=True, gain=-8, pitch=0.8),
        S(CRACKLE, at=1.5, gain=-14, hp=900, env=[(0, 0), (0.8, -6), (1.6, -40)]),
        Sub(105, 38, 0.5, at=1.4, gain=-2),
    ], variations=3, loud=-10.0, space=HALL, bend=0.25, reach=48),

    # the floor beginning to glow: four seconds of it
    'dragon.pyre_gather': Sound([
        S((film('GEOLava_Volcano and lava flow'), (2.0, 6.6)), gain=0, env=[(0, -26), (3.6, 0), (4.2, -6), (4.5, -36)]),
        S((RED + 'G43-11-Earth Quake.wav', (5.0, 9.6)), gain=-2, pitch=1.3, env=[(0, -26), (3.3, 0), (3.5, -30)]),
        S(DEBRIS, at=0.9, gain=-18), S(DEBRIS[1:], at=1.8, gain=-16), S(DEBRIS[2:], at=2.6, gain=-14),
        S(DEBRIS[3:], at=3.3, gain=-13),
        Air(4.4, [(0, 160), (4.2, 1100)], width=1.8, gain=-9, env=[(0, -30), (4.1, 0), (4.4, -30)]),
    ], variations=1, loud=-12.0, space=WIDE_HALL, bend=0, reach=80),

    # the great head beyond the floor's edge draws breath: 2.1 s
    'dragon.pyre_breath': Sound([
        S((FS + 'dragon/423009_by_Dragon-Spit-Fire-1-WAV.wav', (0.05, 1.1)), gain=0, pitch=0.52,
          env=[(0, -14), (1.8, 0), (2.1, -30)]),
        S((FS + 'dragon/211707_by_wind-monster01.wav', (0.2, 3.6)), gain=-2, pitch=1.4, env=[(0, -8), (1.7, 0), (2.1, -36)]),
        S(film('CREABeast_Mythical beast groans and screams; lower'), gain=-3, pitch=0.8, fade=(0.8, 0.2),
          env=[(0, -8), (1.8, 0), (2.1, -36)]),
        Air(2.1, [(0, 250), (2.0, 2600)], width=1.8, gain=-5, env=[(0, -26), (1.95, 0), (2.1, -30)]),
    ], variations=1, loud=-9.0, space=(2.6, -12.0, 2600), bend=0, reach=96, out=0.05),

    # and lets it go over the whole of the floor
    'dragon.pyre_burst': Sound([
        S(FS + 'explosion/245372_cc0_HQ-Explosion.wav', strike=True, gain=-1, pitch=0.8, env=[(0, 0), (1.0, -5), (2.8, -40)]),
        S((FS + 'explosion/186932_cc0_fire-explosion.wav', (0.95, 3.4)), gain=0, pitch=0.8, env=[(0, 0), (1.4, -4), (2.9, -40)]),
        S(FS + 'impact/73538_cc0_This-is-explosive.wav', strike=True, gain=-3, env=[(0, 0), (1.2, -6), (3.0, -40)]),
        S(BIG_HITS, strike=True, gain=-2, pitch=0.6),
        Sub(80, 26, 1.8, gain=0),
    ], variations=1, loud=-6.5, space=(2.4, -13.0, 2800), bend=0, reach=96),

    'dragon.pyre_loop': Sound([
        S((film('FIREBrst_Flame thrower'), (52.0, 59.5)), gain=0, pitch=0.62),
        S((FS + 'fire/33943_cc0_flamewind.wav', (4.4, 11.1)), gain=-2, pitch=0.8, fade=(0.1, 0.1)),
        S((STAFF + 'LEGIT_FIR_Fire_Staff 5-Audio.wav', (0.2, 8.2)), gain=-3, pitch=0.8),
        S((film('GEOLava_Volcano and lava flow'), (7.0, 15.0)), gain=-3),
        Air(8.0, [(0, 2200), (2.0, 3400), (4.0, 2100), (8.0, 2300)], width=1.8, gain=-13),
    ], variations=1, loud=-8.5, looped=(5.0, 1.5), bend=0, reach=96),

    # crouched and shaking, the fire rising in it: 1.35 s, it bursts where that ends
    'dragon.kindle_gather': Sound([
        S((film('CREAMnstr_Deep throated growls of a big cat slowed'), (0.4, 2.2)), gain=-1, pitch=[(0, 0.9), (1.35, 1.35)],
          wobble=(17, 0.45), env=[(0, -8), (1.3, 0), (1.4, -30)]),
        S(FS + 'fire/244926_cc0_fire-whoosh.wav', reverse=True, at=1.33, peak=True, gain=-5, pitch=1.1, hp=90),
        S((HEAVY_CRACKLE, (3.0, 4.5)), gain=-9, hp=500, env=[(0, -14), (1.3, 0), (1.4, -30)]),
        Air(1.4, [(0, 220), (1.35, 2400)], width=1.8, gain=-5, env=[(0, -26), (1.3, 0), (1.4, -30)]),
    ], variations=1, loud=-11.0, bend=0, reach=64, out=0.02),

    # and it is alight
    'dragon.kindle_burst': Sound([
        S(FS + 'explosion/245372_cc0_HQ-Explosion.wav', strike=True, gain=-2, env=[(0, 0), (0.7, -5), (2.2, -40)]),
        S(FS + 'fire/421881_by_Designed-Fire-Impacts-Complex.wav', strike=True, gain=-1, pitch=0.85),
        S(FLAPS, at=0.10, peak=True, gain=-3, pitch=0.5),
        S(each(JC + 'Single_Fantasy SFX Pack Vol 1_Fireball Launch_#.wav', ('02',)), at=0.15, peak=True, gain=-3, pitch=0.6),
        S(CRACKLE, at=0.3, gain=-15, hp=900, env=[(0, 0), (2.0, -36)]),
        Sub(95, 28, 1.4, gain=0),
    ], variations=1, loud=-7.0, space=WIDE_HALL, bend=0, reach=88),

    # struck hard enough to feel it: 1.2 s
    'dragon.hurt': Sound([
        S(cuts(film('CREADrgn_Two dragons scream'), (0.45, 1.64), (3.35, 4.6), (11.67, 13.0)), gain=0, pitch=0.78,
          fade=(0.005, 0.4), drive=3),
        S(TREX, gain=-3, pitch=1.1, env=[(0, 0), (0.7, -6), (1.4, -40)]),
        S(cuts(film('CREAMnstr_Monster Growls and roars; slowed animal growl'), (9.51, 10.73), (4.98, 5.91), (6.45, 7.11)),
          gain=-2, pitch=0.8, fade=(0.005, 0.3)),
        S(FANTASY + 'Dragon_Growl_00.wav', gain=-10, hp=1500, env=[(0, 0), (1.2, -36)]),
    ], variations=3, loud=-9.0, space=HALL, bend=0.6, reach=64),

    # its poise broken: a cry that gives way, 2.4 s
    'dragon.broken': Sound([
        S(cuts(film('CREADrgn_Dragon screams (slowed horses_)'), (16.94, 18.79), (24.94, 27.1)), gain=0,
          pitch=[(0, 0.86), (0.5, 0.8), (2.4, 0.55)], drive=3, env=[(0, 0), (1.2, -2), (2.7, -40)]),
        S(CHEST_ROAR, gain=-2, pitch=[(0, 1.0), (2.4, 0.6)], env=[(0, 0), (1.4, -5), (2.6, -40)]),
        S((film('CREAMnstr_Elephant grunt and squeal slowed down to'), (24.71, 28.5)), gain=-4, pitch=1.1,
          env=[(0, 0), (1.8, -8), (2.8, -40)]),
        S(FS + 'dragon/334474_by_Dragon-Growl-03-Close.wav', gain=-9, hp=1200, env=[(0, 0), (2.4, -36)]),
    ], variations=2, loud=-8.0, space=WIDE_HALL, bend=0.3, reach=80),

    # into a pillar at full speed
    'dragon.crash': Sound([
        S(BIG_HITS, strike=True, gain=0, pitch=0.7),
        S(cuts(film('EXPLReal_Large explosion with debris'), (0.1, 3.4)), strike=True, gain=-2, env=[(0, 0), (1.2, -5), (3.0, -40)]),
        S(cuts('oga-cave-in/cave_in_-_starninjas_0.ogg', (0.2, 3.8)), at=0.08, gain=-4),
        S(STONE_FALLS, strike=True, at=0.02, gain=-3, pitch=0.6), S(STONE_FALLS[1:], strike=True, at=0.25, gain=-6, pitch=0.7),
        S(DEBRIS, at=0.4, gain=-11), S(DEBRIS[2:], at=0.8, gain=-13), S(DEBRIS[3:], at=1.3, gain=-15),
        Sub(90, 28, 1.2, gain=0),
    ], variations=1, loud=-7.5, space=WIDE_HALL, bend=0, reach=88),

    # its body going down
    'dragon.fall_down': Sound([
        S(BLOCKS, strike=True, gain=-1, pitch=0.55), S(BLOCKS[2:], strike=True, at=0.14, gain=-4, pitch=0.6),
        S(BODY_HITS, strike=True, gain=-1, pitch=0.6),
        S(BODY_HITS[2:], strike=True, at=0.22, gain=-5, pitch=0.65),
        S(CHAIN, at=0.05, gain=-13, pitch=0.5),
        S(DEBRIS, at=0.2, gain=-14), S(STONE_FALLS, strike=True, at=0.06, gain=-9, pitch=0.55),
        Sub(65, 28, 1.0, gain=-2, drive=9),
    ], variations=2, loud=-10.0, space=HALL, reach=56),

    # trying to get up, and not: 2.6 s
    'dragon.struggle': Sound([
        S((film('CREABeast_Mythical beast groans and screams'), (3.0, 6.8)), gain=0, pitch=0.9, fade=(0.2, 1.0)),
        S((film('CREAMnstr_Elephant grunt and squeal slowed down to'), (18.92, 22.5)), gain=-2, pitch=0.95, fade=(0.15, 1.0)),
        S(FS + 'dragon/400150_by_Monster-breathing-2.wav', gain=-9, fade=(0.3, 1.0)),
    ], variations=1, loud=-12.0, space=HALL, bend=0, reach=56),

    # the last of it: 4.2 s
    'dragon.death': Sound([
        S((film('CREADrgn_Dragon screams (slowed horses_)'), (100.88, 105.0)), gain=0,
          pitch=[(0, 0.82), (1.0, 0.78), (4.0, 0.5)], drive=3, env=[(0, 0), (1.8, -3), (4.6, -36)]),
        S(CHEST_ROAR, gain=-1, pitch=[(0, 0.9), (4.5, 0.5)], env=[(0, 0), (2.5, -5), (4.8, -40)]),
        S(TREX, gain=-3, pitch=0.7, env=[(0, 0), (1.5, -4), (4.0, -40)]),
        S((film('CREABeast_Mythical beast groans and screams; lower'), (5.67, 11.5)), at=1.4, gain=-9, pitch=1.05,
          env=[(0, -10), (0.8, 0), (3.6, -40)]),
        S(FS + 'dragon/276577_cc0_Dragons-Dying-Breath.wav', at=2.2, gain=-14, hp=300, env=[(0, 0), (1.5, -4), (3.4, -40)]),
    ], variations=1, loud=-8.0, space=(2.8, -12.0, 3000), bend=0, reach=96),

    # what is left of it going up in embers: 5 s
    'dragon.burn_away': Sound([
        S((FS + 'fire/186374_cc0_Bonfire-Being-Lit.wav', (1.25, 7.0)), gain=-4, fade=(0.12, 0.02),
          env=[(0, 0), (3.0, -4), (5.4, -40)]),
        S((HEAVY_CRACKLE, (1.0, 7.0)), gain=-4, hp=400, env=[(0, -8), (1.5, 0), (5.5, -36)]),
        S(FS + 'ghost/431980_cc0_Ghost-sigh2.wav', at=0.8, gain=-7, pitch=0.6, fade=(0.4, 1.2)),
        S((FS + 'magic/422066_by_space-chimes-01.wav', (0.0, 5.0)), at=0.5, gain=-17, pitch=0.7, fade=(0.5, 2.0)),
        Air(5.2, [(0, 500), (5.0, 2600)], width=1.6, gain=-13, env=[(0, -10), (1.5, 0), (5.2, -36)]),
    ], variations=1, loud=-13.0, space=WIDE_HALL, bend=0, reach=64),

    # what it does to whom it strikes: torn
    'dragon.hit_rend': Sound([
        S(BODY_HITS, strike=True, gain=0, pitch=0.9, env=[(0, 0), (0.12, 0), (0.6, -40)]),
        S(each(SPLATS + 'impactsplat0#.mp3.flac', (2, 6, 8)), strike=True, gain=-3, pitch=0.85),
        S(each(WET + 'Wet Break #.wav', (4, 8, 3)), strike=True, at=0.02, gain=-6, env=[(0, 0), (0.15, -3), (0.45, -36)]),
        S(CHAIN, strike=True, gain=-8),
        Sub(110, 45, 0.35, gain=-4),
    ], variations=3, loud=-10.0, reach=32),

    # crushed
    'dragon.hit_crush': Sound([
        S(BIG_HITS, strike=True, gain=0, pitch=0.85, drive=5, env=[(0, 0), (0.2, 0), (0.8, -40)]),
        S(each(BONES + 'Deep Break #.wav', (1, 6, 2)), strike=True, at=0.02, gain=-3),
        S(each(SPLATS + 'impactsplat0#.mp3.flac', (3, 2, 6)), strike=True, gain=-6, pitch=0.8),
        S(CHAIN, strike=True, gain=-7, pitch=0.8),
        Sub(90, 32, 0.6, gain=-3, drive=6),
    ], variations=3, loud=-9.0, space=(0.7, -20.0, 3000), reach=32),

    # burnt
    'dragon.hit_fire': Sound([
        S(IGNITE, strike=True, gain=0, env=[(0, 0), (0.4, -4), (1.0, -40)]),
        S(QUICK_TORCH, gain=-3),
        S((film('FIRESizz_Fire bomb; lights and hisses; fuse'), (0.5, 1.5)), gain=-7, hp=800, env=[(0, 0), (0.9, -36)]),
        S(CRACKLE, gain=-12, hp=1000, env=[(0, 0), (0.9, -36)]),
    ], variations=3, loud=-13.0, bend=0.8, reach=24),

    # the dead standing up out of the ash
    'dragon.retinue_rise': Sound([
        S(FS + 'ghost/431980_cc0_Ghost-sigh2.wav', gain=-3, pitch=0.7, fade=(0.2, 1.0)),
        S(cuts(BEASTS + 'Demon Call One Voice.wav', (0.2, 2.8), (3.5, 6.2)), gain=-4, pitch=0.9, fade=(0.3, 1.0)),
        S(IGNITE[1], strike=True, gain=-2),
        S(DEBRIS, at=0.1, gain=-9), S(DEBRIS[2:], at=0.5, gain=-10), S(DEBRIS[1:], at=0.9, gain=-12),
        S(STONE_FALLS, strike=True, at=0.05, gain=-7, pitch=0.8),
    ], variations=2, loud=-13.0, space=HALL, bend=0.8, reach=40),

    # ---- its ground. Loops, most of them quiet: they are always there

    'arena.lava_loop': Sound([
        S(('oga-lava-loop/lavaloop/LavaLoop.wav', (0.5, 15.0)), gain=0),
        S((film('GEOLava_Scifi lava bubbling'), (6.0, 20.5)), gain=-5, pitch=0.9),
        S((film('FIREBurn_Fire burning with rumble; without crackle'), (3.0, 17.5)), gain=-7),
    ], variations=1, loud=-22.0, looped=(12.0, 2.0), bend=0, reach=24),

    # a lavafall: it roars where it comes down
    'arena.lavafall_loop': Sound([
        S((film('GEOLava_Volcano and lava flow'), (9.0, 20.0)), gain=0),
        S(('oga-lava-loop/lavaloop/LavaLoop.wav', (2.0, 13.0)), gain=-4, pitch=1.2),
        S((film('GEOLava_Volcano and lava flow'), (3.0, 14.0)), at=4.0, gain=-3, pitch=1.15, fade=(1.0, 0.5)),
    ], variations=1, loud=-20.0, looped=(7.0, 1.8), bend=0, reach=28),

    # the great flame at the crown of the hall
    'arena.crown_loop': Sound([
        S((FS + 'fire/395883_cc0_flame-in-furnace.wav', (1.0, 13.0)), gain=0, pitch=0.9),
        S((film('FIREBurn_Fire burning with rumble; without crackle'), (18.0, 30.0)), gain=-4),
        S((HEAVY_CRACKLE, (0.2, 11.2)), gain=-9, hp=600),
    ], variations=1, loud=-19.0, looped=(9.0, 1.8), bend=0, reach=40),

    # an iron basket of coals
    'arena.brazier_loop': Sound([
        S(NOX + 'Nature_Essentials_NOX_SOUND/Ambiance_Firecamp_Medium_Loop_Mono.wav', gain=0),
        S((FS + 'fire/418274_cc0_Fire-Wood-Crackle-Dry.wav', (2.0, 12.0)), gain=-6, hp=500),
    ], variations=1, loud=-26.0, looped=(8.0, 1.8), bend=0, reach=14),

    # the air over the open hall
    'arena.wind_loop': Sound([
        S((film('WIND_Whistling wind; good rumble'), (4.0, 32.0)), gain=0),
        S(('oga-wind-loop/wind-01_0.flac', (6.0, 34.0)), gain=-11, pitch=0.8, lp=900),
        S((NOX + 'Nature_Essentials_NOX_SOUND/Ambiance_Wind_Calm_Loop_Stereo.wav', (0.5, 28.5)), gain=-6),
    ], variations=1, loud=-27.0, looped=(24.0, 3.0), bend=0, reach=64),

    # one of the court's stones coming up out of the floor, or going down into it: 2.2 s
    'arena.court_stone': Sound([
        S((QUENDEL + 'Gregor Quendel - Designed Rocks - Free Sounds/Gregor Quendel - Designed Rocks - Elements 09.mp3',
           (0.0, 3.2)), gain=-2, pitch=0.8, fade=(0.1, 0.8)),
        S(cuts('oga-earthquake-and-open-sesame/shake.flac', (0.3, 2.6), (2.0, 4.4)), gain=0, fade=(0.15, 0.9)),
        S(cuts(RED + 'G43-08-Large Rock Rolls Down Hill.wav', (4.0, 6.2), (12.0, 14.2)), gain=-4, pitch=0.7, fade=(0.1, 0.8)),
        S(STONE_FALLS, strike=True, at=1.75, gain=-3, pitch=0.6),
        S(DEBRIS, at=0.4, gain=-14), S(DEBRIS[2:], at=1.0, gain=-14), S(DEBRIS[1:], at=1.9, gain=-13),
    ], variations=2, loud=-12.0, space=HALL, bend=0.5, reach=48),

    # one of them breaking
    'arena.court_breaks': Sound([
        S(BIG_HITS, strike=True, gain=-1, pitch=0.8),
        S(cuts('oga-cave-in/cave_in_-_starninjas_0.ogg', (1.2, 4.0)), gain=0),
        S(STONE_FALLS, strike=True, gain=-2, pitch=0.8), S(STONE_FALLS[2:], strike=True, at=0.3, gain=-5, pitch=0.8),
        S(DEBRIS, at=0.3, gain=-9), S(DEBRIS[2:], at=0.7, gain=-11), S(DEBRIS[1:], at=1.1, gain=-13),
        Sub(85, 34, 0.7, gain=-3),
    ], variations=2, loud=-9.5, space=HALL, reach=56),
}

# ---- music. What is played over what: the fights at -18 and -16.5, the lair at -25, all of
# them well under the blows

CHOIR = 'oga-fantasy-choir-3-orchestral-pieces/FantasyChoir24bit/Fantasy Choir %d.wav'

MUSIC = {
    # while it sleeps: nothing but the mountain
    'music.lair': Track([
        Cut('oga-ambience-of-a-fallen-age/entering_the_volcano.wav', (4.505, 126.0)),
    ], gain=-9.3, looped=(120.0, 0.05)),

    # its entrance: a run up to one stroke as it wakes (3.1 s), low brass while it is in the air, and the whole orchestra
    # as it comes down (14.15 s); then a stroke a bar with silence round it, for it to roar and breathe fire in. The
    # third runs on for a bar, into the fight's own
    'music.entrance': Track([
        Cut(CHOIR % 1, (8.98, 23.10), fade=(0.8, 0.02)),
        Cut(CHOIR % 1, (23.10, 24.50), at=14.12, fade=(0.002, 1.0)),
        Cut(CHOIR % 1, (25.755, 27.155), at=16.775, fade=(0.002, 1.0)),
        Cut(CHOIR % 1, (28.415, 31.10), at=19.435, fade=(0.002, 0.02)),
    ], gain=-4.2),

    # the first half, from where the choir has come in. Its last chord rings on over its quiet beginning, which leads
    # back to there
    'music.fight': Track([
        Cut(CHOIR % 2, (10.917, 120.40), fade=(0, 1.9)),
        Cut(CHOIR % 2, (2.340, 10.917), at=107.133, fade=(0.004, 0)),
    ], gain=-7.1, looped=(115.71, 0)),

    # ablaze: twice as fast, and never quiet
    'music.fight_ablaze': Track([
        Cut('oga-boss-battle-music/Juhani Junkala - Epic Boss Battle [Seamlessly Looping].wav', (0, 124), fade=(0, 0)),
    ], gain=-9.7, looped=(123.42857, 0)),

    # one chord swells while it burns away, and as the last of it goes the choir breaks out (3.93 s), to its end
    'music.victory': Track([
        Cut(CHOIR % 3, (0.20, 3.62), at=0.523, fade=(0.3, 0.02)),
        Cut(CHOIR % 3, (43.325, 89.6), at=3.919, fade=(0.004, 0.6)),
    ], gain=-5.8),
}
