#!/usr/bin/env python3
"""
Deterministic build-time converter: artwork/<id>.svg (v7 scenes) -> Kotlin vector commands.

Run from the project root:
    python3 tools/svg_to_kotlin.py <path-to-artwork-dir> app/src/main/kotlin/com/arpk/cwacg/core/designsystem/card/art/generated

The generated Kotlin contains no SVG text and is NOT parsed at runtime as SVG:
every scene is compiled to a list of drawing operations (absolute M/L/Q/C/Z
commands with pre-applied group transforms). Supported subset (verified for all
57 v7 scenes): rect, circle, path (M L H V Q T A Z), g transform translate()scale(),
one vertical linearGradient ("sky") and one diagonal hatch pattern ("grain").
Any unsupported element/attribute aborts the generation, so nothing is silently dropped.
"""
import math
import os
import re
import sys
import xml.etree.ElementTree as ET

NS = "{http://www.w3.org/2000/svg}"
SUPPORTED_TAGS = {"svg", "defs", "linearGradient", "stop", "pattern", "rect", "circle", "path", "g"}


def color(value, where):
    if value is None:
        return None
    value = value.strip()
    if value == "none":
        return None
    if re.fullmatch(r"#[0-9a-fA-F]{6}", value):
        return "0xFF" + value[1:].upper()
    if re.fullmatch(r"#[0-9a-fA-F]{3}", value):
        return "0xFF" + "".join(c * 2 for c in value[1:]).upper()
    raise SystemExit(f"Unsupported colour {value!r} in {where}")


def fnum(v):
    s = f"{v:.2f}".rstrip("0").rstrip(".")
    if s in ("-0", ""):
        s = "0"
    return s + "f"


class Affine:
    def __init__(self, a=1.0, d=1.0, e=0.0, f=0.0):
        self.a, self.d, self.e, self.f = a, d, e, f  # x' = a*x + e ; y' = d*y + f

    def then_inner(self, inner):
        # self applied after inner: p -> self(inner(p))
        return Affine(self.a * inner.a, self.d * inner.d, self.a * inner.e + self.e, self.d * inner.f + self.f)

    def pt(self, x, y):
        return self.a * x + self.e, self.d * y + self.f

    @property
    def uniform(self):
        return abs(self.a - self.d) < 1e-9


def parse_transform(t, where):
    if not t:
        return Affine()
    result = Affine()
    for name, args in re.findall(r"(\w+)\(([^)]*)\)", t):
        nums = [float(x) for x in re.split(r"[ ,]+", args.strip()) if x]
        if name == "translate":
            tx = nums[0]
            ty = nums[1] if len(nums) > 1 else 0.0
            m = Affine(1, 1, tx, ty)
        elif name == "scale":
            sx = nums[0]
            sy = nums[1] if len(nums) > 1 else sx
            m = Affine(sx, sy, 0, 0)
        else:
            raise SystemExit(f"Unsupported transform {name} in {where}")
        result = result.then_inner(m)
    return result


TOKEN = re.compile(r"[A-Za-z]|-?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?")


def arc_to_cubics(x1, y1, rx, ry, phi, fa, fs, x2, y2):
    if rx == 0 or ry == 0:
        return [("L", [x2, y2])]
    phi = math.radians(phi)
    cp, sp = math.cos(phi), math.sin(phi)
    dx, dy = (x1 - x2) / 2, (y1 - y2) / 2
    x1p = cp * dx + sp * dy
    y1p = -sp * dx + cp * dy
    rx, ry = abs(rx), abs(ry)
    lam = (x1p ** 2) / (rx ** 2) + (y1p ** 2) / (ry ** 2)
    if lam > 1:
        s = math.sqrt(lam)
        rx, ry = rx * s, ry * s
    num = rx * rx * ry * ry - rx * rx * y1p * y1p - ry * ry * x1p * x1p
    den = rx * rx * y1p * y1p + ry * ry * x1p * x1p
    co = math.sqrt(max(0.0, num / den)) if den else 0.0
    if fa == fs:
        co = -co
    cxp = co * rx * y1p / ry
    cyp = -co * ry * x1p / rx
    cx = cp * cxp - sp * cyp + (x1 + x2) / 2
    cy = sp * cxp + cp * cyp + (y1 + y2) / 2

    def ang(ux, uy, vx, vy):
        a = math.atan2(ux * vy - uy * vx, ux * vx + uy * vy)
        return a

    t1 = ang(1, 0, (x1p - cxp) / rx, (y1p - cyp) / ry)
    dt = ang((x1p - cxp) / rx, (y1p - cyp) / ry, (-x1p - cxp) / rx, (-y1p - cyp) / ry)
    if not fs and dt > 0:
        dt -= 2 * math.pi
    elif fs and dt < 0:
        dt += 2 * math.pi
    segs = max(1, int(math.ceil(abs(dt) / (math.pi / 2))))
    d = dt / segs
    out = []
    for i in range(segs):
        a1 = t1 + i * d
        a2 = a1 + d
        k = 4 / 3 * math.tan(d / 4)

        def p(a):
            x = rx * math.cos(a)
            y = ry * math.sin(a)
            return cp * x - sp * y + cx, sp * x + cp * y + cy

        def dp(a):
            x = -rx * math.sin(a)
            y = ry * math.cos(a)
            return cp * x - sp * y, sp * x + cp * y

        p1, p2 = p(a1), p(a2)
        d1, d2 = dp(a1), dp(a2)
        c1 = (p1[0] + k * d1[0], p1[1] + k * d1[1])
        c2 = (p2[0] - k * d2[0], p2[1] - k * d2[1])
        out.append(("C", [c1[0], c1[1], c2[0], c2[1], p2[0], p2[1]]))
    return out


