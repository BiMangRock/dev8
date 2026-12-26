"""충격파 2종의 모델, 텍스처(바탕 + 빛), 애니메이션을 만든다.  python3 make_effects.py <assets 폴더>"""
import json,math,random,sys,os
import numpy as np
from PIL import Image
OUT=sys.argv[1]; T=512; TAU=2*math.pi
C=lambda s:np.array([int(s[i:i+2],16) for i in(0,2,4)],float)
def grad(stops,t):
    """0..1 배열 t를 색 띠로 바꾼다"""
    t=np.clip(np.asarray(t,float),0,1); xs=[s[0] for s in stops]; cs=np.array([C(s[1]) for s in stops])
    return np.stack([np.interp(t,xs,cs[:,k]) for k in range(3)],-1)
def noise(n,cells,rnd,sharp=False):
    """n칸을 돌면 이어지는 1차원 잡음"""
    v=np.array([rnd.random() for _ in range(cells)]); x=np.arange(n)*cells/n; i=x.astype(int); f=x-i
    if not sharp: f=f*f*(3-2*f)
    return v[i%cells]*(1-f)+v[(i+1)%cells]*f
class Tex:
    def __init__(s): s.base=np.zeros((T,T,4),np.uint8); s.col=np.zeros((T,T,3)); s.k=np.zeros((T,T))
    def solid(s,x,y,rgb,m=None):
        h,w=rgb.shape[:2]; m=np.ones((h,w),bool) if m is None else m; q=s.base[y:y+h,x:x+w]; q[m,:3]=np.clip(rgb[m],0,255); q[m,3]=255
    def light(s,x,y,rgb,k):
        h,w=rgb.shape[:2]; k=np.clip(np.asarray(k,float),0,1); q=np.s_[y:y+h,x:x+w]; old=s.k[q]*(1-k); s.k[q]=old+k     # 앞서 그린 빛 위에 겹친다
        s.col[q]=(s.col[q]*old[...,None]+rgb*k[...,None])/np.maximum(s.k[q],1e-6)[...,None]
    def save(s,name):
        d=f'{OUT}/textures/entity'; os.makedirs(d,exist_ok=True); a=np.round(np.clip(s.k,0,1)*20)/20*255   # 픽셀 느낌이 남게 20단계로
        Image.fromarray(s.base).save(f'{d}/{name}.png'); Image.fromarray(np.dstack([np.clip(s.col,0,255)*(a>0)[...,None],a]).astype(np.uint8)).save(f'{d}/{name}_glow.png')
r4=lambda v:[round(float(q),4)+0 for q in v]
R=4.5; N=32; W=2*R*math.tan(math.pi/N)
def at(a,r): return r*math.sin(a),-r*math.cos(a)
def wall(k,v,vh,h,tilt,r=R,y=0):
    """고리의 k번째 벽. 512칸 띠 텍스처의 16칸을 쓴다"""
    a=TAU*k/N; x,z=at(a,r); w=2*r*math.tan(math.pi/N)
    return dict(origin=r4([x-w/2,y,z]),size=r4([w,h,0]),pivot=r4([x,y,z]),rotation=r4([tilt,-math.degrees(a),0]),uv=dict(south=dict(uv=[k*16+16,v],uv_size=[-16,vh])))
def sheet(a,r,w,h,uv,tilt,yaw=0,y=0):
    """한 장짜리 판. tilt는 바깥으로 눕는 각도, yaw는 비껴 도는 각도"""
    x,z=at(a,r); return dict(origin=r4([x-w/2,y,z]),size=r4([w,h,0]),pivot=r4([x,y,z]),rotation=r4([tilt,-math.degrees(a)+yaw,0]),uv=dict(south=dict(uv=[uv[0],uv[1]],uv_size=[uv[2],uv[3]])))
def floor(size,y,uv,px): return dict(origin=r4([-size/2,y,-size/2]),size=r4([size,0,size]),uv=dict(up=dict(uv=list(uv),uv_size=[px,px])))
def box(o,s,uv,wh,**k):
    d=dict(origin=r4(o),size=r4(s),uv={f:dict(uv=list(uv),uv_size=list(wh)) for f in('north','south','east','west')}); 
    for f in('up','down'): d['uv'][f]=dict(uv=list(uv),uv_size=[wh[0],min(wh)])
    d.update(k); return d
