"""Check source models, or pass built jars. Negative model Z faces the lens."""
import json
import math
from pathlib import Path
import sys
import zipfile


def check(read):
    def parts(name):
        return json.loads(read('assets/lensbridge/models/item/' + name + '.json'))['elements']

    feet = []
    for part in parts('tripod_legs'):
        if part['to'][1] >= 0:
            continue
        center = [(a+b)/2 for a, b in zip(part['from'], part['to'])]
        rot = part['rotation']
        axis = rot['axis']
        angle = math.radians(rot['angle'])
        i, j = {'x': (1, 2), 'z': (0, 1)}[axis]
        u, v = rot['origin'][i], rot['origin'][j]
        a, b = center[i]-u, center[j]-v
        center[i] = u + a*math.cos(angle) - b*math.sin(angle)
        center[j] = v + a*math.sin(angle) + b*math.cos(angle)
        feet.append(center)
    assert len(feet) == 3, feet
    left, rear, right = sorted(feet)
    assert left[0] < 4 and right[0] > 12 and abs(rear[0]-8) < .01, feet
    assert rear[2] > 12 and left[2] < 8 and right[2] < 8, feet
    assert all(0 <= y < .6 for x, y, z in feet), feet

    # The two longest beams must each overlap the socket, pivot and counterweight.
    beams = sorted(parts('jib'), key=lambda p: p['to'][2]-p['from'][2], reverse=True)
    for beam in beams[:2]:
        for z in (8, 24, 29.5):
            joint, = [p for p in beams[2:] if all(a < v < b for a, v, b in
                       zip(p['from'], (8, 8, z), p['to'])) and p['to'][2]-p['from'][2] >= 3]
            assert all(max(a, c) < min(b, d) for a, b, c, d in
                       zip(beam['from'], beam['to'], joint['from'], joint['to'])), (beam, joint)


if __name__ == '__main__':
    if len(sys.argv) == 1:
        root = Path(__file__).resolve().parents[1] / 'src/main/resources'
        check(lambda path: (root / path).read_bytes())
    for filename in sys.argv[1:]:
        with zipfile.ZipFile(filename) as jar:
            check(jar.read)
        print('OK', Path(filename).name)
