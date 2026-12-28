"""Generate the camera prop models (studio rigs, drone, gimbal, rotors and rail marker) and their palette texture.

Models are plain item models shown by client-only item displays (see cinema/Props.java). Lens faces +Z (south) once rendered,
so a prop with entity yaw 0 looks the same way a camera with yaw 0 does (the files are mirrored, see mirror_z).
"""
import json, os
from PIL import Image

A = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/lensbridge')
PAL = ['#12151d', '#272d37', '#495461', '#8595a3', '#b8c7cb', '#f0ecdf', '#e45229', '#ff973f',
       '#3c161c', '#ff302c', '#122640', '#236282', '#47bbcb', '#b3fff2', '#64533e', '#fadd86']
BLACK, BODY, SLATE, STEEL, SILVER, IVORY, VERMILION, ORANGE, OFF, RED, INK, BLUE, TEAL, ICE, BRASS, GOLD = range(16)

FINISHES = {
    'props': PAL,
    'polar': ['#101721','#c9d7d8','#f9f8ef','#416477','#89bac1','#ecfaff','#2ba3b1','#89ffdd',*PAL[8:]],
    'field': ['#211c17','#4b5336','#78805a','#90734e','#e3c59c','#d3a15b','#d78430','#f7da88',*PAL[8:]],
}
img = Image.new('RGBA', (16, 16))
os.makedirs(A + '/textures/item', exist_ok=True)
for finish, palette in FINISHES.items():
    for i, colour in enumerate(palette):
        x, y = (i % 4) * 4, (i // 4) * 4
        img.paste(colour, (x, y, x + 4, y + 4))
    img.save(f'{A}/textures/item/{finish}.png')


def uv(c):
    x0, y0 = (c % 4) * 4, (c // 4) * 4
    return [x0 + 0.5, y0 + 0.5, x0 + 3.5, y0 + 3.5]


def box(frm, to, c, rot=None):
    e = {'from': frm, 'to': to, 'faces': {f: {'uv': uv(c), 'texture': '#t'} for f in ('north', 'south', 'east', 'west', 'up', 'down')}}
    if rot:
        # mirror_z rewrites each element. Never mirror a shared leg rotation twice.
        e['rotation'] = rot.copy()
    return e


def mirror_z(e):
    # Item displays render items turned 180 degrees, so build the models facing -Z; on screen the lens faces +Z.
    f, t = e['from'], e['to']
    e['from'], e['to'] = [f[0], f[1], 16 - t[2]], [t[0], t[1], 16 - f[2]]
    if 'rotation' in e:
        r = e['rotation']
        r['origin'] = [r['origin'][0], r['origin'][1], 16 - r['origin'][2]]
        if r['axis'] in ('x', 'y'):
            r['angle'] = -r['angle']
    return e


def write(name, elements):
    elements = [mirror_z(e) for e in elements]
    os.makedirs(A + '/models/item', exist_ok=True)
    os.makedirs(A + '/items', exist_ok=True)
    for finish in FINISHES:
        suffix = '' if finish == 'props' else '_' + finish
        part = name + suffix
        texture = 'lensbridge:item/' + finish
        model = {'textures': {'t': texture, 'particle': texture}}
        if suffix:
            model['parent'] = 'lensbridge:item/' + name
        else:
            model['elements'] = elements
        with open(f'{A}/models/item/{part}.json', 'w') as file:
            json.dump(model, file, separators=(',', ':'))
        with open(f'{A}/items/{part}.json', 'w') as file:
            json.dump({'model': {'type': 'minecraft:model', 'model': f'lensbridge:item/{part}'}}, file, indent=1)


# Dimensions in sixteenths of a block. The optical axis goes through (8,8,8).
def block(x,y,z,w,h,d,c,rot=None):
    def point(k):
        return [round(a+k*b/2,4) for a,b in zip((x,y,z),(w,h,d))]
    return box(point(-1),point(1),c,rot)


def turn(axis, angle, origin=(8,8,8)):
    return dict(axis=axis,angle=angle,origin=list(origin))


def barrel(y,z,r,length,c):
    # An octagonal lens, assembled without coplanar faces.
    return [block(8,y,z,r*2,r*.91,length,c),block(8,y,z,r*.91,r*2,length-.02,c)] + [
        block(8,y,z,r*2,r*.91,length-.04,c,turn('z',a,(8,y,z))) for a in (-45,45)]


# A shoulder camera in a cast cage with twin rods, top grip, battery,
# side monitor, focus witness marks and a deep matte box.
head = [
    block(8,8,6.75,6,5,6.5,BODY), block(8,8,4,6.25,5.25,.55,SLATE),
    block(8,8,9.75,6.25,5.25,.65,SLATE), block(8,8,2.65,4.9,4.3,2.1,BLACK),
    block(8,8,1.54,3.75,2.7,.2,BODY), block(8,8,1.4,2.85,1.8,.13,INK),
    block(8,8.35,1.31,2.25,.32,.09,TEAL),block(7.35,7.8,1.31,1,.21,.09,IVORY),
    block(8,5.42,7.1,6.45,.45,8.3,BLACK),block(8,5,7.7,4.3,.52,5.6,STEEL),
    block(8,4.57,8,3.6,.42,3.6,BODY),block(8,4.28,8,2.9,.25,2.9,ORANGE),
    block(8,10.65,6.5,3.4,.38,5.5,STEEL),block(8,12.24,6.6,1.2,.75,6.3,BLACK),
    block(8,12.34,6.6,1.28,.34,4,SLATE),block(10.15,10.94,9.28,1.1,.6,.78,OFF),
    block(11.55,8,7,1.2,1.1,1.6,STEEL),block(12.36,8.5,7,.7,4.1,5.9,BLACK),
    block(12.77,8.5,7,.13,3.18,5,INK),block(12.87,8.2,7,.11,1.62,4.6,BLUE),
    block(12.95,8.65,6.7,.08,.36,3.9,TEAL),block(12.97,9.63,5.5,.1,.32,.7,RED),
    block(12.97,7.24,8.35,.1,.23,1.65,IVORY),
    block(4.88,8.92,6.96,.32,1.18,4.7,IVORY),block(4.67,8.92,8.48,.14,1.21,1.13,VERMILION)]
for z in (4.35,8.85):
    head.append(block(8,11.48,z,.86,1.6,.8,BODY))
for i in range(5):
    head.append(block(4.81,6.93,5.03+i*.8,.45,1.5,.32,BLACK))
for x in (5.75,10.25):
    head += [block(x,5.29,9.7,.43,.43,10.85,SILVER),block(x,5.3,13,.68,.77,.95,BODY)]
for z,r,d,color in [(10.44,2.17,.78,BLACK),(11,2,.4,VERMILION),(11.74,2.12,1.05,BODY),
                    (12.6,1.91,.72,STEEL),(13.26,2.14,.67,BLACK),(14.04,2.03,.97,SLATE),
                    (14.63,1.82,.27,BLACK),(14.81,1.48,.16,BLUE),(14.94,1.05,.16,INK)]:
    head.extend(barrel(8,z,r,d,color))
head += [block(7.42,8.74,15.06,.69,.47,.12,TEAL),block(7.22,8.94,15.14,.29,.26,.1,ICE),
         block(8,10.48,15.26,6.45,.42,3.42,BLACK), block(8,5.58,15,6.45,.42,2.9,BLACK),
         block(8,10.75,15.7,4.8,.17,2.4,SLATE)]
for x in (5.04,10.96):
    head.append(block(x,8,14.98,.42,4.72,2.95,BODY))
for z in (11.4,11.74,12.08):
    head.append(block(8,10.15,z,.3,.12,.13,GOLD))
write('tripod_head',head)
write('tally',[block(10.15,11.08,9.3,1.12,.56,.9,RED),block(10.15,11.12,9.78,.66,.3,.1,IVORY)])

# Three telescoping sticks, offset at the collar, with contact pads.
legs=[block(8,15.25,8,2.8,1.5,2.8,BLACK),block(8,14.5,8,3.4,.56,3.4,SLATE),
      block(8,13.4,8,1.05,2,1.05,SILVER),block(8,12.3,8,1.6,.56,1.6,VERMILION)]
for axis,angle,x,z in [('x',22.5,8,7.15),('z',22.5,8.85,8.88),('z',-22.5,7.15,8.88)]:
    rot=turn(axis,angle,(x,14.5,z))
    for y,w,h,col in [(14,1.34,1.12,STEEL),(10.64,.94,6.5,BODY),(7.65,1.2,.68,SLATE),
                      (7.28,1.16,.17,ORANGE),(4.1,.62,6.24,SILVER),(1.62,.91,.83,BODY),
                      (.05,.48,2.5,SLATE),(-.73,1.46,.63,BLACK)]:
        legs.append(block(x,y,z,w,h,w,col,rot))
write('tripod_legs',legs)

# Grounded dolly truck with two short rails, four wheels and locking hubs.
dolly=[block(8,9,8,16,1.15,15,SLATE),block(8,9.75,8,14.7,.4,14,BODY)]
for sign in (-1,1):
    x=8+sign*6.5
    dolly.extend([block(x,6,8,1,.8,30,STEEL),block(8,8.9,8+sign*7.6,7,.44,.22,ORANGE)])
    for front in (-1,1):
        z=8+front*5
        dolly.extend([block(x,7.5,z,2,2.3,2.1,BLACK),block(x+sign*1.07,7.5,z,.35,1.15,1.1,SILVER),
                      block(8,5.37,z,16,.54,1.5,BODY)])
write('dolly',dolly)

# Short counterbalanced jib. Lens over the front socket, sticks under the pivot. Rails span Z = -14 to +8.
jib=[block(8,8,8,3,2,3,SLATE),block(8,8,-8,4,3,4,BODY),
     block(8,8,-13.5,5.4,4,4,BLACK),block(8,8,-13.5,5.6,4.2,.8,ORANGE)]
for sign in (-1,1):
    jib.extend([block(8+sign,8,-3,.8,1.25,22,STEEL),block(8+sign*2.1,8,-8,.5,2,2,VERMILION)])
write('jib',jib)

# Quad with independent gimbal, exposed motor bells and a split-colour nose.
drone=[block(8,8,8,4.4,1.85,6.45,BODY),block(8,8.98,8.24,3.7,.74,5.9,IVORY),
       block(8,9.46,7.86,2.75,.35,3.87,SLATE),block(8,8.34,11.25,3.27,1.03,.51,VERMILION),
       block(8,8.3,4.64,2.22,.64,.52,BLACK),block(8,8.32,4.34,1.46,.3,.16,RED),
       block(8,7.1,10,1.82,.69,1.92,STEEL)]
for i in range(3):
    drone.append(block(7.45+i*.55,9.68,6.71,.32,.14,.68,ICE))
for sign in (-1,1):
    drone.append(block(8,8,8,1.21,.78,14,SLATE,turn('y',45*sign)))
    drone.append(block(8+sign*1.57,7.1,7.1,.46,1.3,2.6,BLACK))
    for front in (-1,1):
        x,z=8+sign*4.95,8+front*4.95
        drone.extend([block(x,7.66,z,1.9,1.4,1.9,BODY),block(x,8.65,z,1.65,.66,1.65,VERMILION if front>0 else STEEL),
                      block(x,9.13,z,1.18,.45,1.18,BLACK),block(x,6.74,z,1.26,.6,1.26,TEAL if front>0 else RED),
                      block(x,5.75,z,.55,1.45,.55,SLATE),block(x,4.97,z,.92,.34,1.29,BLACK)])
write('drone',drone)
write('gimbal',[block(8,8,8,2.52,2.16,2.18,BLACK),block(8,8,9.32,1.89,1.77,.61,STEEL),
                block(8,8,9.79,1.63,1.51,.41,INK),block(7.66,8.32,10.04,.68,.46,.14,TEAL)])
rotor=[block(8,8,8,.84,.42,.84,STEEL)]
for sign in (-1,1):
    rotor += [block(8+sign*1.96,8,8+sign*.18,3.16,.15,.64,BLACK),
              block(8+sign*3.61,8,8+sign*.18,.23,.17,.66,ORANGE)]
write('drone_rotor',rotor)
write('rail_marker',[block(8,8,8,1.35,1.35,1.35,BLACK),block(8,8,8,1.55,.54,1.55,ORANGE)])
print('Wrote studio equipment models')
