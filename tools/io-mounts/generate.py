#!/usr/bin/env python3
"""Generates the I/O Port mount table (data map io_mount) from the block models inside the mod jars.

    python3 tools/io-mounts/generate.py --jar create.jar --jar create-aeronautics-bundled.jar --jar client.jar

For every block of the catalogue and every geometry-relevant state, each face gets how many pixels the port sinks
into the block so its 8x8 foot touches the model, and, when the centre of the face has nothing to stand on, a 4 pixel
shift towards the part that does (the base of a lever, for instance). "x" means the port cannot go there: a moving
part, or no surface within reach. Entries of a state are in Direction order: down up north south west east.

The measurement only sees the static block models. Parts drawn by block entity renderers (heads, blades, wheels,
levers in motion) are handled by the FORBID rules below. Nothing here replaces a look at the port in game.
"""
import argparse
import io
import json
import math
import struct
import sys
import zlib
import zipfile
from itertools import product
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUTPUT = ROOT / 'src/main/resources/data/aeronautics_fly_by_instruments/data_maps/block/io_mount.json'

FACES = ['down', 'up', 'north', 'south', 'west', 'east']
VECTORS = {'down': (0, -1, 0), 'up': (0, 1, 0), 'north': (0, 0, -1), 'south': (0, 0, 1),
           'west': (-1, 0, 0), 'east': (1, 0, 0)}
OPPOSITE = {'down': 'up', 'up': 'down', 'north': 'south', 'south': 'north', 'west': 'east', 'east': 'west'}
# face -> (axis of the normal, sign, u axis, v axis)
AXES = {'down': (1, -1, 0, 2), 'up': (1, 1, 0, 2), 'north': (2, -1, 0, 1),
        'south': (2, 1, 0, 1), 'west': (0, -1, 2, 1), 'east': (0, 1, 2, 1)}

FOOT = range(4, 12)          # the 8x8 base of the port, centred
# The port's three cuboids as (u, height above its foot, v), as in IoPortBlock.BOXES.
PORT = [((4, 0, 4), (12, 1, 12)), ((5, 1, 5), (11, 4, 11)), ((6, 4, 6), (10, 5, 10))]
SHIFT_PIXELS = 4
MAX_DEPTH = 5
MIN_CONTACT = 0.25
HANGING = 0.5                # below this share of the foot the port looks half off the block
BETTER = 0.25                # and only moves if that gains this much
IGNORED_PIXELS = 7           # protrusions covering less than an eighth of the foot do not lift the port
SLITS = 2                    # this many open lines under the foot and the port looks like it floats
BURIED = 4                   # it may sink this much further: what sticks out stays inside flange and body
RESTING = 0.5                # a foot with this share on the block already rests
SURFACE = 0.75               # a surface to sink to holds this much of it
LEDGE = 2                    # or else adds this many full lines of the foot


# ---------------------------------------------------------------- moving parts, by block

def facing(state):
    return {state.get('facing', 'up')}


def attached_top(state):
    """The side of a face-attached block (lever, assembler) where its handle moves."""
    face = state.get('face', 'floor')
    return {'up'} if face == 'floor' else {'down'} if face == 'ceiling' else {state.get('facing', 'north')}


def lever_swing(state):
    """A lever handle swings +-40 degrees through the side faces its travel points at: along the facing on a floor or
    ceiling, up and down on a wall. A port sunk onto the low base there would be in its way, in either position."""
    face = state.get('face', 'floor')
    facing_dir = state.get('facing', 'north')
    if face == 'wall':
        return {facing_dir, 'up', 'down'}
    return {'up' if face == 'floor' else 'down', facing_dir, OPPOSITE[facing_dir]}


def look_direction(state):
    """Simulated's lasers look down or up when placed on a floor or ceiling, else where they face."""
    target = state.get('target', 'wall')
    return {'up'} if target == 'ceiling' else {'down'} if target == 'floor' else {state.get('facing', 'north')}


def top(_):
    return {'up'}


def bottom(_):
    return {'down'}


def nothing(_):
    return set()


def flywheel_rim(state):
    axis = state.get('axis', 'y')
    return {f for f in FACES if AXES[f][0] != 'xyz'.index(axis)}


def only_sides_and_bottom(_):
    return {'up'}


def shaft_axis(state):
    """Axis (0 x, 1 y, 2 z) of the shaft of a Create directional axis block."""
    facing_axis = AXES[state.get('facing', 'up')][0]
    others = [a for a in range(3) if a != facing_axis]
    return others[0 if state.get('axis_along_first', 'false') == 'true' else 1]


