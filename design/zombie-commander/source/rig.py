"""뼈 계산과 동작 굽기.
자세는 {이름:(x,y,z)} 사전이다. 짧은 이름: ra rf rh 오른팔·아래팔·손, la lf lh 왼쪽, rl rs rt / ll ls lt 다리·정강이·발, b 몸, h 머리, j 턱, f 온몸.
팔다리와 날개의 y, z는 양쪽 모두 바깥쪽이 +. 앞으로 들기 = x 음수. 'P:뼈' 제자리 위치, 'W:뼈' 세상 위치, 'S:뼈' 크기, 'D:물건' 세상 방향, 'T:뼈' 놓일 자리와 'E:뼈' 그 각도, 'G:뼈' 놓인 정도."""
import math
import numpy as np
from eng import rm
from kit import euler
from mobs import MODELS
TAU=2*math.pi; sin,cos=math.sin,math.cos
def mat(r): return rm('z',r[2])@rm('y',r[1])@rm('x',r[0])
AL={}
for a,s in(('r','right'),('l','left')):
    for b,n in(('a','arm'),('f','fore'),('h','hand'),('l','leg'),('s','shin'),('t','foot'),('w','wing')): AL[a+b]=f'{s}_{n}'
AL.update(b='body',h='head',j='jaw',f='fig')
def seq(*F):
    """[(시각, 자세 변화)]를 잇는 부드러운 곡선(멈춤은 멈춤대로). 안 적은 관절은 앞 자세를 그대로 잇는다"""
    ts=[];full=[];cur={}
    for t,d in F: cur={**cur,**{k:np.atleast_1d(np.array(v,float)) for k,v in d.items() if k not in('ground','free')}}; ts.append(t); full.append(cur)
    ks=set().union(*full); T=np.array(ts,float); C={}
    for k in ks:
        z=next(d[k] for d in full if k in d); V=np.array([d.get(k,z if k[:2] in('T:','E:') or k in('grav',) else np.ones_like(z) if k[:2]=='S:' else np.zeros_like(z)) for d in full]); h=np.diff(T)[:,None]; m=np.diff(V,axis=0)/h; g=np.zeros_like(V)
        if len(T)>2:
            a,b=m[:-1],m[1:]; w1=2*h[1:]+h[:-1]; w2=h[1:]+2*h[:-1]; ok=a*b>0; g[1:-1][ok]=((w1+w2)/(w1/np.where(ok,a,1)+w2/np.where(ok,b,1)))[ok]
        C[k]=(V,g)
    def at(t):
        t=min(max(t,T[0]),T[-1]); i=min(max(int(np.searchsorted(T,t,'right'))-1,0),len(T)-2); h=T[i+1]-T[i]; q=(t-T[i])/h; o={}
        for k,(V,g) in C.items(): o[k]=V[i]*(1+2*q)*(1-q)**2+g[i]*h*q*(1-q)**2+V[i+1]*q*q*(3-2*q)+g[i+1]*h*q*q*(q-1)
        return o
    return at
def add(p,**d):
    p=dict(p)
    for k,v in d.items(): k=k.replace('__',':'); p[k]=p.get(k,0)+np.array(v,float)
    return p
def mix(p,q,k):
    o={}
    for n in set(p)|set(q):
        z=np.ones(3) if n[:2]=='S:' else 0; a,b=p.get(n,z),q.get(n,z); o[n]=np.array(a,float)*(1-k)+np.array(b,float)*k
    return o