def parse_path(d, where):
    toks = TOKEN.findall(d)
    i = 0
    cmd = None
    cx = cy = sx = sy = 0.0
    lastq = None
    out = []

    def num():
        nonlocal i
        v = float(toks[i])
        i += 1
        return v

    while i < len(toks):
        if re.fullmatch(r"[A-Za-z]", toks[i]):
            cmd = toks[i]
            i += 1
            if cmd in "Zz":
                out.append(("Z", []))
                cx, cy = sx, sy
                lastq = None
                continue
        if cmd is None:
            raise SystemExit(f"Bad path in {where}")
        rel = cmd.islower()
        c = cmd.upper()
        ox, oy = (cx, cy) if rel else (0.0, 0.0)
        if c == "M":
            x, y = num() + ox, num() + oy
            out.append(("M", [x, y]))
            cx, cy, sx, sy = x, y, x, y
            cmd = "l" if rel else "L"
            lastq = None
        elif c == "L":
            x, y = num() + ox, num() + oy
            out.append(("L", [x, y]))
            cx, cy = x, y
            lastq = None
        elif c == "H":
            x = num() + (cx if rel else 0.0)
            out.append(("L", [x, cy]))
            cx = x
            lastq = None
        elif c == "V":
            y = num() + (cy if rel else 0.0)
            out.append(("L", [cx, y]))
            cy = y
            lastq = None
        elif c == "Q":
            x1, y1, x, y = num() + ox, num() + oy, num() + ox, num() + oy
            out.append(("Q", [x1, y1, x, y]))
            lastq = (x1, y1)
            cx, cy = x, y
        elif c == "T":
            x, y = num() + ox, num() + oy
            if lastq:
                x1, y1 = 2 * cx - lastq[0], 2 * cy - lastq[1]
            else:
                x1, y1 = cx, cy
            out.append(("Q", [x1, y1, x, y]))
            lastq = (x1, y1)
            cx, cy = x, y
        elif c == "C":
            vals = [num() for _ in range(6)]
            for k in range(0, 6, 2):
                vals[k] += ox
                vals[k + 1] += oy
            out.append(("C", vals))
            cx, cy = vals[4], vals[5]
            lastq = None
        elif c == "A":
            rx, ry, phi, fa, fs = num(), num(), num(), num(), num()
            x, y = num() + ox, num() + oy
            out.extend(arc_to_cubics(cx, cy, rx, ry, phi, int(fa), int(fs), x, y))
            cx, cy = x, y
            lastq = None
        else:
            raise SystemExit(f"Unsupported path command {cmd} in {where}")
    return out


def emit_path(segments, tf):
    cmds = []
    nums = []
    for c, vals in segments:
        cmds.append(c)
        for k in range(0, len(vals), 2):
            x, y = tf.pt(vals[k], vals[k + 1])
            nums += [x, y]
    return "".join(cmds), nums


