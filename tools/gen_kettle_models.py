"""Writes the block models and blockstates of the great kettle and the fire under it.

Pick "Kotel S-A H-A" (Navrhy/kotel-vzhled-navrh.html, round 2, S-A adjusted): the vanilla cauldron doubled in width,
standing on its legs on the ground, two blocks tall; the four campfires under it become one fire of crossed logs
that stays inside the kettle's footprint. The liquid rises with every one of the 9 doses.

Everything is laid out in "big" coordinates: x and z 0..32 over the 2×2 blocks, y 0..32 from the ground (the
campfires' layer) to the kettle's rim. Each block gets the part of every element inside its quarter; the kettle
quarters (upper layer) reach down into the fire's layer (model y below 0), so the fire blocks hold only the fire.

Usage: python tools/gen_kettle_models.py
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent / 'src' / 'client' / 'resources' / 'assets' / 'meow_alchemy'
PARTS = {'nw': (0, 0), 'ne': (1, 0), 'sw': (0, 1), 'se': (1, 1)}
# which way u and v run on each face: (axis, sign) for u, then v
FACE_AXES = {'up': (('x', 1), ('z', 1)), 'down': (('x', 1), ('z', -1)), 'north': (('x', -1), ('y', -1)),
             'south': (('x', 1), ('y', -1)), 'west': (('z', 1), ('y', -1)), 'east': (('z', -1), ('y', -1))}
IDX = {'x': 0, 'y': 1, 'z': 2}


def clip(element, part, y_shift):
    """The part of an element (big coordinates) inside one quarter, in that block's model coordinates."""
    dx, dz = PARTS[part]
    lo, hi = element['from'], element['to']
    qlo = [16 * dx, -1e9, 16 * dz]
    qhi = [16 * dx + 16, 1e9, 16 * dz + 16]
    clo = [max(lo[i], qlo[i]) for i in range(3)]
    chi = [min(hi[i], qhi[i]) for i in range(3)]
    flat = [lo[i] == hi[i] for i in range(3)]
    for i in range(3):
        if chi[i] < clo[i] or (chi[i] == clo[i] and not flat[i]):
            return None
        if flat[i] and not (qlo[i] <= lo[i] <= qhi[i]):
            return None
    faces = {}
    for name, face in element['faces'].items():
        # a face the cut made (on the seam between two quarters) is inside the kettle: only the element's own faces stay
        if name in ('east', 'west', 'north', 'south'):
            axis = 0 if name in ('east', 'west') else 2
            at = hi[axis] if name in ('east', 'south') else lo[axis]
            edge = chi[axis] if name in ('east', 'south') else clo[axis]
            if not flat[axis] and edge != at:
                continue
        if name in ('up', 'down'):
            edge = chi[1] if name == 'up' else clo[1]
            if edge != (hi[1] if name == 'up' else lo[1]):
                continue
        u1, v1, u2, v2 = face['uv']
        (ua, us), (va, vs) = FACE_AXES[name]

        def frac(axis, sign):
            i = IDX[axis]
            w = hi[i] - lo[i]
            if w == 0:
                return 0.0, 1.0
            a, b = (clo[i] - lo[i]) / w, (chi[i] - lo[i]) / w
            return (a, b) if sign > 0 else (1 - b, 1 - a)

        fu, fv = frac(ua, us), frac(va, vs)
        uv = [round(u1 + (u2 - u1) * fu[0], 4), round(v1 + (v2 - v1) * fv[0], 4),
              round(u1 + (u2 - u1) * fu[1], 4), round(v1 + (v2 - v1) * fv[1], 4)]
        out = {k: v for k, v in face.items() if k != 'uv'}
        out['uv'] = uv
        faces[name] = out
    if not faces:
        return None
    res = {'from': [clo[0] - 16 * dx, clo[1] - y_shift, clo[2] - 16 * dz],
           'to': [chi[0] - 16 * dx, chi[1] - y_shift, chi[2] - 16 * dz], 'faces': faces}
    for k in ('shade',):
        if k in element:
            res[k] = element[k]
    return res


def box(lo, hi, tex, uv):
    """An element with the given texture per face (None = no face) and uv per face."""
    return {'from': list(lo), 'to': list(hi),
            'faces': {f: {'texture': t, 'uv': uv(f, lo, hi)} for f, t in tex.items() if t}}


def kettle_uv(face, lo, hi):
    """The vanilla cauldron's texture, doubled: 2 big pixels per texel."""
    x1, y1, z1 = lo
    x2, y2, z2 = hi
    h = lambda a: a / 2
    return {'up': [h(x1), h(z1), h(x2), h(z2)], 'down': [h(x1), h(32 - z2), h(x2), h(32 - z1)],
            'north': [h(32 - x2), h(32 - y2), h(32 - x1), h(32 - y1)], 'south': [h(x1), h(32 - y2), h(x2), h(32 - y1)],
            'west': [h(z1), h(32 - y2), h(z2), h(32 - y1)], 'east': [h(32 - z2), h(32 - y2), h(32 - z1), h(32 - y1)]}[face]


