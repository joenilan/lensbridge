"""Run from the project root with python3 tools/test_bee_flight.py."""
import json
import math
import tempfile
import unittest
from pathlib import Path
from zipfile import ZipFile

from bee_flight import GARDEN, build, build_cast, poses


class FlightTest(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.out = Path(directory.name) / "flight.zip"

    def test_single_and_airborne(self):
        path = list(poses(GARDEN))
        self.assertEqual(len(path), 81)
        for tick, *key in GARDEN:
            self.assertEqual(list(path[tick]), key)
        self.assertEqual(list(poses([[0, 0, 0, 0, 170], [2, 1, 1, 1, -170]]))[1][-1], 180)
        build(self.out, GARDEN)
        with ZipFile(self.out) as pack:
            meta = json.loads(pack.read('pack.mcmeta'))['pack']
            self.assertEqual((meta['min_format'], meta['max_format']), (121, 121))
            for name in pack.namelist():
                if name.endswith('.mcfunction'):
                    lines = pack.read(name).decode().splitlines()
                    self.assertIn('tag=lb_flight,', lines[0])
                    self.assertIn('run tp @s', lines[0])
                    self.assertIn('OnGround:0b', lines[1])
        with self.assertRaises(FileExistsError):
            build(self.out, GARDEN)

    def test_duet(self):
        actors = json.loads(Path(__file__).with_name('garden_duet.json').read_text())
        build_cast(self.out, actors)
        with ZipFile(self.out) as pack:
            def frame(name):
                return pack.read(f'data/lb_flight/function/{name}.mcfunction').decode()

            self.assertEqual(len(pack.namelist()), 82)
            self.assertIn('3.4000 8.4200', frame('start'))
            self.assertEqual(frame('start').count('OnGround:0b'), 2)
            for tick in range(1, 81):
                script = frame(f'f{tick}')
                self.assertEqual(script.count('OnGround:0b'), 1 if tick <= 8 else 2)
                self.assertEqual('schedule function' in script, tick < 80)
            self.assertIn('-3.4500', frame('f80'))
            self.assertIn('3.3000', frame('f80'))

    def test_example_actor_clearance(self):
        # Bee hitboxes are 0.55 wide and 0.5 tall before scale. Use the
        # film's adult actor scales and the feet coordinates supplied to tp.
        actors = json.loads(Path(__file__).with_name('garden_duet.json').read_text())

        def timeline(actor):
            path = list(poses(actor['keys']))
            return [path[0]] * actor.get('delay', 0) + path

        sun, honey = timeline(actors['sun']), timeline(actors['honey'])
        self.assertEqual(len(sun), len(honey))
        width = .55 * (1.65 + 1.4) / 2
        for tick, (a, b) in enumerate(zip(sun, honey)):
            dx = max(0, abs(a[0] - b[0]) - width)
            dz = max(0, abs(a[2] - b[2]) - width)
            dy = max(0, b[1] - a[1] - .5 * 1.65, a[1] - b[1] - .5 * 1.4)
            self.assertGreater(math.hypot(dx, dy, dz), .2, f'Flight paths too close at tick {tick}')

    def test_maximum_cast_and_delays(self):
        build_cast(self.out, {f'bee{i}': {'keys': GARDEN, 'delay': i} for i in range(8)})
        with ZipFile(self.out) as pack:
            self.assertEqual(len(pack.namelist()), 89)
            final = pack.read('data/lb_flight/function/f87.mcfunction').decode()
            self.assertIn('tag=lb_flight.bee7,', final)
            self.assertEqual(final.count('OnGround:0b'), 1)
            self.assertNotIn('schedule', final)

    def test_invalid_cast_leaves_no_pack(self):
        for cast in [{}, [], {'bee]': {'keys': GARDEN}}, {'hero': {'keys': GARDEN, 'delay': -1}},
                     {'hero': {'keys': GARDEN, 'delay': 1121}}, {'hero': {'keys': GARDEN, 'delay': .5}},
                     {'hero': {'keys': GARDEN, 'extra': 3}}, {f'a{i}': {'keys': GARDEN} for i in range(9)}]:
            with self.assertRaises(ValueError):
                build_cast(self.out, cast)
            self.assertFalse(self.out.exists())


if __name__ == '__main__':
    unittest.main()
