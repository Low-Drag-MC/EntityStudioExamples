"""python tools/ai_playground/fishing/sound/build.py [names...] : makes the sounds and the music of The Sea in a Bottle.

Names are events ('bite', 'music_storm') or 'mix'; without names everything is made: the .ogg files and sounds.json in
src/main/resources_ai_playground/assets/es_examples_fishing/, and in tmp/showcase/fishing/sound/ the texts of the subtitles and scene.ogg, a minute and a
half of play to listen to. The same input always gives the same sounds. Takes about a minute on six cores. Needs numpy, scipy, numba, Pillow
(for check.py), an ffmpeg with libvorbis, and the recordings that fetch.py gets once. Then run check.py.
"""
import os
import subprocess
import sys

sys.dont_write_bytecode = True

HERE = os.path.dirname(os.path.abspath(__file__))


def alone():
    """Goes on in an interpreter that takes no code from folders and settings around it, since it reads downloaded files."""
    import site
    if not sys.flags.isolated:
        sys.exit(subprocess.run([sys.executable, '-I', os.path.abspath(sys.argv[0]), *sys.argv[1:]]).returncode)
    for path in (HERE, site.getusersitepackages()):
        if path not in sys.path:
            sys.path.append(path)


def one(job):
    """Makes and writes one file."""
    alone()
    import events as e
    import sound as s
    event, k = job
    x = e.make(event, k)
    path = os.path.join(e.SOUNDS, e.files_of(event)[k] + '.ogg')
    s.encode(x, path, e.QUALITY.get(event, 6))
    return f'{os.path.basename(path):24s} {len(x) / s.SR:6.2f} s  {os.path.getsize(path) / 1024:7.1f} KB'


def main():
    alone()
    from concurrent.futures import ProcessPoolExecutor
    import events as e
    import fetch
    missing = fetch.missing()
    if missing:
        sys.exit(f'recordings missing: {", ".join(missing)}\nget them (free licences, see SOURCES.md) with\n'
                 f'    python -I tools/ai_playground/fishing/sound/fetch.py {" ".join(missing)}')
    names = sys.argv[1:] or [*e.EVENTS, 'mix']
    unknown = set(names) - {*e.EVENTS, 'mix'}
    if unknown:
        sys.exit(f'no such sound: {", ".join(sorted(unknown))}')
    os.makedirs(e.SOUNDS, exist_ok=True)
    # the long ones first, so that nobody waits for them at the end
    jobs = sorted(((name, k) for name in names if name != 'mix' for k in range(len(e.files_of(name)))),
                  key=lambda job: job[0] not in e.MUSIC)
    with ProcessPoolExecutor(6) as pool:
        for text in pool.map(one, jobs):
            print(text, flush=True)
    e.write_tables()
    if 'mix' in names:
        import mix
        print(*mix.build(), sep='\n')


if __name__ == '__main__':
    main()