def gearshift_shafts(state):
    return {f for f in FACES if AXES[f][0] == shaft_axis(state)}


def winch_drum(state):
    """The rope winch's open drum faces the two sides that are neither its facing axis nor its shaft."""
    facing_dir = state.get('facing', 'up')
    open_axis = 3 - AXES[facing_dir][0] - shaft_axis(state)
    return {facing_dir} | {f for f in FACES if AXES[f][0] == open_axis}


def keys(state):
    return {'up', state.get('facing', 'north')}


def tilting_propeller(state):
    return {'down'} if state.get('ceiling') == 'true' else {'up'}


DYES = ['white', 'orange', 'magenta', 'light_blue', 'yellow', 'lime', 'pink', 'gray', 'light_gray', 'cyan', 'purple',
        'blue', 'brown', 'green', 'red', 'black']

# block id (or #tag) -> (block whose models are measured, moving-part rule)
CATALOG = {}


def add(block, forbid=nothing, measure=None, max_depth=MAX_DEPTH, fixed=None):
    """max_depth below the default keeps the port out of open frames; fixed pins properties whose models only add
    glow or torches that the port must not be measured against."""
    CATALOG[block] = (measure or block, forbid, max_depth, fixed or {})


# Simulated
add('simulated:steering_wheel', facing)
add('simulated:throttle_lever', lever_swing)
add('simulated:linked_typewriter', keys)
add('simulated:physics_assembler', attached_top)
add('simulated:altitude_sensor')
add('simulated:velocity_sensor')
add('simulated:gimbal_sensor', top)
add('simulated:navigation_table', facing)
add('simulated:optical_sensor', look_direction)
add('simulated:laser_sensor')
add('simulated:laser_pointer', facing)
add('simulated:swivel_bearing', facing)
for dye in DYES:
    add(f'simulated:{dye}_portable_engine', measure='simulated:red_portable_engine')
add('simulated:torsion_spring', facing)
add('simulated:analog_transmission')
add('simulated:directional_gearshift', gearshift_shafts)
add('simulated:rope_winch', winch_drum)
add('simulated:docking_connector', facing)
add('simulated:redstone_accumulator', only_sides_and_bottom)
add('simulated:redstone_inductor', only_sides_and_bottom)
add('simulated:redstone_magnet')
# Aeronautics
add('aeronautics:adjustable_burner', top)
add('aeronautics:steam_vent', top)
add('aeronautics:propeller_bearing', facing)
add('aeronautics:gyroscopic_propeller_bearing', facing)
add('aeronautics:andesite_propeller', facing)
add('aeronautics:wooden_propeller', facing)
add('aeronautics:smart_propeller', tilting_propeller)
add('aeronautics:mounted_potato_cannon', facing)
# Offroad
add('offroad:wheel_mount', lambda s: {s.get('facing', 'north'), 'down'})
add('offroad:borehead_bearing', facing)
# Create
add('create:mechanical_bearing', facing)
add('create:windmill_bearing', facing)
add('create:clockwork_bearing', facing)
add('create:speedometer')
add('create:stressometer')
add('create:rotation_speed_controller')
add('create:sequenced_gearshift')
add('create:gearshift')
add('create:clutch')
add('create:gearbox')
add('create:adjustable_chain_gearshift')
add('create:mechanical_piston', facing)
add('create:sticky_mechanical_piston', facing)
add('create:rope_pulley', bottom)
add('create:elevator_pulley', bottom)
add('create:hose_pulley', bottom)
add('create:gantry_carriage')
add('create:blaze_burner', top)
add('create:steam_engine')
# A tank window is see-through but solid: measure it as the plain wall.
add('create:fluid_tank', fixed={'shape': 'plain'})
add('create:encased_fan', facing)
add('create:mechanical_pump')
add('create:mechanical_press', bottom)
add('create:mechanical_mixer', bottom)
add('create:millstone', top)
add('create:mechanical_drill', facing)
add('create:mechanical_saw', facing)
add('create:deployer', facing)
add('create:creative_motor')
add('create:flywheel', flywheel_rim)
for dye in DYES:
    if dye != 'orange':
        add(f'create:{dye}_nixie_tube', measure='create:nixie_tube')