def bone(n,parent=None,cubes=None,pivot=(0,0,0)):
    d=dict(name=n); 
    if parent: d['parent']=parent
    d['pivot']=r4(pivot)
    if cubes: d['cubes']=cubes
    return d
def kf(d): return {str(round(float(t),2)):dict(vector=r4(v)) for t,v in sorted(d.items())}
GROW={0:0,.25:1,1:5,2:8,3:12,4:18}      # dev6 충격파와 같은 퍼지는 속도
def grow(t):
    ks=sorted(GROW)
    for a,b in zip(ks,ks[1:]):
        if a<=t<=b: return GROW[a]+(GROW[b]-GROW[a])*(t-a)/(b-a)
    return GROW[4]
def gusts(phase,period,r0,r1,lift=1.0):
    """안쪽에서 앞머리까지 미끄러져 나가며 일어났다가 사라지기를 되풀이한다"""
    d={}; t=-phase*period
    while t<4:
        for q,s,y in((0,r0,0),(.22,r0+(r1-r0)*.42,.8*lift),(.55,r0+(r1-r0)*.8,lift),(.93,r1,0)):
            u=t+q*period
            if 0<=u<=4: d[round(u,3)]=[s,y,s]
        t+=period
    d.setdefault(0,[r0,0,r0]); d[4]=[r1,0,r1]; return kf(d)
def save(name,t,bones,anim):
    t.save(name); names=[b['name'] for b in bones]; assert len(set(names))==len(names) and set(anim)<=set(names)
    g={"format_version":"1.12.0","minecraft:geometry":[{"description":{"identifier":f"geometry.{name}","texture_width":T,"texture_height":T,"visible_bounds_width":16,"visible_bounds_height":5,"visible_bounds_offset":[0,1.5,0]},"bones":bones}]}
    A={"format_version":"1.8.0","animations":{"play":{"animation_length":4,"bones":anim}}}
    for p,o in((f'geo/{name}.geo.json',g),(f'animations/{name}.animation.json',A)):
        os.makedirs(os.path.dirname(f'{OUT}/{p}'),exist_ok=True)
        with open(f'{OUT}/{p}','w') as f: json.dump(o,f,indent='\t'); f.write('\n')
    print(name,sum(len(b.get('cubes',[])) for b in bones),'cubes')
def polar(n): y,x=np.mgrid[0:n,0:n]-(n-1)/2.; return np.hypot(x,y),np.arctan2(x,-y)%TAU,x,y
def line(r,c,w): return np.clip(w/2+.5-np.abs(r-c),0,1)
PX=224; U=PX/12      # 바닥 그림: 12칸이 224픽셀
HEIGHT={0:[0,0,0],.25:[1,1.1,1],1:[5,4.2,5],2:[8,6.4,8],3:[12,8,12],4:[18,9.5,18]}

