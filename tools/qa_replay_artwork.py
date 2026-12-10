#!/usr/bin/env python3
"""Re-emits generated Kotlin scene commands as SVG, rasterises both with rsvg-convert and reports pixel differences.
Run from the project root inside an empty scratch directory: python3 ../tools/qa_replay_artwork.py <generated-dir> <artwork-dir>"""
import re, glob, os, subprocess, sys
import numpy as np
from PIL import Image
import sys
gen=sys.argv[1] if len(sys.argv)>1 else 'app/src/main/kotlin/com/arpk/cwacg/core/designsystem/card/art/generated'
src=sys.argv[2] if len(sys.argv)>2 else 'design-sources/artwork'
def col(v):
    return None if v=='null' else '#'+v[4:]
scenes={}
for f in glob.glob(gen+'/Scenes*.kt'):
    cur=None
    for line in open(f):
        m=re.match(r'internal fun scene_\w+\(\): VectorScene = SceneBuilder\("([^"]+)"\)',line)
        if m: cur=m.group(1); scenes[cur]=[]; continue
        if cur and line.startswith('    '): scenes[cur].append(line.strip())
def f(x): return float(x.rstrip('f'))
out={}
for cid,ops in scenes.items():
    body=['<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 640 340" width="640" height="340">']
    gid=0
    for op in ops:
        name=op[:op.index('(')]; args=op[op.index('(')+1:-1]
        if name=='path':
            m=re.match(r'"(\w+)", floatArrayOf\(([^)]*)\), (\S+), (\S+), (\S+)',args)
            cmds,pts,fill,stroke,sw=m.groups(); pts=[f(p) for p in pts.split(', ')] if pts else []
            d=[];i=0
            for c in cmds:
                n={'M':2,'L':2,'Q':4,'C':6,'Z':0}[c]; d.append(c+' '.join(f'{p:g}' for p in pts[i:i+n])); i+=n
            fl=col(fill); st=col(stroke)
            body.append(f'<path d="{" ".join(d)}" fill="{fl or "none"}" stroke="{st or "none"}" stroke-width="{f(sw)}" stroke-linejoin="round"/>')
        else:
            a=[x.strip() for x in args.split(',')]
            if name=='sky':
                gid+=1; x,y,w,h=map(f,a[:4])
                body.append(f'<defs><linearGradient id="g{gid}" x2="0" y2="1"><stop stop-color="{col(a[4])}"/><stop offset="1" stop-color="{col(a[5])}"/></linearGradient></defs><rect x="{x}" y="{y}" width="{w}" height="{h}" fill="url(#g{gid})"/>')
            elif name=='grain':
                x,y,w,h=map(f,a)
                body.append(f'<defs><pattern id="gr" width="7" height="7" patternUnits="userSpaceOnUse"><path d="M0 7L7 0" stroke="#18221c" stroke-opacity=".10"/></pattern></defs><rect x="{x}" y="{y}" width="{w}" height="{h}" fill="url(#gr)"/>')
            elif name=='rect':
                x,y,w,h,rx=map(f,a[:5]); body.append(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{rx}" fill="{col(a[5])}"/>')
            elif name=='circle':
                cx,cy,r=map(f,a[:3]); fl=col(a[3]); st=col(a[4])
                body.append(f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="{fl or "none"}" stroke="{st or "none"}" stroke-width="{f(a[5])}"/>')
    body.append('</svg>')
    open(f'{cid}_gen.svg','w').write(''.join(body))
diffs=[]
for cid in sorted(scenes):
    subprocess.run(['rsvg-convert','-w','640','-h','340',f'{cid}_gen.svg','-o',f'{cid}_gen.png'],check=True)
    subprocess.run(['rsvg-convert','-w','640','-h','340',f'{src}/{cid}.svg','-o',f'{cid}_ref.png'],check=True)
    a=np.asarray(Image.open(f'{cid}_gen.png').convert('RGB'),dtype=np.int16); b=np.asarray(Image.open(f'{cid}_ref.png').convert('RGB'),dtype=np.int16)
    d=np.abs(a-b); diffs.append((cid, d.mean(), (d.max(axis=2)>32).mean()*100))
for cid,mean,pct in sorted(diffs,key=lambda x:-x[1])[:8]: print(f'{cid:28s} meanDiff={mean:.3f} pixels>32: {pct:.3f}%')
print('scenes', len(scenes), 'worst mean', max(d[1] for d in diffs))