add('create:nixie_tube')
add('create:analog_lever', lever_swing)
add('create:stockpile_switch')
add('create:content_observer')
add('create:redstone_link', facing)
UNLIT = {'powered': 'false', 'powering': 'false'}
add('create:pulse_repeater', top, fixed=UNLIT)
add('create:pulse_extender', top, fixed=UNLIT)
add('create:pulse_timer', top, fixed=UNLIT)
add('create:powered_latch', top, fixed=UNLIT)
add('create:powered_toggle_latch', top, fixed=UNLIT)
add('create:contraption_controls', max_depth=4)
add('create:sticker', facing)
add('create:portable_storage_interface', facing)
add('create:copper_backtank')
add('create:netherite_backtank', measure='create:copper_backtank')
add('create:basin')
add('create:depot', top)
add('create:item_drain')
add('create:spout')
add('create:item_vault')
# Vanilla
add('minecraft:lever', lever_swing)
add('minecraft:repeater', top, fixed=dict(UNLIT, locked='false'))  # the lock bar is not a seat
add('minecraft:comparator', top, fixed=UNLIT)
add('minecraft:daylight_detector', top)
add('minecraft:furnace')
add('minecraft:blast_furnace')
add('minecraft:smoker')
add('minecraft:composter', top)
add('minecraft:cauldron', top)
add('minecraft:water_cauldron', top)
add('minecraft:lava_cauldron', top)
add('minecraft:powder_snow_cauldron', top)
add('minecraft:beehive')
add('minecraft:bee_nest')
add('minecraft:respawn_anchor')
add('minecraft:jukebox')
add('minecraft:note_block')
add('minecraft:observer')
add('minecraft:target')
add('minecraft:redstone_lamp')
add('minecraft:piston')
add('minecraft:sticky_piston')
add('#minecraft:doors', measure='minecraft:iron_door')
add('#minecraft:trapdoors', measure='minecraft:iron_trapdoor')
add('minecraft:sculk_sensor', top)
add('minecraft:calibrated_sculk_sensor', top)
add('minecraft:hopper', top)


def table_holder():
    """This mod's holder, not in the jars: flat under the foot, beside the foot (its lower half) and never on the ball
    joint, so the port stays clear of a tilted panel."""
    return {f'facing={up}': ' '.join('x' if f == up else '0' if f == OPPOSITE[up] else '0' + OPPOSITE[up][0]
                                     for f in FACES) for up in sorted(FACES)}


# Parts that a renderer always draws and the port can stand on, per state.
def gauge_heads(head):
    """The dial heads Create's GaugeRenderer puts on the sides of a gauge (authored facing east)."""
    turns = {'east': 0, 'south': 90, 'west': 180, 'north': 270}

    def partials(state):
        facing_dir = state.get('facing', 'up')
        axis = shaft_axis(state)
        result = []
        for face, y in turns.items():
            if face == OPPOSITE[facing_dir] or AXES[face][0] == axis or (axis == 1 and face != facing_dir):
                continue
            result += [('create:block/gauge/dial', 0, y), (head, 0, y)]
        return result
    return partials


PARTIALS = {
    'simulated:altitude_sensor': lambda state: [('simulated:block/altitude_sensor/radial_case', 0, 0)],
    'create:speedometer': gauge_heads('create:block/gauge/speedometer/head'),
    'create:stressometer': gauge_heads('create:block/gauge/stressometer/head'),
}


# ---------------------------------------------------------------- jar reading

class Assets:
    def __init__(self, jars):
        self.archives = []
        self.alphas = {}
        for jar in jars:
            self._open(zipfile.ZipFile(jar))

    def _open(self, archive):
        self.archives.append(archive)
        for name in archive.namelist():
            if name.startswith('META-INF/jarjar/') and name.endswith('.jar'):
                self._open(zipfile.ZipFile(io.BytesIO(archive.read(name))))

    def read(self, path):
        for archive in self.archives:
            try:
                return archive.read(path)
            except KeyError:
                continue
        raise FileNotFoundError(path)

    def alpha(self, rid):
        """The alpha of a texture, or None when it is not in the jars or has no holes."""
        if rid not in self.alphas:
            namespace, path = rid.split(':', 1) if ':' in rid else ('minecraft', rid)
            try:
                width, height, rows = png_alpha(self.read(f'assets/{namespace}/textures/{path}.png'))
                holes = any(a < CUTOUT_ALPHA for row in rows for a in row)
                self.alphas[rid] = (width, height, rows) if holes else None
            except FileNotFoundError:
                self.alphas[rid] = None
        return self.alphas[rid]

    def json(self, kind, rid):
        namespace, path = rid.split(':', 1) if ':' in rid else ('minecraft', rid)
        return json.loads(self.read(f'assets/{namespace}/{kind}/{path}.json'))


# ---------------------------------------------------------------- model geometry

