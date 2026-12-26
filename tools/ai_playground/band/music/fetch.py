"""python -I tools/ai_playground/band/music/fetch.py : gets the recorded instruments the songs are played on.

Everything is CC0 or MIT (see SOURCES.md), pinned to one commit, and lands in tmp/showcase/band/downloads/<name>/, which
is never committed. Run it again after a broken download: files that are already there with the right size are skipped.
About 2 GB.
"""
import io
import json
import lzma
import os
import re
import sys
import tarfile
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', '..', '..'))
DOWNLOADS = os.path.join(ROOT, 'tmp', 'showcase', 'band', 'downloads')
AGENT = {'User-Agent': 'Mozilla/5.0 (compatible; sample-fetch/1.0)'}

PERC = 'cowbell|vibraslap|guiro|tambourine|shaker|claves'

# name: (repository, commit, what to take of it)
LIBRARIES = {
    'vocal': ('sfzinstruments/legato_vocal_tutorial', 'fac6461ee4c7f498b23246eced644616fa58d2ec',
              r'^Samples/|^LICENSE$|^readme.txt$|^Programs/modules/t1/vowel_(sustain|transition|short)_a\.sfz$'),
    'guitar': ('freepats/electric-guitar-FSBS-direct', '4c1d54601836c3e1a262b0bb0f3dea0c0a881ad3',
               r'^samples/|^LICENSE.txt$|^README.txt$|\.sfz$'),
    'bass': ('sfzinstruments/karoryfer.growlybass', '4f483268fc66b5a6d5781d421c0d11b8d08d3fc6',
             r'^(sustain|staccato|release|scrape)/|^LICENSE$|^readme.txt$|angry\.sfz$'),
    'rusty': ('sfzinstruments/karoryfer.big-rusty-drums', 'f07ce00df34a46b6b08375be56fe116cf15782bc',
              r'^LICENSE$|^Samples/(kick_24/kick|snare_14/(center|rimshot|sidestick|edge)|tom_(14|15|18|22)/center'
              r'|hihat_14/(cl|lc|open|tc|chik|ho)|crash_17/cr|crash_sizzle_17/cr|china_18/cn|ride_22/(rd|bl))/'),
    'jazz': ('sfzinstruments/virtuosity_drums', '9f04cf9a734527edfbb0a4eee1f674e45bbf71bc',
             r'^LICENSE$|^README.md$|^Samples/(kickmic|snaremic|oh|room)/(kick/|hh/|crash/|ride/|htom/[a-z]+_htom_center|'
             r'ltom/[a-z]+_ltom_center|snare/[a-z]+_snare_(center|rimshot|crossstick|buzz|flam)_)'
             rf'|^Samples/perc/(close|oh)/({PERC}|woodblock)/'),
    'orks': ('sfzinstruments/karoryfer.272-merry-orks', 'a437e2c02014e02710a104a6692193eab8672d0a',
             r'^LICENSE$|^readme.txt$|^samples/(vowels|misc|dipthongs)/'),
    'body': ('sfzinstruments/body_percussion', '4ac9d8966679c648b62fa10a188179e186b97f24', r'^LICENSE$|^readme.txt$|^Samples/'),
    'vcsl': ('sgossner/VCSL', 'c1ea7bcc3c7309650ab0da9d15c9cd1fbc4a4c7e',
             r'^LICENSE$|^README.md$|Harmonica-Hohner-Super64/Sustains|/Flexatone/|/Timpani 1/|/Anvil/|/Claps/|/Ratchet/'
             r'|/Harpsichord, Italian/Sustains|/Renaissance Organ/Full|/Siren/|/Ball Whistle/|/Suspended Cymbal 1/|/Slapstick/'),
    'vsco': ('sgossner/VSCO-2-CE', '440300901dfe9275fd84e0b7763af1f8443ae62e',
             r'^LICENSE$|^README.md$|^Brass/(Trumpet/(stac|sus)|Tenor Trombone/(stac|sus)|F Horn/(stac|sus))/'
             r'|^Strings/(Violin Section/(susVib|Spic)|Cello Section/(susvib|spic)|Viola Section/(susvib|spic))/|^Keys/Organ/Loud/'),
}

FLUID = 'http://deb.debian.org/debian/pool/main/f/fluid-soundfont/fluid-soundfont-gm_3.1-5.3_all.deb'


def get(url, tries=4):
    for k in range(tries):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=AGENT), timeout=120) as r:
                return r.read()
        except OSError:
            if k == tries - 1:
                raise


def keep(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path + '.part', 'wb') as file:
        file.write(data)
    os.replace(path + '.part', path)


def library(name):
    repository, commit, wanted = LIBRARIES[name]
    folder = os.path.join(DOWNLOADS, name)
    listed = os.path.join(folder, '_tree.json')
    if not os.path.exists(listed):
        keep(listed, get(f'https://api.github.com/repos/{repository}/git/trees/{commit}?recursive=1'))
    with open(listed, encoding='utf-8') as file:
        tree = json.load(file)
    wanted = re.compile(wanted)
    jobs = []
    for entry in tree['tree']:
        path = entry['path']
        if entry['type'] != 'blob' or not wanted.search(path) or '..' in path.split('/') or ':' in path:
            continue
        there = os.path.join(folder, *path.split('/'))
        if not (os.path.exists(there) and os.path.getsize(there) == entry['size']):
            jobs.append((f'https://raw.githubusercontent.com/{repository}/{commit}/{urllib.parse.quote(path)}', there))
    print(f'{name}: {len(jobs)} files to get', flush=True)
    with ThreadPoolExecutor(24) as pool:
        for _ in pool.map(lambda job: keep(job[1], get(job[0])), jobs):
            pass


def fluid():
    """The soundfont out of the Debian package: an `ar` archive holding a compressed tar; only two files are read of it."""
    folder = os.path.join(DOWNLOADS, 'fluid')
    if os.path.exists(os.path.join(folder, 'FluidR3_GM.sf2')):
        return
    print('fluid: getting the package', flush=True)
    package = get(FLUID)
    at = 8
    while at < len(package):
        name = package[at:at + 16].decode('ascii').strip().rstrip('/')
        size = int(package[at + 48:at + 58])
        if name.startswith('data.tar'):
            data = package[at + 60:at + 60 + size]
            if name.endswith('.xz'):
                data = lzma.decompress(data)
            with tarfile.open(fileobj=io.BytesIO(data)) as tar:
                for member in tar:
                    if member.isfile() and os.path.basename(member.name) in ('FluidR3_GM.sf2', 'copyright'):
                        keep(os.path.join(folder, os.path.basename(member.name)), tar.extractfile(member).read())
        at += 60 + size + size % 2


def missing():
    """The names of what has not been got yet."""
    out = [name for name in LIBRARIES if not os.path.exists(os.path.join(DOWNLOADS, name, '_tree.json'))]
    if not os.path.exists(os.path.join(DOWNLOADS, 'fluid', 'FluidR3_GM.sf2')):
        out.append('fluid')
    return out


def main():
    for name in sys.argv[1:] or [*LIBRARIES, 'fluid']:
        fluid() if name == 'fluid' else library(name)


if __name__ == '__main__':
    main()