def ramp(t,a,b): q=min(1,max(0,(t-a)/(b-a))); return q*q*(3-2*q)
SWAY=dict(skirt=(1.6,1.4),cape=(3.2,1.6),moss=(4,3),tail=(5,7),worm=(5,7),banner=(0,0),hair=(1.6,1.3))
# 끌려 흔들리는 것: (따라가는 뼈, 재는 자리, 세기, 용수철 빠르기, 끝으로 갈수록 느려지는 정도, 잦아드는 정도)
LAG=dict(tail=('body',0,.26,12,1.3,.34),skirt=('body',0,.26,12,1.3,.34),hair=('head',(0,6,0),.32,15,1.3,.34),cape=('body',(0,8,0),.24,10,1.2,.4),moss=('body',(0,16,0),.3,14,1.5,.24),worm=('body',(8,18,0),.2,17,1.2,.3),banner=('flag',(10,60,0),.13,13,.7,.32),antler=('head',(0,16,0),.07,30,0,.16))
SOFT=set(SWAY)|{'right_wing','left_wing','flag','cane','bat0','bat1','bat2','flag_','cane_'}
class Rig:
    def __init__(s,key):
        s.key=key; m=s.m=MODELS[key](); s.B=m.bones; s.ix={b['name']:i for i,b in enumerate(s.B)}
        for i,b in enumerate(s.B):
            if b['joint'] : b['rot']=[0.,0.,0.]
            r=b
            while r['depth'] and not r['joint']: r=s.B[r['parent']]
            b['root']=r; b['az']=math.radians(r['rot'][1]); q=b; b['soft']=False; b['chain']=set()
            while q is not None: b['soft']|=q['tag'] in SOFT or q['name'] in SOFT; b['chain'].add(q['name']); q=s.B[q['parent']] if q['parent'] is not None else None
        s.feet=[(c['bone'],c['lo'],c['hi']) for c in m.cubes if c['foot']]
        s.solid=[(c['bone'],c['lo'],c['hi']) for c in m.cubes if not s.B[c['bone']]['soft']]
    def split(s,pose):
        """짧은 이름과 바깥쪽 부호를 풀어 뼈별 값으로"""
        R,P,S,D,W,T,E,G={},{},{},{},{},{},{},{}
        for k,v in pose.items():
            if k[1:2]==':':
                n=k[2:]; dict(P=P,S=S,D=D,W=W,T=T,E=E,G=G)[k[0]][AL.get(n,n)]=np.array(v,float) if k[0]!='S' or np.size(v)>1 else np.ones(3)*float(np.ravel(v)[0]); continue
            if k in('push','ground','lift','drag','gust','plant','wind','gk','droop','free','tail'): continue
            if k=='brow':
                for q in('right','left'): R[q+'_brow']=np.array((0,0,(1 if q=='left' else -1)*float(np.ravel(v)[0])))
                continue
            for n,sg in ((('right_wing'+k[1:].replace('a','_a').replace('b','_b').replace('c','_c'),-1),('left_wing'+k[1:].replace('a','_a').replace('b','_b').replace('c','_c'),1)) if k in('w','wa','wb','wc') else ((AL.get(k,k),0),)):
                v_=np.array(v,float)
                if k in('wa','wb','wc'): v_=np.array((0,float(np.ravel(v)[0]),0))
                if not sg: sg=-1 if n.startswith('right') else 1
                R[n]=R.get(n,np.zeros(3))+v_*(1,sg,sg)
        return R,P,S,D,W,T,E,G
    def frame(s,pose,ph,prev,shift=0,raise_=None):
        R,P,S,D,WP,T,E,G=s.split(pose); out=[];W=[]; one=np.ones(3); zero=np.zeros(3)
        if shift: P['fig']=P.get('fig',zero)+(0,shift,0)
        for i,b in enumerate(s.B):
            n=b['name']; r=R.get(n,zero); p=P.get(n,zero); c=S.get(n,one)
            Q,o=(np.eye(3),zero) if b['parent'] is None else W[b['parent']]
            if not b['joint']:
                r2,c2=swing(s,pose,b,i,ph); r=r+r2; c=c*c2
            pv=np.array(b['pivot']); g=float(np.ravel(G.get(n,0))[0])
            near=lambda e,q: min((tuple(a-360*round((a-b_)/360) for a,b_ in zip(z,q)) for z in(e,(e[0]+180,180-e[1],e[2]+180))),key=lambda z:sum((a-b_)**2 for a,b_ in zip(z,q)))
            pr=prev[i][0] if prev else zero
            if 'antler' in pose.get('push',()) and n.endswith('_antler'): v=pose['push']['antler'][0]; r=r+np.array((-v[2]+.4*v[1],0,v[0]))
            if b.get('lock'): r=np.array(near(euler(Q.T@mat(D.get(n,zero))),pr))
            elif g: tgt=np.array(near(euler(Q.T@mat(E[n])),r)); r=r+(tgt-r)*g
            if n in WP: p=p+Q.T@WP[n]
            if raise_ and n==raise_[0]: p=p+Q.T@np.array((0,raise_[1],0))
            if g: p=p+Q.T@(T[n]-(o+Q@(pv+p)))*g
            M=mat(np.array(b['rot'])+r); W.append((Q@M,o+Q@(pv+p-M@pv))); out.append((r,p,c))
        return out,W
    def low(s,W,L):
        return min((W[b][0]@np.array((x,y,z))+W[b][1])[1] for b,lo,hi in L for x in(lo[0],hi[0]) for y in(lo[1],hi[1]) for z in(lo[2],hi[2]))
    fps=20
    def bake(s,anim):
        """두 번 굽는다: 첫 번째에서 몸과 머리의 빠르기를 재고, 두 번째에서 꼬리, 천, 깃발, 이끼, 뿔이 늦게 따라오다 출렁인다"""
        k=s.bake1(anim)
        if 'body' not in s.ix: return k
        if s.rest is None:
            i=list(s.anims)[0]; q=s.inertia(k if anim==i else s.bake1(i)); s.rest={a:[R[0] for R in D] for a,D in q.items()}
        s.push=s.inertia(k); k=s.bake1(anim); s.push=None; return k
    push=rest=None
    def inertia(s,k):
        fps=k['fps']; n=len(k['frames']); out={}; sub=8; dt=1/fps/sub
        have={b['tag'] for b in s.B}|({'antler'} if 'right_antler' in s.ix else set())
        for tag,(at,up,gain,o0,o1,ze) in LAG.items():
            if tag not in have: continue
            i=s.ix[at]; pv=np.array(s.B[i]['pivot'])+up; p=np.array([W[i][0]@pv+W[i][1] for W in k['world']]); v=np.gradient(p,1/fps,axis=0)
            if k['loop']: v[0]=v[-1]=(p[1]-p[-2])*fps/2
            v=np.array([W[i][0].T@u for W,u in zip(k['world'],v)]); v=np.clip(v*gain,-34,34); D=[]
            for d in range(6):
                om=o0-o1*d; r0=s.rest[tag][d] if s.rest else np.zeros(3); x=np.zeros(3) if k['loop'] else r0.copy(); u=np.zeros(3); R=np.zeros((n,3))
                for c in range(3 if k['loop'] else 1):
                    for f in range(n-1 if k['loop'] else n):
                        R[f]=x
                        for _ in range(sub): u=u+(om*om*(v[f]-x)-2*ze*om*u)*dt; x=x+u*dt
                if k['loop']: R[-1]=R[0]
                elif 'death' not in k['name'] and k['name']!='last_bats': w=np.array([ramp(f/fps,k['length']-.35,k['length']) for f in range(n)])[:,None]; R=R*(1-w)+r0*w
                D.append(R)
            out[tag]=D
        return out
    def bake1(s,anim):
        fps=s.fps; fn,L,loop,cyc=s.anims[anim]; N=round(L*fps); F=[];prev=None;Ws=[]; gone=None
        for k in range(N+1):
            t=k/fps; po=fn(0 if loop and k==N else t,L); po=dict(po,push={a:[R[k] for R in D] for a,D in s.push.items()}) if s.push else po; ph=t/L*cyc; mode=po.get('ground','feet'); sh=0; up=None
            fr,W=s.frame(po,ph,prev)
            if mode!='air':
                A=s.feet if mode=='feet' else [q for q in s.solid if not(s.B[q[0]]['chain']&set(po.get('free',())))]
                sh=(float(np.ravel(po.get('lift',0))[0])-s.low(W,A))*float(np.ravel(po.get('gk',1))[0]); fr,W=s.frame(po,ph,prev,sh)
            if s.m.plant:                  # 깃대나 지팡이 끝을 땅에 짚는다. 땅속으로는 못 들어간다
                n,h=s.m.plant; j=s.ix[n]; pv=np.array(s.B[j]['pivot']); y=(W[j][0]@(pv+(0,-h,0))+W[j][1])[1]; d=max(-y*float(np.ravel(po.get('plant',1))[0]),-y) if 'T:'+n not in po else 0
                fr,W=s.frame(po,ph,prev,sh,(n,d))
            prev=fr; F.append(fr); Ws.append(W)
        return dict(name=anim,length=L,loop=loop,fps=fps,frames=F,world=Ws)