def kettle_elements(level):
    els = []
    legs = [(0, 0, 8, 4), (0, 4, 4, 8), (24, 0, 32, 4), (28, 4, 32, 8), (0, 28, 8, 32), (0, 24, 4, 28), (24, 28, 32, 32), (28, 24, 32, 28)]
    for a, b, c, d in legs:
        els.append(box((a, 0, b), (c, 10, d), {'north': '#side', 'south': '#side', 'east': '#side', 'west': '#side', 'down': '#bottom', 'up': '#bottom'}, kettle_uv))
    els.append(box((4, 10, 4), (28, 12, 28), {'up': '#inside', 'down': '#bottom', 'north': '#side', 'south': '#side', 'east': '#side', 'west': '#side'}, kettle_uv))
    walls = [((0, 10, 0), (4, 32, 32), 'east'), ((28, 10, 0), (32, 32, 32), 'west'),
             ((4, 10, 0), (28, 32, 4), 'south'), ((4, 10, 28), (28, 32, 32), 'north')]
    for lo, hi, inner in walls:
        tex = {f: ('#inside' if f == inner else '#side') for f in ('north', 'south', 'east', 'west')}
        tex.update({'up': '#top', 'down': '#bottom'})
        els.append(box(lo, hi, tex, kettle_uv))
    if level > 0:
        y = 12 + 2 * level
        els.append({'from': [4, y, 4], 'to': [28, y, 28],
                    'faces': {'up': {'texture': '#content', 'tintindex': 0, 'uv': [2, 2, 14, 14]}}})
    return els


def fire_elements(lit, soul):
    """Crossed logs and a fire inside the kettle's footprint, on the ground under it."""
    lit_log = ('#lit_log' if lit else '#log')
    els = []
    # embers
    els.append(box((4, 0, 4), (28, 1, 28), {'up': lit_log, 'down': '#log', 'north': '#log', 'south': '#log', 'east': '#log', 'west': '#log'},
                   lambda f, lo, hi: {'up': [0, 8, 16, 14], 'down': [0, 8, 16, 14]}.get(f, [0, 15, 16, 16])))
    long_x = lambda f, lo, hi: {'north': [16, 0, 0, 4], 'south': [0, 0, 16, 4], 'up': [0, 0, 16, 4], 'down': [0, 4, 16, 8]}.get(f, [0, 4, 4, 8])
    long_z = lambda f, lo, hi: {'east': [0, 0, 16, 4], 'west': [16, 0, 0, 4], 'up': [0, 0, 16, 4], 'down': [0, 0, 16, 4]}.get(f, [0, 4, 4, 8])
    for z in (10, 17):
        els.append(box((3, 0, z), (29, 4, z + 5), {'north': lit_log, 'south': lit_log, 'up': '#log', 'down': '#log', 'east': '#log', 'west': '#log'}, long_x))
    for x in (10, 17):
        els.append(box((x, 4, 3), (x + 5, 8, 29), {'east': lit_log, 'west': lit_log, 'up': '#log', 'down': lit_log, 'north': '#log', 'south': '#log'}, long_z))
    if lit:
        for z in (12, 20):
            els.append({'from': [5, 1, z], 'to': [27, 11, z], 'shade': False,
                        'faces': {'north': {'texture': '#fire', 'uv': [16, 0, 0, 16]}, 'south': {'texture': '#fire', 'uv': [0, 0, 16, 16]}}})
        for x in (12, 20):
            els.append({'from': [x, 1, 5], 'to': [x, 11, 27], 'shade': False,
                        'faces': {'west': {'texture': '#fire', 'uv': [0, 0, 16, 16]}, 'east': {'texture': '#fire', 'uv': [16, 0, 0, 16]}}})
    return els


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8')


KETTLE_TEX = {'particle': 'minecraft:block/cauldron_side', 'top': 'minecraft:block/cauldron_top',
              'bottom': 'minecraft:block/cauldron_bottom', 'side': 'minecraft:block/cauldron_side',
              'inside': 'minecraft:block/cauldron_inner', 'content': 'minecraft:block/water_still'}

old = ROOT / 'models' / 'block'
for f in old.glob('great_kettle_level*.json'):
    f.unlink()

variants = {}
for part in PARTS:
    for level in range(10):
        els = [e for e in (clip(el, part, 16) for el in kettle_elements(level)) if e]
        write(ROOT / 'models' / 'block' / 'great_kettle' / f'{part}_{level}.json',
              {'ambientocclusion': False, 'textures': KETTLE_TEX, 'elements': els})
        variants[f'level={level},part={part}'] = {'model': f'meow_alchemy:block/great_kettle/{part}_{level}'}
write(ROOT / 'blockstates' / 'great_kettle.json', {'variants': variants})

variants = {}
for part in PARTS:
    for name, lit, soul in (('unlit', False, False), ('lit', True, False), ('soul', True, True)):
        tex = {'particle': 'minecraft:block/campfire_log', 'log': 'minecraft:block/campfire_log',
               'lit_log': 'minecraft:block/' + ('soul_campfire_log_lit' if soul else 'campfire_log_lit'),
               'fire': 'minecraft:block/' + ('soul_campfire_fire' if soul else 'campfire_fire')}
        els = [e for e in (clip(el, part, 0) for el in fire_elements(lit, soul)) if e]
        write(ROOT / 'models' / 'block' / 'great_kettle_fire' / f'{part}_{name}.json',
              {'ambientocclusion': False, 'textures': tex, 'elements': els})
    variants[f'lit=false,part={part}'] = {'model': f'meow_alchemy:block/great_kettle_fire/{part}_unlit'}
    variants[f'lit=true,part={part},soul=false'] = {'model': f'meow_alchemy:block/great_kettle_fire/{part}_lit'}
    variants[f'lit=true,part={part},soul=true'] = {'model': f'meow_alchemy:block/great_kettle_fire/{part}_soul'}
write(ROOT / 'blockstates' / 'great_kettle_fire.json', {'variants': variants})
print('ok')
