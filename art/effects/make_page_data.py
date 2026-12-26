"""python3 make_page_data.py <dev8 assets> <dev6 assets> page/data.js"""
import json,base64
import sys,os;N,O,OUT=sys.argv[1:4]
D={}
for r,n in((N,'shockwave'),(N,'raged_shockwave'),(O,'angel_zombie'),(O,'raged_angel_zombie')):
    g=json.load(open(f'{r}/geo/{n}.geo.json'))['minecraft:geometry'][0]
    D[n]=dict(tw=g['description']['texture_width'],th=g['description']['texture_height'],bones=g['bones'],anims=json.load(open(f'{r}/animations/{n}.animation.json'))['animations'],tex='data:image/png;base64,'+base64.b64encode(open(f'{r}/textures/entity/{n}.png','rb').read()).decode())
    q=f'{r}/textures/entity/{n}_glow.png'
    if os.path.exists(q): D[n]['glow']='data:image/png;base64,'+base64.b64encode(open(q,'rb').read()).decode()
with open(OUT,'w') as f:
    f.write('// 게임에 들어가는 geo, animation, 텍스처를 그대로 모은 파일\nconst MODELS = {\n'+',\n'.join(f'{json.dumps(k)}: {json.dumps(v,separators=(",",":"))}' for k,v in D.items())+'\n};\n')
