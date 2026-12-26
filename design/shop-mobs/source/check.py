import json,sys,subprocess
from mobs import *
from PIL import ImageFilter,ImageChops
def bloom(n,r=10,k=.8):
    a=Image.open(f'out/{n}.png').convert('RGBA'); g=Image.open(f'out/{n}_g.png').convert('RGB'); q=g.resize((g.width//4,g.height//4),Image.BOX).filter(ImageFilter.GaussianBlur(r/4)).resize(g.size,Image.BICUBIC).point(lambda v:int(v*k))
    rgb=ImageChops.screen(a.convert('RGB'),q); al=ImageChops.lighter(a.getchannel('A'),q.convert('L')); rgb.putalpha(al); return rgb
def dump(d,f): open(f,'w').write('window.DATA='+json.dumps(d,separators=(',',':')))
def run(shots,data): json.dump(dict(data=data,shots=shots),open('job.json','w')); subprocess.run(['node','snap.js','job.json'],check=True)
H=dict(shopkeeper=78,shop_block=34,bee=40,maggot=26,iron_golem=92,snow_golem=66)
if __name__=='__main__':
    D={}; S=[]
    ks=sys.argv[1].split(',') if len(sys.argv)>1 else list(MOBS)
    for k in ks:
        for a in((0,) if k=='shop_block' else (0,1)):
            m=Model(); MOBS[k](m,*([a] if k!='shop_block' else [])); D[k+str(a)]=m.dump(); h=H[k]
            for v,d in dict(front=(0,.12,1),side=(1,.12,0),q=(-.62,.42,.8)).items():
                if a and v!='q': continue
                n=np.linalg.norm(d); S.append(dict(name=f'c_{k}{a}_{v}',w=560,h=560,models=[dict(d=k+str(a))],cam=dict(pos=[d[0]/n*500,h/2+d[1]/n*500,d[2]/n*500],at=[0,h/2,0],ortho=h*.62+8),sun=[-160,300,240],size=90,sky='#b9c6cf'))
    dump(D,'data.js'); run(S,'data.js')
    im=Image.new('RGB',(560*4,560*len(ks)))
    for i,k in enumerate(ks):
        for j,n in enumerate((k+'0_front',k+'0_side',k+'0_q',k+'1_q')):
            try: im.paste(bloom('c_'+n).convert('RGB'),(j*560,i*560))
            except FileNotFoundError: pass
    if len(ks)>3: im.crop((0,0,2240,1680)).save('chk1.png'); im.crop((0,1680,2240,3360)).save('chk2.png')
    else: im.save('chk1.png')