def val(po,k,d): return float(np.ravel(po.get(k,d))[0])
def swing(rig,po,b,i,ph):
    """천, 꼬리, 깃발, 이끼: 끝으로 갈수록 늦게 따라 흔들린다"""
    tag=b['tag']; d=b['depth']; drag=val(po,'drag',0); gust=val(po,'gust',1); one=np.ones(3); q=np.zeros(3)
    if tag not in SWAY: return q,one
    seed=b['root']['pivot'][0]*.21+b['az']*1.7
    if tag=='banner':
        w=TAU*(ph*2-d*.17); a=val(po,'wind',1); v=po['push'][tag][min(d,5)]*min(1,.35+.12*d)*min(1,a) if 'push' in po else np.zeros(3); return np.array((0,a*(5+1.6*d)*sin(w)+(8 if d==0 else 0)+2.6*v[2],(1.2*sin(w+1) if d else -2)-val(po,'droop',0)-max(-1.6,min(1.6,.6*v[1])))),one
    if tag=='worm':
        w=TAU*(ph*2-d*.18); v=po['push'][tag][min(d,5)] if 'push' in po else np.zeros(3); return np.array((9*sin(w)*gust+.8*(v[1]-v[2]),7*cos(w)*gust-.8*v[0],0)),one
    ax,az=SWAY[tag]; w=TAU*(ph-d*.13)+seed; k=(.6+.35*d)*gust; q=np.array((ax*k*sin(w),0,az*k*cos(w+.7)))
    if 'push' in po and tag in po['push']:
        v=po['push'][tag][min(d,5)]; g=.55 if d else .8
        if tag=='skirt': q=q+np.array((g*(v[1]*.8+v[2]*cos(b['az'])+v[0]*sin(b['az'])),0,0)); q[0]=max(q[0],-46)
        elif tag=='moss': q=q+np.array((max(-16,min(16,.5*v[2]-.2*v[1])),0,-.5*v[0]))
        elif tag=='cape': q=q+np.array((max(-6 if d else -3,g*(v[2]-.8*v[1])),0,-.4*g*v[0]))
        elif tag=='tail': q=q+np.array((g*(v[2]-v[1]),0,-g*v[0]))
        else: q=q+np.array((g*(v[2]*.9-v[1]*.25) if d or v[2]>0 else 0,0,-g*v[0]))
    if tag=='skirt' and d==0:
        q[2]*=.4; out=0
        for sd,sx in(('r',-1),('l',1)):
            h=float(po.get(sd+'l',(0,0,0))[0]); side=max(0,min(1,.62+sx*sin(b['az'])*.6)); out=max(out,-h*cos(b['az'])*side)
        q[0]-=.62*out; q[0]+=-drag*14*max(0,-cos(b['az']))+drag*5*max(0,cos(b['az']))
    elif tag=='skirt': q[0]*=.7
    elif tag=='cape': q[0]+=drag*(20 if d==0 else 5)
    elif tag=='moss': q[0]+=drag*16
    elif tag=='tail': q[0]+=drag*4+(val(po,'tail',0) if d==0 else 0)
    return q,one