# ================================================================ 충격파: 새벽빛 고리
def dawn():
    t=Tex(); rnd=random.Random(11)
    GOLD=((0,'fffcec'),(.22,'ffe890'),(.55,'ffb92e'),(1,'e8791a')); SKY=((0,'ffffff'),(.4,'bfe2ff'),(1,'4f9cf0'))
    # 빛의 장막 두 겹 (0..63, 64..127)
    for y0,hh,pal,cells,k0 in((0,64,GOLD,(9,26,70),.92),(64,64,SKY,(7,20,58),.8)):
        n1,n2,n3=(noise(T,c,rnd) for c in cells); H=hh*(.34+.36*n1+.3*n2); ray=.22+.78*np.clip(n3*1.5-.35,0,1)**1.4
        y=np.arange(hh)[::-1,None]; f=np.clip(1-y/H[None],0,1); k=f**1.25*(ray[None]*(1-.55*f)+.55*f)*k0
        t.light(0,y0,grad(pal,(1-f)**.8*1.05),k)
    # 고리 띠 (128..135)
    s=np.array([0,.12,.3,.55,.75,.55,.3,.12]); t.solid(0,128,np.repeat(grad(((0,'ffffff'),(.4,'ffe9a0'),(1,'e09a2c')),s)[:,None],T,1)); t.light(0,128,np.repeat(grad(GOLD,s)[:,None],T,1),np.full((8,T),.6))
    # 바닥 1: 앞머리 빛과 바람결 (0,144)
    r,a,_,_=polar(PX); fr=R*U; idx=(a/TAU*T).astype(int)%T; w1=noise(T,64,rnd,True)[idx]; w2=noise(T,22,rnd)[idx]
    inn=np.where(r<fr,np.clip(1-(fr-r)/38,0,1)**1.6*.5,0); st=np.where(r>=fr,np.clip(1-(r-fr)/(5+23*w1*w2*1.5),0,1)**1.5*.8,0); drag=np.where((r<fr)&(r>30),np.clip((r-30)/(fr-30),0,1)**2*np.clip(w1*2.2-1.25,0,1)*.6,0)
    t.light(0,144,grad(GOLD,.12+np.abs(r-fr)/22),np.maximum(inn+drag,st)+line(r,fr,3)*.8)
    # 바닥 2: 가는 문양 (232,144)
    r,a,x,y=polar(PX); k=line(r,100,2)+line(r,93,1)*.6+line(r,46,1.6)*.8+line(r,41,.8)*.5
    tk=np.abs(((a/TAU*72)+.5)%1-.5)*r*TAU/72; k+=np.clip(1.1-tk,0,1)*((r>94)&(r<98.5))*.8
    for i in range(8):                       # 여덟 갈래 별
        p,q=(np.array([93*math.sin(TAU*j/8),-93*math.cos(TAU*j/8)]) for j in(i,i+3)); d=q-p; L=np.hypot(*d); dist=np.abs((x-p[0])*d[1]-(y-p[1])*d[0])/L; u=((x-p[0])*d[0]+(y-p[1])*d[1])/L**2
        k+=np.clip(1.05-dist,0,1)*((u>0)&(u<1)&(r>47))*.5
        c=np.hypot(x-93*math.sin(TAU*i/8),y+93*math.cos(TAU*i/8)); k=np.where(c<9.5,line(c,8.5,1.5)+np.clip(2.6-np.abs(x-93*math.sin(TAU*i/8))-np.abs(y+93*math.cos(TAU*i/8)),0,1),k)
    k=np.clip(k,0,1); t.light(232,144,grad(GOLD,.25+.3*(1-k)),k*.85)
    # 깃털 3종 (464, 144 + 72n) 20x68
    for n in range(3):
        g=np.zeros((68,20)); m=np.zeros((68,20),bool); col=np.zeros((68,20,3)); bend=(2.6,-2.2,3.4)[n]
        for j in range(68):
            f=j/67; cx=9.5+bend*math.sin(f*math.pi*.9)*(1-f*.2)-bend*.4; w=(7.4,6,8)[n]*math.sin(math.pi*min(1,(1-f)**.62*.96+.02))**.9 if f<.88 else .9
            for i in range(20):
                d=i-cx
                if abs(d)>w: continue
                cut=((j+abs(d)*1.7+n*3)%19<1.5) and abs(d)>w*.55 and f<.8
                if cut: continue
                e=abs(d)/max(w,1); q=.15+.55*e+.25*f if abs(d)>.6 else .85; m[j,i]=e<.9 and f<.96; col[j,i]=grad(((0,'ffffff'),(.4,'fffaf0'),(.62,'ffe09a'),(1,'d8953a')),q); g[j,i]=(.5+.35*(1-e))*(1-.6*f)
        t.solid(464,144+72*n,col,m); t.light(464,144+72*n,np.where(col.sum(-1,keepdims=True)>0,col,0),g*.14)
    # 터지는 별빛 (0,376) 96
    r,a,x,y=polar(96); s=np.zeros((96,96))
    for i,(L,w) in enumerate(((47,3.2),(30,2))*4): b=TAU*i/8; u=x*math.sin(b)-y*math.cos(b); d=np.abs(x*math.cos(b)+y*math.sin(b)); s=np.maximum(s,np.where(u>0,np.clip(1-d/np.maximum(.4,w*(1-u/L)),0,1)*(u<L),0))
    t.light(0,376,grad(GOLD,r/52),np.clip(s+np.clip(1-r/17,0,1)**1.5,0,1))
    # 빛 조각 (104,376) 8x8, 반짝임 (120,376) 15x15
    q=np.add.outer(np.arange(8),np.arange(8))/14; t.solid(104,376,grad(((0,'ffffff'),(.5,'fff0b8'),(1,'ffc24a')),q)); t.light(104,376,grad(GOLD,q),np.full((8,8),.7))
    y,x=np.abs(np.mgrid[0:15,0:15]-7); s=np.clip(1.15-(x*y*.55+(x+y)*.13),0,1); t.light(120,376,grad(GOLD,(x+y)/9),s); t.solid(120,376,np.full((15,15,3),255.),x+y<2)
    FE=[(464,144+72*n,20,68) for n in range(3)]; BIT=((104,376),(8,8)); TW=(120,376,15,15)
    ring=lambda r,h,w,y:[(lambda x,z:box([x-r*math.tan(math.pi/N)-.01,y,z-w/2],[2*r*math.tan(math.pi/N)+.02,h,w],(k*16,128),(16,8),pivot=r4([x,y,z]),rotation=r4([0,-360*k/N,0])))(*at(TAU*k/N,r)) for k in range(N)]
    B=[bone('bone'),bone('bone2','bone'),bone('front','bone2',ring(R,.17,.17,.02)),bone('echo1','bone2',ring(R*.8,.07,.09,.02)),bone('echo2','bone2',ring(R*.62,.05,.07,.02)),
       bone('wash','bone2',[floor(12,.03,(0,144),PX)]),bone('circle','bone2',[floor(6.6,.05,(232,144),PX)]),
       bone('veil1','bone2',[wall(k,0,64,4.6,17) for k in range(N)]),bone('veil2','bone2',[wall(k,64.5,63.5,3.8,-4,r=R*.95) for k in range(N)]),
       bone('burst','bone',[floor(26,3,(0,376),96)]),bone('orbit','bone')]
    A={'bone2':dict(rotation=kf({0:[0,0,0],1:[0,-60,0],4:[0,-130,0]}),scale=kf(HEIGHT)),
       'front':dict(scale=kf({0:[1,1,1],3.5:[1,1,1],4:[1.02,.2,1.02]})),
       'echo1':dict(scale=kf({0:[.6,1,.6],.8:[1,1,1],1.6:[1.1,1,1.1],2.4:[1,1,1],3.2:[1.1,1,1.1],4:[1.2,.1,1.2]})),
       'echo2':dict(scale=kf({0:[.4,1,.4],1:[1,1,1],2:[1.15,1,1.15],3:[1,1,1],4:[1.3,.1,1.3]})),
       'circle':dict(rotation=kf({0:[0,0,0],4:[0,250,0]}),scale=kf({0:[.3,1,.3],.7:[1,1,1],3.3:[1,1,1],4:[1.25,1,1.25]})),
       'veil1':dict(rotation=kf({0:[0,0,0],4:[0,-70,0]}),scale=kf({0:[1,.3,1],.3:[1,1.25,1],.9:[1,.9,1],1.5:[1,1.1,1],2.2:[1,.92,1],2.9:[1,1.08,1],3.4:[1,.9,1],4:[1.03,.1,1.03]})),
       'veil2':dict(rotation=kf({0:[0,0,0],4:[0,260,0]}),scale=kf({0:[1,.3,1],.5:[1,1.2,1],1.2:[1,.85,1],1.9:[1,1.12,1],2.6:[1,.88,1],3.3:[1,1,1],4:[1.05,.05,1.05]})),
       'burst':dict(rotation=kf({0:[0,0,0],.5:[0,50,0]}),scale=kf({0:[0,1,0],.12:[1.1,1,1.1],.5:[0,1,0]})),
       'orbit':dict(rotation=kf({0:[0,0,0],4:[0,-150,0]}),scale=kf({t:[grow(t)*q]*3 for t,q in((0,1),(.25,1),(1,.85),(2,.75),(3,.62),(4,.52))}))}
    for n in range(3):                      # 깃털이 세 물결로 번갈아 쓸려 나간다
        cs=[]
        for i in range(14):
            a=TAU*(i+n/3+rnd.uniform(-.16,.16))/14; h=rnd.uniform(1.8,3.0); cs.append(sheet(a,R*rnd.uniform(.86,1.0),h*.33,h,FE[(i+n)%3],rnd.uniform(48,66),rnd.uniform(18,34),y=rnd.uniform(.1,.55)))
        B.append(bone(f'plume{n+1}','bone2',cs)); A[f'plume{n+1}']=dict(rotation=kf({0:[0,0,0],4:[0,-60,0]}),scale=gusts(n/3,1.35,.5,1.12,1.5))
    for i in range(18):                     # 떠오르는 빛 조각과 반짝임
        a=TAU*(i+rnd.uniform(-.3,.3))/18; r=rnd.uniform(3.2,6.0)*1.25; x,z=at(a,r); y=rnd.uniform(.5,1.6); s=rnd.choice((.16,.2,.28)); n=f'spark{i+1}'
        cs=[box([x-s/2,y-s/2,z-s/2],[s]*3,*BIT)] if i%3 else [dict(origin=r4([x-.55,y-.55,z]),size=[1.1,1.1,0],uv=dict(south=dict(uv=[120,376],uv_size=[15,15])))]
        B.append(bone(n,'orbit',cs,(x,y,z))); ph=rnd.random(); d={0:[0,0,0]}; S={0:[0,0,0]}; q=.1+ph*.5
        while q<3.7:
            d[q]=[0,-.3,0];d[q+.02]=[0,-.3,0];d[min(4,q+.95)]=[0,1.7,0]; S[q]=[0,0,0];S[q+.2]=[1,1,1];S[q+.6]=[.8,.8,.8];S[min(4,q+.95)]=[0,0,0]; q+=1.0
        A[n]=dict(rotation=kf({0:[0,rnd.randrange(360),0],4:[rnd.randrange(200,500)*(i%3>0),rnd.randrange(300,700),45*(i%3==0)]}),position=kf(d),scale=kf(S))
    save('shockwave',t,B,A)