def rotate_point(p, axis, degrees, origin=(8, 8, 8), rescale=False):
    angle = math.radians(degrees)
    c, s = math.cos(angle), math.sin(angle)
    x, y, z = (p[i] - origin[i] for i in range(3))
    if rescale and degrees:
        k = 1 / math.cos(angle)
        if axis == 'x':
            y, z = y * k, z * k
        elif axis == 'y':
            x, z = x * k, z * k
        else:
            x, y = x * k, y * k
    if axis == 'x':
        y, z = y * c - z * s, y * s + z * c
    elif axis == 'y':
        x, z = x * c + z * s, -x * s + z * c
    else:
        x, y = x * c - y * s, x * s + y * c
    return (x + origin[0], y + origin[1], z + origin[2])


# Corners of each face in the order of its uv corners (u1,v1) (u2,v1) (u2,v2) (u1,v2).
CORNERS = {
    'up': lambda f, t: [(f[0], t[1], f[2]), (t[0], t[1], f[2]), (t[0], t[1], t[2]), (f[0], t[1], t[2])],
    'down': lambda f, t: [(f[0], f[1], t[2]), (t[0], f[1], t[2]), (t[0], f[1], f[2]), (f[0], f[1], f[2])],
    'north': lambda f, t: [(t[0], t[1], f[2]), (f[0], t[1], f[2]), (f[0], f[1], f[2]), (t[0], f[1], f[2])],
    'south': lambda f, t: [(f[0], t[1], t[2]), (t[0], t[1], t[2]), (t[0], f[1], t[2]), (f[0], f[1], t[2])],
    'west': lambda f, t: [(f[0], t[1], f[2]), (f[0], t[1], t[2]), (f[0], f[1], t[2]), (f[0], f[1], f[2])],
    'east': lambda f, t: [(t[0], t[1], t[2]), (t[0], t[1], f[2]), (t[0], f[1], f[2]), (t[0], f[1], t[2])],
}

DEFAULT_UV = {
    'down': lambda f, t: (f[0], 16 - t[2], t[0], 16 - f[2]), 'up': lambda f, t: (f[0], f[2], t[0], t[2]),
    'north': lambda f, t: (16 - t[0], 16 - t[1], 16 - f[0], 16 - f[1]),
    'south': lambda f, t: (f[0], 16 - t[1], t[0], 16 - f[1]), 'west': lambda f, t: (f[2], 16 - t[1], t[2], 16 - f[1]),
    'east': lambda f, t: (16 - t[2], 16 - t[1], 16 - f[2], 16 - f[1]),
}
CUTOUT_ALPHA = 26  # Minecraft's cutout layer drops texels under a tenth of full alpha.


