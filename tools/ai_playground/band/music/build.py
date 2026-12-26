"""python tools/ai_playground/band/music/build.py [song...] [effects] : makes the music, the note charts and the game's sounds of Monster Band.

Without names everything is made: src/main/resources_ai_playground/assets/es_examples_band/sounds/*.ogg, sounds.json and songs/*.json, and in
tmp/showcase/band/ the finished mixes and the texts of the subtitles. The same input always gives the same files. Takes about
three minutes. Needs numpy, scipy, numba, Pillow (for check.py) and an ffmpeg with libvorbis, and the recorded instruments, which
fetch.py gets once. Then run check.py.
"""
import os
import subprocess
import sys

sys.dont_write_bytecode = True

HERE = os.path.dirname(os.path.abspath(__file__))
SONGS = ('swamp_shuffle', 'crypt_disco', 'thunder_parade')


def alone():
    """Goes on in an interpreter that takes no code from folders and settings around it, since it reads downloaded files."""
    import site
    if not sys.flags.isolated:
        sys.exit(subprocess.run([sys.executable, '-I', os.path.abspath(__file__), *sys.argv[1:]]).returncode)
    sys.path[:0] = [HERE]
    sys.path.append(site.getusersitepackages())


def main():
    alone()
    import fetch
    import effects
    import song
    missing = fetch.missing()
    if missing:
        sys.exit(f'recordings missing in {fetch.DOWNLOADS}: {", ".join(missing)}\n'
                 f'get them (about 2 GB, free licences, see SOURCES.md) with\n    python -I tools/ai_playground/band/music/fetch.py {" ".join(missing)}')
    names = sys.argv[1:] or [*SONGS, 'effects']
    unknown = set(names) - {*SONGS, 'effects'}
    if unknown:
        sys.exit(f'no such song: {", ".join(sorted(unknown))}')
    for name in names:
        print(*(effects.build(song.ASSETS, song.SPACE, SONGS, song.STEMS) if name == 'effects' else song.build(name)), sep='\n', flush=True)


if __name__ == '__main__':
    main()
