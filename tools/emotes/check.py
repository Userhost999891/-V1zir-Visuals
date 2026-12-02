"""Usage: python3 tools/emotes/check.py src/main/java/dev/v1zir/visuals/render/emote/Emote.java

Checks the emotes of Emote.java for limbs going through the torso, the head or each other.

Parses the builder calls (.rot/.shift with keyframes), samples every emote finely, poses the model parts as
ModelPart.applyTransform does (rotation Z*Y*X, about the pivot, model pixels, y down) and tests the boxes with the
separating axis test, each box shrunk a little so that touching is not counted, and the first pixels of an arm or a
leg below its pivot left out (the joint, where it always meets the torso).
"""
import math, re, sys

src = open(sys.argv[1]).read()
BONES = {'HEAD': 0, 'BODY': 1, 'RIGHT_ARM': 2, 'LEFT_ARM': 3, 'RIGHT_LEG': 4, 'LEFT_LEG': 5, 'ROOT': 6}

def parse():
    emotes = []
    block = src[src.index('static {'):]
    for m in re.finditer(r'add\(new Emote\("(\w+)", "[^"]*", Icons\.\w+, ([\d.]+)f, (true|false)\)(.*?)\);\n', block, re.S):
        name, length, chain = m.group(1), float(m.group(2)), m.group(4)
        rots, shifts = {}, {}
        for call in re.finditer(r'\.(rot|shift)\((\w+),\s*([^)]*)\)', chain):
            kind, bone, args = call.group(1), call.group(2), call.group(3)
            nums = [float(a.strip().rstrip('f')) if not a.strip().isalpha() else {'S': 1, 'OUT': 2, 'IN': 3}[a.strip()] for a in args.split(',')]
            keys = [nums[i:i + 5] for i in range(0, len(nums), 5)]
            (rots if kind == 'rot' else shifts)[BONES[bone]] = keys
        emotes.append((name, length, rots, shifts))
    return emotes

def ease(kind, t):
    if kind == 1: return -(math.cos(math.pi * t) - 1) / 2
    if kind == 2: return math.sin(t * math.pi / 2)
    if kind == 3: return 1 - math.cos(t * math.pi / 2)
    return t

def sample(keys, t):
    if t <= keys[0][0]: return keys[0][1:4]
    if t >= keys[-1][0]: return keys[-1][1:4]
    for a, b in zip(keys, keys[1:]):
        if t <= b[0]:
            f = ease(int(b[4]), (t - a[0]) / max(1e-5, b[0] - a[0]))
            return [a[1 + c] + (b[1 + c] - a[1 + c]) * f for c in range(3)]
    return keys[-1][1:4]

def rot_point(p, pitch, yaw, roll):
    x, y, z = p
    cx, sx = math.cos(pitch), math.sin(pitch)
    y, z = y * cx - z * sx, y * sx + z * cx
    cy, sy = math.cos(yaw), math.sin(yaw)
    x, z = x * cy + z * sy, -x * sy + z * cy
    cz, sz = math.cos(roll), math.sin(roll)
    x, y = x * cz - y * sz, x * sz + y * cz
    return (x, y, z)

def box(part, lo, hi, shrink=0.35):
    """The 8 corners of a cuboid lo..hi (part pixels), posed, shrunk a little; with its 3 axes."""
    (ox, oy, oz), (p, yw, r) = part
    lo = [l + shrink for l in lo]; hi = [h - shrink for h in hi]
    corners = []
    for i in range(8):
        c = (hi[0] if i & 1 else lo[0], hi[1] if i & 2 else lo[1], hi[2] if i & 4 else lo[2])
        x, y, z = rot_point(c, p, yw, r)
        corners.append((ox + x, oy + y, oz + z))
    axes = [rot_point(a, p, yw, r) for a in ((1, 0, 0), (0, 1, 0), (0, 0, 1))]
    return corners, axes

def cross(a, b):
    return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])

def overlap(b1, b2):
    """Separating axis test between two posed boxes; returns the smallest penetration depth (0 if apart)."""
    axes = b1[1] + b2[1] + [cross(a, b) for a in b1[1] for b in b2[1]]
    depth = 1e9
    for ax in axes:
        n = math.sqrt(sum(c * c for c in ax))
        if n < 1e-6: continue
        ax = tuple(c / n for c in ax)
        p1 = [sum(c[i] * ax[i] for i in range(3)) for c in b1[0]]
        p2 = [sum(c[i] * ax[i] for i in range(3)) for c in b2[0]]
        d = min(max(p1), max(p2)) - max(min(p1), min(p2))
        if d <= 0: return 0.0
        depth = min(depth, d)
    return depth

def pose(rots, shifts, t, slim):
    base = {0: (0, 0, 0), 1: (0, 0, 0), 2: (-5, 2.5 if slim else 2, 0), 3: (5, 2.5 if slim else 2, 0), 4: (-1.9, 12, 0), 5: (1.9, 12, 0)}
    parts = {}
    for b in range(6):
        ang = sample(rots[b], t) if b in rots else (0, 0, 0)
        o = list(base[b])
        if b in shifts:
            s = sample(shifts[b], t)
            o = [o[0] + s[0], o[1] - s[1], o[2] + s[2]]
        parts[b] = (tuple(o), tuple(a * math.pi / 180 for a in ang))
    return parts

def boxes(parts, slim):
    w = 3 if slim else 4
    out = {}
    out['head'] = box(parts[0], (-4, -8, -4), (4, 0, 4))
    out['torso'] = box(parts[1], (-4, 0, -2), (4, 12, 2))
    # Arms and legs below their joint (the first 3 pixels left out).
    out['right arm'] = box(parts[2], (-(w - 1), 1, -2), (1, 10, 2))
    out['left arm'] = box(parts[3], (-1, 1, -2), (w - 1, 10, 2))
    out['right leg'] = box(parts[4], (-2, 3, -2), (2, 12, 2))
    out['left leg'] = box(parts[5], (-2, 3, -2), (2, 12, 2))
    return out

PAIRS = [('right arm', 'torso'), ('left arm', 'torso'), ('right arm', 'head'), ('left arm', 'head'), ('right arm', 'left arm'),
         ('right leg', 'left leg'), ('right arm', 'right leg'), ('left arm', 'left leg')]

worst_all = 0
for name, length, rots, shifts in parse():
    worst = {}
    for slim in (False, True):
        steps = max(40, int(length / 0.01))
        for i in range(steps + 1):
            t = length * i / steps
            bx = boxes(pose(rots, shifts, t, slim), slim)
            for a, b in PAIRS:
                d = overlap(bx[a], bx[b])
                if d > worst.get((a, b), (0, 0))[0]: worst[(a, b)] = (d, t)
    bad = {k: v for k, v in worst.items() if v[0] > 0.15}
    print(f'EMOTE {name:8s}', 'OK' if not bad else '; '.join(f'{a} into {b} {d:.2f}px at t={t:.2f}' for (a, b), (d, t) in bad.items()))
    if bad: worst_all = 1
sys.exit(worst_all)