# ================================================================ 분노한 충격파: 진홍빛 파열
def rage():
    t=Tex(); rnd=random.Random(5)
    HOT=((0,'fff2e8'),(.16,'ff9c8c'),(.4,'f5203f'),(.72,'b4082c'),(1,'500318'))
    # 찢어진 장막 두 겹
    for y0,cells,k0 in((0,(11,34,96),1.),(64,(8,27,120),.75)):
        n1=noise(T,cells[0],rnd);n2,n3=(noise(T,c,rnd,True) for c in cells[1:]); H=64*(.16+.4*n1*n2*1.5+.42*n2**2.2*n3); H=np.clip(H,5,63); ray=.3+.7*np.clip(n3*1.7-.5,0,1)
        y=np.arange(64)[::-1,None]; f=np.clip(1-y/H[None],0,1); lean=[np.roll(f[j],int((63-j)**1.35/14)) for j in range(64)]; f=np.array(lean); k=np.where(f>0,(.25+.75*f**1.2)*ray[None],0)*k0
        t.light(0,y0,grad(HOT,(1-f)*1.02),k)
    s=np.array([.3,.12,.34,.5,.62,.72,.8,.85]); t.solid(0,128,np.repeat(grad(HOT,s)[:,None],T,1)); t.light(0,128,np.repeat(grad(HOT,s)[:,None],T,1),np.full((8,T),.65))
    # 바닥 1: 붉은 앞머리와 튀는 결
    r,a,_,_=polar(PX); fr=R*U; idx=(a/TAU*T).astype(int)%T; w1=noise(T,90,rnd,True)[idx]; w2=noise(T,26,rnd,True)[idx]
    inn=np.where(r<fr,np.clip(1-(fr-r)/30,0,1)**2.*.7,0); st=np.where(r>=fr,np.clip(1-(r-fr)/(3+34*w1*w2*1.5),0,1)**1.2,0); drag=np.where((r<fr)&(r>24),np.clip((r-24)/(fr-24),0,1)**2*np.clip(w1*2.6-1.6,0,1)*.7,0)
    t.light(0,144,grad(HOT,.18+np.abs(r-fr)/30),np.maximum(inn+drag,st)); t.light(0,144,grad(HOT,np.full(r.shape,.08)),line(r,fr+3*(noise(T,60,rnd,True)[idx]-.5),2.2)*(noise(T,17,rnd)[idx]>.36))
    # 바닥 2: 갈라진 틈
    im=np.zeros((PX,PX)); 
    def crack(x,y,an,L,w):
        n=0
        while L>0 and n<60:
            st_=rnd.uniform(4,8); an2=an+rnd.uniform(-.55,.55)
            for q in np.linspace(0,1,14):
                px,py=x+math.sin(an2)*st_*q,y-math.cos(an2)*st_*q; ww=w*max(.25,min(1,L/40)); R_=int(ww+2)
                for i in range(int(px)-R_,int(px)+R_+1):
                    for j in range(int(py)-R_,int(py)+R_+1):
                        if 0<=i<PX and 0<=j<PX: im[j,i]=max(im[j,i],np.clip(ww+.5-math.hypot(i-px,j-py),0,3)/3)
            x+=math.sin(an2)*st_;y-=math.cos(an2)*st_;L-=st_; an=an+rnd.uniform(-.2,.2); n+=1
            if rnd.random()<.34 and L>14: crack(x,y,an2+rnd.choice((-1,1))*rnd.uniform(.5,1.0),L*rnd.uniform(.35,.6),w*.62)
    for i in range(9): b=TAU*(i+rnd.uniform(-.25,.25))/9; crack(111.5+math.sin(b)*rnd.uniform(6,22),111.5-math.cos(b)*rnd.uniform(6,22),b,rnd.uniform(62,96),2.7)
    t.light(232,144,np.where((im>.55)[...,None],C('a30f33'),C('24040f')),np.clip(im*6,0,1)*.9); t.light(232,144,grad(HOT,.62-im*.6),np.clip(im*1.5-.35,0,1))
    # 참격 3종 20x68: 끝이 휜 칼날
    for n in range(3):
        g=np.zeros((68,20)); m=np.zeros((68,20),bool); col=np.zeros((68,20,3)); bend=(9,-8,11)[n]
        for j in range(68):
            f=j/67; cx=9.5+bend*((1-f)**2-.38); w=(5.2,4.2,6)[n]*math.sin(math.pi*(1-f)**.7*.93+.03)**1.15
            for i in range(20):
                d=(i-cx)*(1 if bend>0 else -1)
                if abs(d)>w or w<.35: continue
                e=(d+w)/(2*w+.01); m[j,i]=True; col[j,i]=grad(((0,'3a0414'),(.45,'8c0a30'),(.75,'e02250'),(.9,'ff8a7c'),(1,'fff0e6')),e); g[j,i]=max(0,e-.35)*1.3
        t.solid(464,144+72*n,col,m); t.light(464,144+72*n,col,g*.8)
    # 터짐, 파편, 불티
    r,a,x,y=polar(96); s=np.zeros((96,96))
    for i in range(11): b=TAU*(i+rnd.uniform(-.3,.3))/11; L=rnd.uniform(22,47); u=x*math.sin(b)-y*math.cos(b); d=np.abs(x*math.cos(b)+y*math.sin(b)); s=np.maximum(s,np.where(u>0,np.clip(1.2-d/np.maximum(.4,3.6*(1-u/L)),0,1)*(u<L),0))
    t.light(0,376,grad(HOT,r/46),np.clip(s+np.clip(1-r/15,0,1),0,1))
    q=np.array([[rnd.random() for _ in range(8)] for _ in range(8)]); v=(np.abs(np.subtract.outer(np.arange(8),np.arange(8)))<1); t.solid(104,376,np.where(v[...,None],C('d01840'),grad(((0,'1c050c'),(1,'4a1020')),q))); t.light(104,376,np.full((8,8,3),C('ff3a62')),v*.8)
    q=np.add.outer(np.arange(8),np.arange(8))/14; t.solid(120,376,grad(HOT,q*.5)); t.light(120,376,grad(HOT,q*.5),np.full((8,8),.8))
    # 가시 (136,376) 20x64: 뾰족한 결정 조각
    y,x=np.mgrid[0:64,0:20]; f=1-y/63; w=np.where(f<.22,3.2+f*18,7.2*np.clip((1-f)/.78,0,1)**.85); d=x-9.5-1.5*f; e=np.abs(d)/np.maximum(w,.6); m=(np.abs(d)<=w)&(w>.35)
    t.solid(136,376,np.where((d>w*.1)[...,None],grad(((0,'12030a'),(.7,'4a0a20'),(1,'e02a50')),f),grad(((0,'2a0614'),(.6,'8a1030'),(1,'ff8a98')),f)),m); t.light(136,376,grad(HOT,.55-.45*f),m*np.clip((e>.72)*(.35+.6*f)+(f>.7)*.6,0,1))
    # 번개 3종 (160,376+36n) 96x32
    for n in range(3):
        k=np.zeros((32,96)); yy=16.; tgt=16.
        for i in range(96):
            if i%7==0: tgt=16+rnd.uniform(-11,11)*math.sin(math.pi*min(1,(i+4)/96))
            yy+=(tgt-yy)*.42; d=np.abs(np.arange(32)-yy); k[:,i]=np.maximum(np.clip(1.5-d,0,1),np.clip(1-d/6,0,1)**2*.5)*math.sin(math.pi*(i+.5)/96)**.4
        t.light(160,376+36*n,grad(HOT,.75-.75*k),k); t.solid(160,376+36*n,np.full((32,96,3),C('ffd8dc')),k>.96)
    CL=[(464,144+72*n,20,68) for n in range(3)]; CH=((104,376),(8,8)); EM=((120,376),(8,8))
    front=[]                                # 어긋나고 끊긴 고리
    for k in range(N):
        if k%8 in(5,): continue
        r=R+.32*math.sin(k*1.9)+rnd.uniform(-.1,.1); x,z=at(TAU*k/N,r); w=r*math.tan(math.pi/N)*2*rnd.uniform(.95,1.25); h=rnd.uniform(.1,.24)
        front.append(box([x-w/2,.02,z-.09],[w,h,.18],(k*16,128),(16,8),pivot=r4([x,.02,z]),rotation=r4([0,-360*k/N+rnd.uniform(-9,9),rnd.uniform(-5,5)])))
    B=[bone('bone'),bone('bone2','bone'),bone('front','bone2',front),bone('wash','bone2',[floor(12,.03,(0,144),PX)]),bone('cracks','bone2',[floor(9.6,.05,(232,144),PX)]),
       bone('veil1','bone2',[wall(k,0,64,3.9,26) for k in range(N)]),bone('veil2','bone2',[wall(k,64.5,63.5,3.1,4,r=R*.93) for k in range(N)]),bone('burst','bone',[floor(30,3,(0,376),96)]),bone('orbit','bone')]
    def beat(lo,hi,step,ph=0):
        d={0:[1,.2,1]}; q=.2+ph; i=0
        while q<3.5: d[q]=[1,(hi,lo)[i%2]*rnd.uniform(.9,1.1),1]; q+=step*rnd.uniform(.8,1.2); i+=1
        d[3.65]=[1,hi,1]; d[4]=[1.05,.05,1.05]; return kf(d)
    A={'bone2':dict(rotation=kf({0:[0,0,0],1:[0,80,0],4:[0,170,0]}),scale=kf(HEIGHT)),'front':dict(rotation=kf({0:[0,0,0],4:[0,-60,0]}),scale=kf({0:[1,1,1],3.6:[1,1,1],4:[1.03,.2,1.03]})),
       'cracks':dict(rotation=kf({0:[0,0,0],1:[0,-80,0],4:[0,-170,0]}),scale=kf({0:[.2,1,.2],.35:[1.08,1,1.08],.6:[1,1,1],3.2:[1,1,1],4:[1.12,1,1.12]})),
       'veil1':dict(rotation=kf({0:[0,0,0],4:[0,120,0]}),scale=beat(.72,1.25,.17)),'veil2':dict(rotation=kf({0:[0,0,0],4:[0,-330,0]}),scale=beat(.6,1.2,.21,.05)),
       'burst':dict(rotation=kf({0:[0,0,0],.4:[0,-40,0]}),scale=kf({0:[0,1,0],.08:[1.2,1,1.2],.4:[0,1,0]})),
       'orbit':dict(rotation=kf({0:[0,0,0],4:[0,110,0]}),scale=kf({t:[grow(t)*q]*3 for t,q in((0,1),(.25,1),(1,.85),(2,.75),(3,.62),(4,.52))}))}
    for n in range(3):
        cs=[]
        for i in range(12):
            a=TAU*(i+n/3+rnd.uniform(-.2,.2))/12; h=rnd.uniform(1.9,3.3); cs.append(sheet(a,R*rnd.uniform(.82,.98),h*.3,h,CL[(i+n)%3],rnd.uniform(50,68),-rnd.uniform(26,46),y=rnd.uniform(.1,.6)))
        B.append(bone(f'slash{n+1}','bone2',cs)); A[f'slash{n+1}']=dict(rotation=kf({0:[0,0,0],4:[0,110,0]}),scale=gusts(n/3,.95,.42,1.16,1.6))
    for g in range(4):                      # 네 무리의 가시가 차례로 솟는다
        cs=[]
        for i in range(4):
            a=TAU*(i+g/4+rnd.uniform(-.1,.1))/4; h=rnd.uniform(2.2,3.7); tl=rnd.uniform(26,46); q=sheet(a,R*.98,h*.3,h,(136,376,20,64),tl,rnd.uniform(-14,14),y=-.1); cs.append(q); p=q['pivot']
            cs.append(dict(origin=r4([p[0],p[1],p[2]-h*.15]),size=r4([0,h,h*.3]),pivot=p,rotation=q['rotation'],uv=dict(east=dict(uv=[136,376],uv_size=[20,64]))))
        n=f'thorn{g+1}'; B.append(bone(n,'bone2',cs)); d={0:[1,0,1]}; q=.15+g*.22
        while q<3.6: d[q]=[1,0,1]; d[q+.09]=[1,1.35,1]; d[q+.4]=[1,1.1,1]; d[q+.66]=[1,0,1]; q+=.88
        d[4]=[1,0,1]; A[n]=dict(scale=kf({k:v for k,v in d.items() if k<=4}))
    for i in range(6):                      # 깜빡이는 번개
        a=TAU*(i+rnd.uniform(-.2,.2))/6; n=f'bolt{i+1}'; B.append(bone(n,'bone2',[sheet(a,R*rnd.uniform(.9,1.02),3.6,1.5,(160,376+36*(i%3),96,32),rnd.uniform(-10,30),rnd.uniform(-25,25),y=.35)])); d={0:[1,0,1]}; q=.2+rnd.random()*.5
        while q<3.7: d[q]=[1,0,1];d[q+.04]=[1,1.2,1];d[q+.12]=[1,.8,1];d[q+.17]=[1,0,1]; q+=rnd.uniform(.35,.75)
        d[4]=[1,0,1]; A[n]=dict(scale=kf(d))
    for i in range(20):                     # 튀어 오르는 파편과 불티
        a=TAU*(i+rnd.uniform(-.3,.3))/20; r=rnd.uniform(3.4,6.2)*1.2; x,z=at(a,r); s=rnd.choice((.2,.28,.4)) if i%2 else rnd.choice((.12,.16)); n=f'debris{i+1}'
        B.append(bone(n,'orbit',[box([x-s/2,.2,z-s/2],[s]*3,*(CH if i%2 else EM))],(x,.2+s/2,z))); q=.1+rnd.random()*.5; P={0:[0,-.4,0]}; S={0:[0,0,0]}; hi=rnd.uniform(1.2,3)
        ox,oz=at(a,1.1)
        while q<3.6:
            for f,y in((0,-.3),(.25,.75),(.5,1),(.75,.7),(1,-.3)): P[q+f*.7]=[ox*f,y*hi if y>0 else y,oz*f]
            S[q]=[0,0,0];S[q+.06]=[1,1,1];S[q+.6]=[1,1,1];S[q+.7]=[0,0,0]; q+=.78
        A[n]=dict(rotation=kf({0:[0,0,0],4:[rnd.randrange(600,1400),rnd.randrange(-900,900),0]}),position=kf({k:v for k,v in P.items() if k<=4}),scale=kf({k:v for k,v in S.items() if k<=4}))
    save('raged_shockwave',t,B,A)
dawn(); rage()
