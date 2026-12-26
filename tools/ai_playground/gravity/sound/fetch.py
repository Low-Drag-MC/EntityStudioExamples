"""python -I tools/ai_playground/gravity/sound/fetch.py [name...] : gets the recordings the sounds of This Side Up are made of.

Everything is CC0 (see SOURCES.md), pinned to one commit, and lands in tmp/showcase/gravity/downloads/<name>/, which is never
committed. What another example here has already fetched is used from where it lies. Run it again after a broken download: files
that are there with the right size are skipped. About 0.8 GB from nothing, most of it strings and drums.
"""
import json
import os
import re
import sys
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', '..', '..'))
DOWNLOADS = os.path.join(ROOT, 'tmp', 'showcase', 'gravity', 'downloads')
OTHERS = os.path.join(ROOT, 'tmp', 'showcase', 'band', 'downloads')
AGENT = {'User-Agent': 'Mozilla/5.0 (compatible; sample-fetch/1.0)'}

# name: (repository, commit, what to take of it)
LIBRARIES = {
    'rusty': ('sfzinstruments/karoryfer.big-rusty-drums', 'f07ce00df34a46b6b08375be56fe116cf15782bc',
              r'^LICENSE$|^Samples/(kick_24/kick/(kick|oh)|snare_14/(center|rimshot)|tom_(14|15|18)/center|hihat_14/(tc|ho|open)'
              r'|crash_17/cr|china_18/cn)/'),
    'bass': ('sfzinstruments/karoryfer.growlybass', '4f483268fc66b5a6d5781d421c0d11b8d08d3fc6',
             r'^(sustain|staccato)/|^LICENSE$|^readme.txt$'),
    'jazz': ('sfzinstruments/virtuosity_drums', '9f04cf9a734527edfbb0a4eee1f674e45bbf71bc',
             r'^LICENSE$|^README.md$|^Samples/perc/(close/shaker|oh/woodblock)/'),
    'body': ('sfzinstruments/body_percussion', '4ac9d8966679c648b62fa10a188179e186b97f24', r'^LICENSE$|^readme.txt$|/(snap|stomp)_[lr]_'),
    'vcsl': ('sgossner/VCSL', 'c1ea7bcc3c7309650ab0da9d15c9cd1fbc4a4c7e',
             r'^LICENSE$|^README.md$|/Dan Tranh/(Normal|Vibrato|Tremolo)/|/Gong 1/gong_f.wav|/Slit Drum/|/Finger Cymbals/|/Hand Bells, Nepalese/'
             r'|/Brake Drum/BrakeDrum1_Hammer_v3|/Wine Glasses/Sustains/Fast/|/Suspended Cymbal 1/susCymb1_cresc_2s|/Bass Drum 1/'),
    'vsco': ('sgossner/VSCO-2-CE', '440300901dfe9275fd84e0b7763af1f8443ae62e',
             r'^LICENSE$|^README.md$|^Brass/(Tenor Trombone|Tuba|F Horn)/(stac|sus)/'
             r'|^Strings/(Violin Section/(Pizz|Spic|Trem)|Viola Section/(pizz|spic)|Cello Section/(pizzT|spic))/|^Strings/Solo Contrabass/Pizz/'
             r'|/ethnic/giant/(mallet/|sticks/|EthnicLargeStick)|^Percussion/bassdrum_rub1|^Miscellania Raw/Misc 1/brick_scrape'),
}

# single recordings of Freesound out of the data set FSD50K, each given to the public domain by whoever made it
CLIPS = 'Fhrozen/FSD50k', 'ccf1acaff12f3f4a4c10052dddafbb6d22152c9b'


def clips():
    """The numbers of the clips, with the part of the data set they lie in: out of the table in SOURCES.md."""
    with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'SOURCES.md'), encoding='utf-8') as file:
        return re.findall(r'^\| (\d+) \| (dev|eval) \|', file.read(), re.M)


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


def take(name, jobs):
    print(f'{name}: {len(jobs)} files to get', flush=True)
    with ThreadPoolExecutor(16) as pool:
        for _ in pool.map(lambda job: keep(job[1], get(job[0])), jobs):
            pass


def lacking(name):
    """What is not there yet of a library, as (address, path); None if not even its list of files is."""
    repository, commit, wanted = LIBRARIES[name]
    listed = next((p for p in (os.path.join(d, name, '_tree.json') for d in (DOWNLOADS, OTHERS)) if os.path.exists(p)), None)
    if not listed:
        return None
    with open(listed, encoding='utf-8') as file:
        tree = json.load(file)
    wanted = re.compile(wanted)
    jobs = []
    for entry in tree['tree']:
        path = entry['path']
        if entry['type'] != 'blob' or not wanted.search(path) or '..' in path.split('/') or ':' in path:
            continue
        places = [os.path.join(d, name, *path.split('/')) for d in (DOWNLOADS, OTHERS)]
        if not any(os.path.exists(p) and os.path.getsize(p) == entry['size'] for p in places):
            jobs.append((f'https://raw.githubusercontent.com/{repository}/{commit}/{urllib.parse.quote(path)}', places[0]))
    return jobs


def library(name):
    if lacking(name) is None:
        repository, commit, _ = LIBRARIES[name]
        keep(os.path.join(DOWNLOADS, name, '_tree.json'), get(f'https://api.github.com/repos/{repository}/git/trees/{commit}?recursive=1'))
    take(name, lacking(name))


def freesound():
    repository, commit = CLIPS
    jobs = []
    for number, part in clips():
        path = os.path.join(DOWNLOADS, 'fsd', number + '.wav')
        if not os.path.exists(path):
            jobs.append((f'https://huggingface.co/datasets/{repository}/resolve/{commit}/clips/{part}/{number}.wav', path))
    take('fsd', jobs)


def missing():
    """The names of what is not here, or not all of it."""
    out = [name for name in LIBRARIES if lacking(name) is None or lacking(name)]
    if not all(os.path.exists(os.path.join(DOWNLOADS, 'fsd', number + '.wav')) for number, _ in clips()):
        out.append('fsd')
    return out


def main():
    for name in sys.argv[1:] or [*LIBRARIES, 'fsd']:
        freesound() if name == 'fsd' else library(name)


if __name__ == '__main__':
    main()
