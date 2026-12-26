"""Make a test-world flight for one tagged, AI-disabled bee. See docs/AGENT_GUIDE.md."""
import argparse
import json
import math
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED

# World ticks, absolute x/y/z, yaw. The default crosses the Lensbridge garden set.
GARDEN = [[0, -2.72, 7.70, 0, -58], [20, -1.92, 8.16, .32, -58],
          [40, 0, 7.70, .45, -58], [60, 1.92, 7.24, .32, -58], [80, 2.72, 7.70, 0, -58]]
ACTOR = '@e[type=minecraft:bee,tag=lb_flight,nbt={NoAI:1b,NoGravity:1b},limit=1]'


def poses(keys):
    """Interpolate the path using cubic Hermite segments, taking the short way around yaw."""
    if not isinstance(keys, list) or not 2 <= len(keys) <= 128:
        raise ValueError("Use 2–128 flight keys")
    points = []
    for k in keys:
        if (not isinstance(k, list) or len(k) != 5 or type(k[0]) is not int
                or not all(type(v) in (int, float) and abs(v) <= 3e7 for v in k)):
            raise ValueError("Each key must be [tick, x, y, z, yaw] with finite numbers")
        tick, x, y, z, yaw = k
        if tick > 1200 or (tick <= points[-1][0] if points else tick != 0):
            raise ValueError("Start at tick 0 and increase up to tick 1200")
        if points:
            last = points[-1][4]
            yaw = last + (yaw - last + 180) % 360 - 180
        points.append((tick, x, y, z, yaw))
    for i, (a, b) in enumerate(zip(points, points[1:])):
        p, q = points[max(i-1, 0)], points[min(i+2, len(points)-1)]
        span = b[0] - a[0]
        for t in range(span):
            u = t / span
            v = 1 - u
            yield tuple(a[j] * (1+2*u)*v*v + b[j] * (1+2*v)*u*u
                        + (b[j]-p[j]) * span/(b[0]-p[0]) * u*v*v
                        - (q[j]-a[j]) * span/(q[0]-a[0]) * v*u*u for j in range(1, 5))
    yield points[-1][1:]


def build(output, keys):
    path = list(poses(keys))
    with ZipFile(output, 'x', compression=ZIP_DEFLATED) as pack:
        pack.writestr('pack.mcmeta', json.dumps({'pack': {'description': 'Lensbridge bee flight',
                                                          'min_format': 129, 'max_format': 129}}))
        for i, (x, y, z, yaw) in enumerate(path):
            # Teleport marks a hovering bee grounded. Restore the airborne flag in the same tick.
            lines = [f'execute in minecraft:overworld as {ACTOR} run tp @s {x:.4f} {y:.4f} {z:.4f} {yaw:.3f} 0',
                     f'execute in minecraft:overworld as {ACTOR} run data merge entity @s {{OnGround:0b}}']
            if i+1 < len(path):
                lines.append(f'execute in minecraft:overworld if entity {ACTOR} run schedule function lb_flight:f{i+1} 1t replace')
            name = 'start' if i == 0 else f'f{i}'
            pack.writestr(f'data/lb_flight/function/{name}.mcfunction', '\n'.join(lines)+'\n')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('output', type=Path, help='new data pack zip file')
    parser.add_argument('--keys', type=Path, help='optional JSON list of [tick,x,y,z,yaw] keys')
    args = parser.parse_args()
    build(args.output, json.loads(args.keys.read_text()) if args.keys else GARDEN)