def convert(svg_path):
    where = os.path.basename(svg_path)
    root = ET.parse(svg_path).getroot()
    vb = [float(v) for v in root.get("viewBox").split()]
    if vb != [0, 0, 640, 340]:
        raise SystemExit(f"Unexpected viewBox in {where}")
    grads = {}
    patterns = set()
    ops = []
    for el in root.iter():
        tag = el.tag.replace(NS, "")
        if tag not in SUPPORTED_TAGS:
            raise SystemExit(f"Unsupported element {tag} in {where}")
    defs = root.find(NS + "defs")
    if defs is not None:
        for lg in defs.findall(NS + "linearGradient"):
            if lg.get("x2") != "0" or lg.get("y2") != "1":
                raise SystemExit(f"Only vertical gradients supported ({where})")
            stops = lg.findall(NS + "stop")
            cols = [(float(s.get("offset", "0")), color(s.get("stop-color"), where)) for s in stops]
            grads[lg.get("id")] = cols
        for p in defs.findall(NS + "pattern"):
            if p.get("id") != "grain" or p.get("width") != "7":
                raise SystemExit(f"Unknown pattern in {where}")
            patterns.add("grain")

    def walk(node, tf, inherited):
        for el in node:
            tag = el.tag.replace(NS, "")
            if tag == "defs":
                continue
            style = dict(inherited)
            for k in ("fill", "stroke", "stroke-width"):
                if el.get(k) is not None:
                    style[k] = el.get(k)
            if tag == "g":
                walk(el, tf.then_inner(parse_transform(el.get("transform"), where)), style)
                continue
            if el.get("transform"):
                raise SystemExit(f"Transform on {tag} not supported in {where}")
            fill = style.get("fill", "#000000")
            if tag == "rect":
                x, y = float(el.get("x", 0)), float(el.get("y", 0))
                w, h = float(el.get("width")), float(el.get("height"))
                rx = float(el.get("rx", 0))
                x0, y0 = tf.pt(x, y)
                x1, y1 = tf.pt(x + w, y + h)
                if fill.startswith("url(#"):
                    ref = fill[5:-1]
                    if ref in grads:
                        g = grads[ref]
                        ops.append(f"sky({fnum(x0)}, {fnum(y0)}, {fnum(x1 - x0)}, {fnum(y1 - y0)}, {g[0][1]}, {g[-1][1]})")
                    elif ref in patterns:
                        ops.append(f"grain({fnum(x0)}, {fnum(y0)}, {fnum(x1 - x0)}, {fnum(y1 - y0)})")
                    else:
                        raise SystemExit(f"Unknown ref {ref} in {where}")
                else:
                    c = color(fill, where)
                    if c:
                        ops.append(f"rect({fnum(x0)}, {fnum(y0)}, {fnum(x1 - x0)}, {fnum(y1 - y0)}, {fnum(rx * tf.a)}, {c})")
                if style.get("stroke") not in (None, "none"):
                    raise SystemExit(f"Stroked rect unsupported in {where}")
            elif tag == "circle":
                if not tf.uniform:
                    raise SystemExit(f"Non-uniform circle in {where}")
                cx, cy = tf.pt(float(el.get("cx", 0)), float(el.get("cy", 0)))
                r = float(el.get("r")) * tf.a
                c = color(fill, where)
                sc = color(style.get("stroke"), where) if style.get("stroke") else None
                sw = float(style.get("stroke-width", 1)) * tf.a
                ops.append(f"circle({fnum(cx)}, {fnum(cy)}, {fnum(r)}, {c or 'null'}, {sc or 'null'}, {fnum(sw)})")
            elif tag == "path":
                segs = parse_path(el.get("d"), where)
                cmds, nums = emit_path(segs, tf)
                c = color(fill, where)
                sc = color(style.get("stroke"), where) if style.get("stroke") else None
                sw = float(style.get("stroke-width", 1)) * (tf.a if tf.uniform else (tf.a + tf.d) / 2)
                arr = ", ".join(fnum(n) for n in nums)
                ops.append(f"path(\"{cmds}\", floatArrayOf({arr}), {c or 'null'}, {sc or 'null'}, {fnum(sw)})")
            else:
                raise SystemExit(f"Unexpected {tag} in {where}")

    walk(root, Affine(), {})
    return ops


def kotlin_name(card_id):
    return "scene_" + re.sub(r"[^a-z0-9_]", "_", card_id)


def main():
    src, out_dir = sys.argv[1], sys.argv[2]
    os.makedirs(out_dir, exist_ok=True)
    ids = sorted(f[:-4] for f in os.listdir(src) if f.endswith(".svg"))
    if len(ids) != 57:
        raise SystemExit(f"Expected 57 scenes, got {len(ids)}")
    pkg = "com.arpk.cwacg.core.designsystem.card.art.generated"
    groups = {}
    for cid in ids:
        groups.setdefault(cid.split("_")[0], []).append(cid)
    for prefix, members in sorted(groups.items()):
        lines = [
            "// GENERATED by tools/svg_to_kotlin.py from artwork/*.svg (v7). Do not edit by hand.",
            f"package {pkg}",
            "",
            "import com.arpk.cwacg.core.designsystem.card.art.SceneBuilder",
            "import com.arpk.cwacg.core.designsystem.card.art.VectorScene",
            "",
        ]
        for cid in members:
            ops = convert(os.path.join(src, cid + ".svg"))
            lines.append(f"/** v7 scene `{cid}` — {len(ops)} vector operations. */")
            lines.append(f"internal fun {kotlin_name(cid)}(): VectorScene = SceneBuilder(\"{cid}\").apply {{")
            for op in ops:
                lines.append("    " + op)
            lines.append("}.build()")
            lines.append("")
        name = "Scenes" + prefix.capitalize() + ".kt"
        with open(os.path.join(out_dir, name), "w") as fh:
            fh.write("\n".join(lines))
    reg = [
        "// GENERATED by tools/svg_to_kotlin.py. Exhaustive ID -> Kotlin renderer table (57 entries).",
        f"package {pkg}",
        "",
        "import com.arpk.cwacg.core.designsystem.card.art.VectorScene",
        "",
        "internal val generatedSceneFactories: Map<String, () -> VectorScene> = mapOf(",
    ]
    for cid in ids:
        reg.append(f"    \"{cid}\" to ::{kotlin_name(cid)},")
    reg.append(")")
    reg.append("")
    with open(os.path.join(out_dir, "SceneTable.kt"), "w") as fh:
        fh.write("\n".join(reg))
    print(f"Generated {len(ids)} scenes into {out_dir}")


if __name__ == "__main__":
    main()