def png_alpha(data):
    """(width, height, rows of alpha) of a PNG; an animated strip keeps its first frame."""
    position, header, palette_alpha, packed = 8, None, b'', []
    while position < len(data):
        size = struct.unpack('>I', data[position:position + 4])[0]
        kind, body = data[position + 4:position + 8], data[position + 8:position + 8 + size]
        if kind == b'IHDR':
            header = struct.unpack('>IIBB', body[:10])
        elif kind == b'tRNS':
            palette_alpha = body
        elif kind == b'IDAT':
            packed.append(body)
        position += 12 + size
    width, height, depth, colour = header
    channels = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[colour]
    stride = (width * channels * depth + 7) // 8
    step = max(1, channels * depth // 8)
    raw = zlib.decompress(b''.join(packed))
    previous = bytearray(stride)
    alpha = []
    for y in range(min(height, width)):
        kind = raw[y * (stride + 1)]
        line = bytearray(raw[y * (stride + 1) + 1:(y + 1) * (stride + 1)])
        for i in range(stride):
            a = line[i - step] if i >= step else 0
            b = previous[i]
            c = previous[i - step] if i >= step else 0
            p = a + b - c
            paeth = a if abs(p - a) <= abs(p - b) and abs(p - a) <= abs(p - c) else b if abs(p - b) <= abs(p - c) else c
            line[i] = (line[i] + (0, a, b, (a + b) // 2, paeth)[kind]) & 255
        previous = line
        if colour == 6:
            row = [line[x * 4 * (depth // 8) + 3 * (depth // 8)] for x in range(width)]
        elif colour == 4:
            row = [line[x * 2 * (depth // 8) + depth // 8] for x in range(width)]
        elif colour == 3:
            indexes = [(line[x * depth // 8] >> (8 - depth - x * depth % 8)) & ((1 << depth) - 1) for x in range(width)]
            row = [palette_alpha[i] if i < len(palette_alpha) else 255 for i in indexes]
        else:
            row = [255] * width
        alpha.append(row)
    return width, len(alpha), alpha


def lerp(a, b, k):
    return tuple(x + (y - x) * k for x, y in zip(a, b))


def face_quads(element, side, face, image):
    """The quad of a face, or only the parts of it that its cutout texture draws."""
    f, t = element['from'], element['to']
    quad = CORNERS[side](f, t)
    if image is None:
        return [quad]
    width, height, alpha = image
    u1, v1, u2, v2 = face.get('uv') or DEFAULT_UV[side](f, t)
    uvs = [(u1, v1), (u2, v1), (u2, v2), (u1, v2)]
    for _ in range(face.get('rotation', 0) // 90):
        uvs = [uvs[3], uvs[0], uvs[1], uvs[2]]

    def texels(a, b):
        return max(1, round(abs(b[0] - a[0]) * width / 16 + abs(b[1] - a[1]) * height / 16))

    columns, rows = texels(uvs[0], uvs[1]), texels(uvs[0], uvs[3])
    cells, holes = [], False
    for j in range(rows):
        for i in range(columns):
            s, r = (i + .5) / columns, (j + .5) / rows
            u, v = lerp(lerp(uvs[0], uvs[1], s), lerp(uvs[3], uvs[2], s), r)
            if alpha[min(height - 1, max(0, int(v * height / 16)))][min(width - 1, max(0, int(u * width / 16)))] < CUTOUT_ALPHA:
                holes = True
                continue

            def at(a, b):
                return lerp(lerp(quad[0], quad[1], a), lerp(quad[3], quad[2], a), b)

            cells.append([at(i / columns, j / rows), at((i + 1) / columns, j / rows),
                          at((i + 1) / columns, (j + 1) / rows), at(i / columns, (j + 1) / rows)])
    return cells if holes else [quad]


def element_triangles(element, images=lambda _: None):
    rotation = element.get('rotation')
    result = []
    for side, face in element.get('faces', {}).items():
        for quad in face_quads(element, side, face, images(face.get('texture'))):
            if rotation and 'axis' in rotation:
                quad = [rotate_point(p, rotation['axis'], rotation['angle'], rotation.get('origin', (8, 8, 8)),
                                     rotation.get('rescale', False)) for p in quad]
            # Uv order runs clockwise seen from outside; the measurement wants outward normals.
            result.append((quad[0], quad[2], quad[1], True))
            result.append((quad[0], quad[3], quad[2], True))
    return result


def obj_triangles(assets, rid):
    namespace, path = rid.split(':', 1)
    vertices, result = [], []
    for line in assets.read(f'assets/{namespace}/{path}').decode('utf-8').splitlines():
        parts = line.split()
        if not parts:
            continue
        if parts[0] == 'v':
            vertices.append(tuple(float(v) * 16 for v in parts[1:4]))
        elif parts[0] == 'f':
            index = [int(p.split('/')[0]) for p in parts[1:]]
            points = [vertices[i - 1 if i > 0 else i] for i in index]
            for k in range(1, len(points) - 1):
                result.append((points[0], points[k], points[k + 1], False))
    return result


def model_triangles(assets, rid, inherited=None):
    """Triangles of a model in pixels, following parents and NeoForge's obj and composite loaders."""
    chain = []
    while rid and not rid.startswith('builtin/'):
        data = assets.json('models', rid)
        chain.append(data)
        rid = data.get('parent')
    variables = {}
    for data in reversed(chain):
        variables.update(data.get('textures', {}))
    variables.update(inherited or {})

    def images(own):
        def image(reference):
            for _ in range(8):
                if not isinstance(reference, str) or not reference.startswith('#'):
                    break
                reference = own.get(reference[1:])
            return assets.alpha(reference) if isinstance(reference, str) else None
        return image

    for data in chain:
        loader = data.get('loader')
        if loader == 'neoforge:obj':
            return obj_triangles(assets, data['model'])
        if loader == 'neoforge:composite':
            result = []
            for child in data['children'].values():
                own = dict(variables, **child.get('textures', {}))
                if 'elements' in child:
                    for element in child['elements']:
                        result += element_triangles(element, images(own))
                elif child.get('loader') == 'neoforge:obj':
                    result += obj_triangles(assets, child['model'])
                elif child.get('parent'):
                    result += model_triangles(assets, child['parent'], own)
            return result
        if 'elements' in data:
            return [t for element in data['elements'] for t in element_triangles(element, images(variables))]
    return []


def turned(triangles, x=0, y=0):
    """Blockstate rotation: x first, then y, clockwise in quarter turns as Minecraft applies them."""
    def turn(p):
        px, py, pz = p
        for _ in range((x // 90) % 4):
            py, pz = pz, 16 - py
        for _ in range((y // 90) % 4):
            px, pz = 16 - pz, px
        return (px, py, pz)
    return [(turn(a), turn(b), turn(c), o) for a, b, c, o in triangles]


# ---------------------------------------------------------------- blockstates

def conditions(when):
    for key, value in when.items():
        if key in ('OR', 'AND'):
            for child in value:
                yield from conditions(child)
        else:
            yield key, str(value)


def properties(blockstate):
    """Every property the blockstate file names, with the values it names."""
    values = {}
    if 'variants' in blockstate:
        for key in blockstate['variants']:
            for part in filter(None, key.split(',')):
                name, value = part.split('=')
                values.setdefault(name, set()).add(value)
    else:
        for part in blockstate['multipart']:
            for name, value in conditions(part.get('when', {})):
                values.setdefault(name, set()).update(value.lstrip('!').split('|'))
    for name, found in values.items():
        if found <= {'true', 'false'}:
            found.update({'true', 'false'})
    return {name: sorted(found) for name, found in values.items()}


def matches(when, state):
    if 'OR' in when:
        return any(matches(c, state) for c in when['OR'])
    if 'AND' in when:
        return all(matches(c, state) for c in when['AND'])
    return all(state.get(k) in str(v).split('|') for k, v in when.items())


def state_models(blockstate, state):
    picks = []
    if 'variants' in blockstate:
        for key, value in blockstate['variants'].items():
            want = dict(part.split('=') for part in key.split(',') if part)
            if all(state.get(k) == v for k, v in want.items()):
                picks.append(value)
                break
        else:
            return None
    else:
        picks = [p['apply'] for p in blockstate['multipart'] if 'when' not in p or matches(p['when'], state)]
    result = []
    for pick in picks:
        if isinstance(pick, list):
            pick = pick[0]
        result.append((pick['model'], pick.get('x', 0), pick.get('y', 0)))
    return result


# ---------------------------------------------------------------- mounting

def sub(a, b):
    return (a[0] - b[0], a[1] - b[1], a[2] - b[2])


def cross(a, b):
    return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])


def dot(a, b):
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def depth_map(triangles, face):
    """Depth below the face of the first drawn surface, per pixel; None where nothing is in the way."""
    axis, sign, ua, va = AXES[face]
    direction = [0, 0, 0]
    direction[axis] = -sign
    start = 32 if sign > 0 else -16
    prepared = []
    for a, b, c, one_sided in triangles:
        e1, e2 = sub(b, a), sub(c, a)
        if one_sided and dot(cross(e1, e2), direction) >= -1e-9:
            continue
        us, vs = (a[ua], b[ua], c[ua]), (a[va], b[va], c[va])
        prepared.append((a, e1, e2, min(us), max(us), min(vs), max(vs)))
    grid = {}
    for v in range(16):
        for u in range(16):
            origin = [0, 0, 0]
            origin[axis] = start
            origin[ua] = u + 0.5 + 1e-4
            origin[va] = v + 0.5 + 2e-4
            best = None
            for a, e1, e2, u0, u1, v0, v1 in prepared:
                if not (u0 <= origin[ua] <= u1 and v0 <= origin[va] <= v1):
                    continue
                p = cross(direction, e2)
                det = dot(e1, p)
                if abs(det) < 1e-9:
                    continue
                s = sub(origin, a)
                bu = dot(s, p) / det
                if bu < -1e-7 or bu > 1 + 1e-7:
                    continue
                q = cross(s, e1)
                bv = dot(direction, q) / det
                if bv < -1e-7 or bu + bv > 1 + 1e-7:
                    continue
                t = dot(e2, q) / det
                if t >= 0 and (best is None or t < best):
                    best = t
            grid[(u, v)] = None if best is None or best > 32 else round(best - 16, 2)
    return grid


def stand(grid, du, dv, max_depth):
    """(depth, share of the foot touching) for the foot moved by (du, dv) pixels, or None if it cannot stand."""
    values = [grid[(u + du, v + dv)] for v in FOOT for u in FOOT]
    hits = sorted(d for d in values if d is not None)
    if not hits:
        return None
    support = hits[min(len(hits) - 1, IGNORED_PIXELS)]
    # A curved or grooved surface may only give enough contact one pixel further in.
    for depth in (max(0, math.ceil(support - 0.01)) + extra for extra in (0, 1)):
        share = sum(1 for d in hits if d <= depth + 0.01) / len(values)
        if depth <= max_depth and share >= MIN_CONTACT:
            return depth, share
    return None


def flat_quads(triangles):
    """Axis-aligned quads as (axis, outward sign, low corner, high corner); triangles come in quad pairs."""
    out = []
    for i in range(0, len(triangles) - 1, 2):
        points = triangles[i][:3] + triangles[i + 1][:3]
        normal = cross(sub(points[1], points[0]), sub(points[2], points[0]))
        axes = [k for k in range(3) if abs(normal[k]) > 1e-6]
        if len(axes) == 1:
            out.append((axes[0], 1 if normal[axes[0]] > 0 else -1,
                        [min(p[k] for p in points) for k in range(3)], [max(p[k] for p in points) for k in range(3)]))
    return out


def covered(quads, point, axis, sign):
    """True if a face of the block further out along the normal hides this point."""
    return any(a == axis and (high[a] - point[a]) * sign > 1e-3
               and all(low[k] <= point[k] <= high[k] for k in range(3) if k != a)
               for a, _, low, high in quads)


def fights(quads, face, depth, du, dv):
    """True if a visible side or top of the port would be coplanar with a face of the block looking the same way,
    which the game draws as flickering (z-fighting)."""
    axis, sign, ua, va = AXES[face]
    foot = (16 if sign > 0 else 0) - sign * depth
    for (u0, h0, v0), (u1, h1, v1) in PORT:
        low, high = [0, 0, 0], [0, 0, 0]
        low[axis], high[axis] = sorted((foot + sign * h0, foot + sign * h1))
        low[ua], high[ua] = u0 + du, u1 + du
        low[va], high[va] = v0 + dv, v1 + dv
        planes = [(axis, sign, high[axis] if sign > 0 else low[axis])]
        planes += [(side, s, (high if s > 0 else low)[side]) for side in (ua, va) for s in (-1, 1)]
        for a, s, at in planes:
            for qa, qs, qlow, qhigh in quads:
                if qa != a or qs != s or abs((qhigh[a] if s > 0 else qlow[a]) - at) > 1e-3:
                    continue
                first, second = [(max(low[k], qlow[k]), min(high[k], qhigh[k])) for k in range(3) if k != a]
                if first[1] - first[0] <= 0 or second[1] - second[0] <= 0 or (
                        (first[1] - first[0]) * (second[1] - second[0]) <= 0.5):
                    continue
                middle = [(first[0] + first[1]) / 2 + 0.01, (second[0] + second[1]) / 2 + 0.02]
                point = [at if k == a else middle.pop(0) for k in range(3)]
                if not covered(quads, point, a, s):
                    return True
    return False


def settle(quads, face, depth, du, dv, max_depth):
    """The depth nearest to the measured one at which the port does not z-fight; deeper before shallower."""
    for candidate in (depth, depth + 1, depth - 1, depth + 2):
        if 0 <= candidate <= max_depth and not fights(quads, face, candidate, du, dv):
            return candidate
    return depth


def shifts(face):
    """In-plane directions of a face, the one towards the floor first."""
    return [d for d in ['down', 'north', 'south', 'west', 'east', 'up'] if AXES[d][0] != AXES[face][0]]


def slits(grid, du, dv, depth):
    """Lines under the foot that a side view sees through: the block is there, but a few pixels further in."""
    worst = 0
    for along_u in (True, False):
        count = 0
        for line in FOOT:
            found = [grid[(k, line + dv) if along_u else (line + du, k)] for k in range(16)]
            nearest = min((d for d in found if d is not None), default=None)
            count += nearest is not None and depth + 0.5 < nearest <= depth + BURIED + 0.5
        worst = max(worst, count)
    return worst


def seat(grid, du, dv, depth, max_depth):
    """A port held off its block by a few pipes or a rim looks like it floats: it goes down to the surface behind
    them, and they end up inside it."""
    values = [grid[(u + du, v + dv)] for v in FOOT for u in FOOT]

    def share(at):
        return sum(1 for d in values if d is not None and d <= at + 0.01) / len(values)

    def full_lines(at):
        rows = [values[i:i + len(FOOT)] for i in range(0, len(values), len(FOOT))]
        return sum(all(d is not None and d <= at + 0.01 for d in line) for line in rows + list(zip(*rows)))

    if share(depth) >= RESTING or slits(grid, du, dv, depth) < SLITS:
        return depth
    for deeper in range(depth + 1, min(max_depth, depth + BURIED) + 1):
        # A surface or a ledge right across the foot; torches and posts behind do not count.
        solid = share(deeper) >= SURFACE or full_lines(deeper) >= full_lines(depth) + LEDGE
        if solid and share(deeper) >= RESTING and not slits(grid, du, dv, deeper):
            return deeper
    return depth


def mount(triangles, face, max_depth):
    grid = depth_map(triangles, face)
    quads = flat_quads(triangles)
    centred = stand(grid, 0, 0, max_depth)
    ua, va = AXES[face][2], AXES[face][3]
    choice, offset, letter = centred, (0, 0), ''
    # A port that stands on less than half its foot moves over when that puts clearly more of it on the block.
    if not centred or centred[1] < HANGING:
        best = None
        for direction in shifts(face):
            vector = VECTORS[direction]
            moved = (vector[ua] * SHIFT_PIXELS, vector[va] * SHIFT_PIXELS)
            found = stand(grid, moved[0], moved[1], max_depth)
            if not found:
                continue
            if centred and (found[0] > centred[0] or found[1] < centred[1] + BETTER):
                continue
            if best is None or (found[0], -found[1]) < best[0]:
                best = ((found[0], -found[1]), found, moved, direction[0])
        if best:
            choice, offset, letter = best[1], best[2], best[3]
    if not choice:
        return 'x'
    depth = seat(grid, offset[0], offset[1], choice[0], max_depth)
    return f'{settle(quads, face, depth, offset[0], offset[1], max_depth)}{letter}'


def block_mounts(assets, block, forbid, max_depth, fixed):
    """{state tuple: (six entries)} for every state of the block's blockstate file."""
    blockstate = assets.json('blockstates', block)
    props = properties(blockstate)
    names = sorted(props)
    cache = {}
    table = {}
    for combo in product(*(props[n] for n in names)):
        state = dict(zip(names, combo))
        drawn = dict(state, **{k: v for k, v in fixed.items() if k in state})
        models = state_models(blockstate, drawn)
        if models is None:
            continue
        key = tuple(models + PARTIALS.get(block, lambda _: [])(drawn))
        if key not in cache:
            triangles = []
            for rid, x, y in key:
                triangles += turned(model_triangles(assets, rid), x, y)
            cache[key] = [mount(triangles, face, max_depth) for face in FACES]
        entries = list(cache[key])
        for face in forbid(state):
            entries[FACES.index(face)] = 'x'
        table[combo] = tuple(entries)
    return names, table


def reduced(names, table):
    """Drops every property that never changes the result."""
    names = list(names)
    for name in list(names):
        index = names.index(name)
        merged = {}
        if all(merged.setdefault(k[:index] + k[index + 1:], v) == v for k, v in table.items()):
            names.pop(index)
            table = merged
    return names, table


def build(assets):
    values = {}
    for block, (measured, forbid, max_depth, fixed) in CATALOG.items():
        names, table = reduced(*block_mounts(assets, measured, forbid, max_depth, fixed))
        states = {','.join(f'{n}={v}' for n, v in zip(names, combo)): ' '.join(entries)
                  for combo, entries in sorted(table.items())}
        values[block] = {'states': states}
    return values


def main():
    parser = argparse.ArgumentParser(description=__doc__.split('\n\n')[0])
    parser.add_argument('--jar', action='append', required=True, help='a jar holding block assets (repeatable)')
    parser.add_argument('--out', default=str(OUTPUT))
    parser.add_argument('--report', action='store_true', help='print one line per block and state')
    args = parser.parse_args()
    values = build(Assets(args.jar))
    values['aeronautics_fly_by_instruments:table_holder'] = {'states': table_holder()}
    out = Path(args.out)
    out.parent.mkdir(parents=True, exist_ok=True)
    lines = ['{', '  "values": {']
    blocks = list(values)
    for i, block in enumerate(blocks):
        states = values[block]['states']
        lines.append(f'    "{block}": {{"states": {{')
        rows = [f'      "{key}": "{entry}"' for key, entry in states.items()]
        lines.append(',\n'.join(rows))
        lines.append('    }}' + (',' if i + 1 < len(blocks) else ''))
    lines += ['  }', '}']
    out.write_text('\n'.join(lines) + '\n', encoding='utf-8')
    if args.report:
        for block, value in values.items():
            for key, entry in value['states'].items():
                print(f'{block} [{key}] {entry}')
    print(f'{len(values)} blocks, {sum(len(v["states"]) for v in values.values())} states -> {out}', file=sys.stderr)


if __name__ == '__main__':
    main()
