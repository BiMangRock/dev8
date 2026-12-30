"""관절 있는 인물 모델 도구. 좌표: +z 정면, +x 보는 사람 오른쪽, y 위. 2칸 = 마크 1픽셀(게임에서 0.5배).
색은 램프(어두움에서 밝음)로 칠하고, 그리기는 eng.render가 맡는다."""
import math,contextlib,zlib
import numpy as np
from eng import rm,render,VIEWS,Image
R=lambda s:[tuple(int(c[i:i+2],16) for i in(0,2,4)) for c in s.split()]
hx=lambda s:R(s)[0]
lit=lambda c:tuple(c[:3])+(1,)
def cl(r,i): return r[max(0,min(len(r)-1,int(round(i))))]
def nz(*a):
    """자리마다 정해진 잡음 -1..1"""
    h=zlib.crc32(repr(a).encode()); return ((h^(h>>13))%2001)/1000-1
SH=dict(n=0,s=-.3,e=-.1,w=-.3,u=.9,d=-1.6); OF=dict(e=0,n=3,w=5,s=2,u=0,d=0)
ZOM=R('1c2820 31443a 4a604c 667c5e 869a74 aabb94'); TEAL=R('0c222c 133641 1c4d57 2c686f 56908f 98c4bc'); IND=R('12131f 1c1e33 2a2d4a 3d4166 5d628c 8c92b8')
GOLD=R('4a2408 8a5216 c98a26 f0bc3e ffe07a fff6c0'); BONE=R('4a3c3a 857664 b8a88a ded2b2 f4ecd6 fffaf0'); WHT=R('6c6a86 9a9cb8 c4c8da e2e6ee f6f6f4 ffffff')
BLK=R('0c0a12 17141f 25212f 373244 4e475e 6d6580'); STL=R('1a1c28 343846 545a6c 7c8498 aab2c2 e2e8f0'); LEA=R('1c0f0e 3a211a 5c3826 825436 a8764c cc9c6a'); RED=R('240610 4c0c18 80162a b4263a dc4a4c f48a74')
MAG=R('3a0828 740f48 b81c70 f03c98 ff7cc0 ffc4e4'); VIO=R('1c0c34 38185e 5c2a92 8444c4 ae72ea d8b0ff'); SKN=R('5a2e28 8c5140 b97a5c dca07a f2c49c ffe2c4'); TAN=R('4a2620 744232 9c6448 c2866a dca688 f2c8ac')
OLV=R('10201a 1c3428 2c5038 42704a 63945f 90b880'); BARK=R('1a1418 2c2428 443a3c 5e5250 7a6e68 9a8e84'); PALE=R('5e545a 8c8286 b4acac d6d0cc ece8e2 fbfaf6'); MOSS=R('26302a 3e4e42 5c7060 80947e a6b8a0 ccd8c4')
FIR=R('7a1408 c0300c f0641a ff9c2c ffcf50 fff2a8'); GRN=R('0a4a2a 128048 24c06c 6cf0a0 d0ffe0'); BLN=R('6a4410 a87820 d8aa38 f4d45c fdec94 fffac8'); ICE=R('2c5c94 5098d0 88ccf4 bce8ff ecfbff'); PNK=R('b02c74 e8549c ff8cc4 ffc0e0 fff0f8'); NAV=R('0c0e28 181c44 283064 3e4a8c 6070b4 94a4dc')
FOLD=[.5,.5,.1,-.7,-.7,0,.4,.4,.4,-.2,-.9,-.1]
FAIR=R('8c5850 c98c7a ecbca4 fad8c2 ffe8d8 fff6ee'); HONEY=R('7c4630 b87650 dea47a f3c8a0 ffdfc0 fff2e0')
# ---- 재질: f(면,x,y,w,h) -> 색, lit(색), None(빈칸)
def cloth(r,b=2.6,trim=None,rag=0,fold=1,seed=0,tr=1,hem=None):
    def p(f,x,y,w,h):
        if f in'ud': return cl(r,b+SH[f]*.8+nz(x,y,seed)*.3)
        o=OF[f]*3; dep=h-1-y
        if rag:
            c=int((nz('r',(x+o)//2,seed)+1)/2*(rag+.99)); c+= (nz('q',x+o,seed)>.4)
            if dep<c: return None
            dep-=c
        if trim and dep<tr: return cl(trim,3.2+(x%3==0)*.8)
        if hem and tr<=dep<tr+2: return cl(hem,2.6+(x%2)*.5)
        if rag and dep==0: return cl(r,b-1.4)
        t=y/max(1,h-1); return cl(r,b+FOLD[(x+o+seed)%12]*fold*(.5+.5*t)+SH[f]+.4-.8*t)
    return p
def flesh(r,b=2.9,seed=0,rot=.45):
    def p(f,x,y,w,h):
        t=y/max(1,h-1); v=b+SH[f]*.8+.5-.8*t+(nz(x//3,y//3,seed,f)>.55)*-rot*1.5
        if x in(0,w-1) and w>3: v-=.4
        return cl(r,v)
    return p
def metal(r,b=2.8,rim=None,rivet=False,seed=0):
    def p(f,x,y,w,h):
        if rim and f not in'ud' and (y==h-1 or y==0): return cl(rim,3.4-(y>0)*.9+(x%4==1)*.7)
        v=b+SH[f]*.8+(y==0)*1.1-(y==h-1 and h>2)*1-(x==w-1 and w>2)*.7+(x==1 and w>4)*.9+((x-y)%11==0)*.6+nz(x,y,seed)*.18
        if rivet and w>5 and x in(1,w-2) and y in(1,h-2): v=b+2
        return cl(r,v)
    return p
def bark(r=BARK,b=2.3,seed=0):
    def p(f,x,y,w,h):
        c=x+OF[f]*3; k=nz(c,seed,(y+int(3*nz(c,seed)))//6); v=b+SH[f]*.7+k*1.1+nz(c,y//2,seed)*.5
        return cl(r,v if nz('c',c//2,y//5,seed)<.78 else .3)
    return p
def bone(b=3.2,r=BONE,seed=0): return lambda f,x,y,w,h: cl(r,b+SH[f]*.7+(y==0)*.6-(y==h-1)*1-(x==w-1)*.6+nz(x,y//2,seed)*.5)
def hair(r,b=2.8,seed=0,rag=0,tip=None,glow=0):
    def p(f,x,y,w,h):
        c=x+OF[f]*2; dep=h-1-y
        if rag and f not in'ud' and dep<int((nz('h',c,seed)+1)/2*(rag+.9)): return None
        if f in'ud': return cl(r,b+.7+nz(x,seed)*.8)
        v=b+SH[f]+nz(c//2,seed)*.65+(.9 if abs(y-h*.28)<1.1 else 0)-.7*y/max(1,h)
        q=cl(tip,1.5+3*y/h+nz(c,y,seed)*.6) if tip and y>h*.55 else cl(r,v)
        return lit(q) if glow and y>=h*(1-glow) else q
    return p
def skin(r,b=3.4): return lambda f,x,y,w,h: cl(r,b+SH[f]*.55-(y==h-1 and h>3)*.8)
def flat(r,b,g=0): return lambda f,x,y,w,h: (lit if g else tuple)(cl(r,b+SH[f]*.6+(y==0)*.6-(y==h-1 and h>1)*.7+nz(x,y,w)*.25))
def gem(r): return lambda f,x,y,w,h: lit(cl(r,3.6 if x<w/2 and y<h/2 else 2.4 if x and y<h-1 else 1.4))
def on(base,**faces):
    """면 위에 픽셀 그림을 얹는다. n=(그림, 색표, x, y)  '.'은 바탕, '_'은 구멍"""
    F={k:([r for r in v[0].strip('\n').split('\n')],v[1],*(tuple(v[2:])+(0,0))[:2]) for k,v in faces.items()}
    def p(f,x,y,w,h):
        if f in F:
            rows,pal,ox,oy=F[f]; i,j=x-ox,y-oy
            if 0<=j<len(rows) and 0<=i<len(rows[j]):
                c=rows[j][i]
                if c=='_': return None
                if c!='.': return pal[c]
        return base(f,x,y,w,h)
    return p
def euler(M):
    """Rz Ry Rx 행렬에서 각도(도)"""
    y=-math.asin(max(-1,min(1,M[2,0]))); return tuple(math.degrees(q) for q in(math.atan2(M[2,1],M[2,2]),y,math.atan2(M[1,0],M[0,0])))
class K:
    def __init__(s,name): s.f=[];s.T=[(np.eye(3),np.zeros(3))];s.name=name;s.feet=[];s.bones=[];s.cubes=[];s.path=[];s.tag='part';s.push((0,0,0),(0,0,0),'fig')
    def push(s,p,r,name=''):
        Q,t=s.T[-1]; p=np.array(p,float); M=rm('z',r[2])@rm('y',r[1])@rm('x',r[0]); s.T.append((Q@M,Q@(p-M@p)+t))
        i=len(s.bones); par=s.path[-1] if s.path else None; tag=s.tag if not name else name; s.bones.append(dict(name=name or f'{s.tag}_{i}',tag=tag,joint=bool(name),parent=par,pivot=[float(q) for q in p],rot=[float(q) for q in r],depth=(s.bones[par]['depth']+1 if par is not None and s.bones[par]['tag']==tag else 0))); s.path.append(i)
    def pop(s): s.T.pop(); s.path.pop()
    @contextlib.contextmanager
    def kind(s,t):
        o,s.tag=s.tag,t
        try: yield
        finally: s.tag=o
    @contextlib.contextmanager
    def item(s,name,p):
        """손에 쥐었지만 세상 기준으로 똑바로 서는 물건"""
        s.push(p,euler(s.T[-1][0].T),name); s.bones[-1]['lock']=True; o,s.tag=s.tag,name+'_'
        try: yield
        finally: s.tag=o; s.pop()
    @contextlib.contextmanager
    def g(s,p,r=(0,0,0),name=''):
        s.push(p,r,name)
        try: yield
        finally: s.pop()
    def b(s,x,y,z,w,h,d,paint,infl=0,foot=False,res=None):
        """x,z는 가운데, y는 바닥. 두께 0이면 앞뒤로 보이는 판"""
        Q,t=s.T[-1]; i=infl; x0,x1,z0,z1,y0,y1=x-w/2-i,x+w/2+i,z-d/2-i,z+d/2+i,y-i,y+h+i; A=lambda *a:np.array(a,float)
        F=dict(n=(A(x0,y1,z1),A(x1-x0,0,0),A(0,y0-y1,0),w,h,A(0,0,1)),s=(A(x1,y1,z0),A(x0-x1,0,0),A(0,y0-y1,0),w,h,A(0,0,-1)),
               e=(A(x1,y1,z1),A(0,0,z0-z1),A(0,y0-y1,0),d,h,A(1,0,0)),w=(A(x0,y1,z0),A(0,0,z1-z0),A(0,y0-y1,0),d,h,A(-1,0,0)),
               u=(A(x0,y1,z0),A(x1-x0,0,0),A(0,0,z1-z0),w,d,A(0,1,0)),d=(A(x0,y0,z1),A(x1-x0,0,0),A(0,0,z0-z1),w,d,A(0,-1,0)))
        rec={}
        for f,(o,u,v,tw,th,n) in F.items():
            if res and w*h*d: tw,th=dict(n=(res[0],res[1]),s=(res[0],res[1]),e=(res[2],res[1]),w=(res[2],res[1]),u=(res[0],res[2]),d=(res[0],res[2]))[f]
            tw,th=(int(math.ceil(q-.01)) for q in(tw,th))
            if tw<1 or th<1: continue
            tx=np.zeros((th,tw,3));al=np.zeros((th,tw),bool);gl=al.copy()
            for j in range(th):
                for k in range(tw):
                    kk=tw-1-k if (d==0 and f=='s') else k
                    c=paint(f if d else 'n',kk,j,tw,th)
                    if c is None: continue
                    tx[j,k]=c[:3];al[j,k]=True;gl[j,k]=len(c)>3
            if al.any(): rec[f]=(tx,al,gl)
            if al.any(): s.f.append((Q@o+t,Q@u,Q@v,Q@n,tx,al,gl))
        if rec: s.cubes.append(dict(bone=s.path[-1] if s.path else None,lo=(x0,y0,z0),hi=(x1,y1,z1),faces=rec,foot=foot))
        if foot: s.feet+=[(Q@A(a,c,e)+t)[1] for a in(x0,x1) for c in(y0,y1) for e in(z0,z1)]
    def ground(s,lift=0):
        dy=lift-min(s.feet or [0]); s.f=[(o+np.array([0,dy,0]),*r) for o,*r in s.f]; return s
SD={-1:'right',1:'left'}
# ---- 조각
@contextlib.contextmanager
def chain(m,p,segs,paint,down=False,infl=0):
    """segs=[(길이,너비,두께,(회전))...] 이어 붙인 뼈대. 끝 자리를 돌려준다"""
    x,y,z=p; n=0
    try:
        for i,(L,w,d,r) in enumerate(segs):
            m.push((x,y,z),r); n+=1; q=paint(i) if getattr(paint,'multi',0) else paint
            m.b(x,y-L if down else y,z,w,L,d,q,infl); y+=-L+.4 if down else L-.4
        yield x,y,z
    finally:
        for _ in range(n): m.pop()
def multi(f): f.multi=1; return f
def run(m,*a,**k):
    with chain(m,*a,**k): pass
def skirt(m,W,rx,rz,segs,paint,n=8,tilt=-11,sway=(0,0),skip=()):
    """허리에 두른 여러 장의 천. segs=[(길이,너비,더 벌어짐)]"""
    for i in range(n):
        if i in skip: continue
        a=360/n*(i+.5); ra=math.radians(a); x,z=rx*math.sin(ra),rz*math.cos(ra)
        t=tilt-sway[1]*math.cos(ra)-sway[0]*math.sin(ra)+3*math.sin(i*2.4)
        with m.kind('skirt'): run(m,(x,W,z),[(L,w,1,(t,a,0) if j==0 else (b,0,0)) for j,(L,w,b) in enumerate(segs)],multi(lambda j,i=i:paint(j,i)),down=True)
def cape(m,p,cols,cw,segs,paint,fan=4,rot=(20,0,0)):
    """등 뒤로 날리는 망토. segs=[(길이,꺾임)]"""
    for i in range(cols):
        k=i-(cols-1)/2
        with m.kind('cape'): run(m,(p[0]+k*cw*.94,p[1],p[2]-abs(k)*.2),[(L,cw+(j*.6),1,(rot[0]+2*math.sin(i*1.9),rot[1],rot[2]+k*fan) if j==0 else (b+3*math.sin(i*1.7+j),0,k*fan*.3)) for j,(L,b) in enumerate(segs)],multi(lambda j,i=i:paint(j,i)),down=True)
def leg(m,s,W,hip,knee,thigh,shin,foot,x=3.4,w=5,L=(12,12),ankle=0,fz=8,extra=None,inner=None,toe=None):
    a,b=L
    with m.g((s*x,W,0),hip,SD[s]+'_leg'):
        m.b(s*x,W-a,0,w,a+.5,w,thigh)
        with m.g((s*x,W-a,0),(knee,0,0),SD[s]+'_shin'):
            if inner: m.b(s*x,W-a-b+2,0,w-1.4,b-2,w-1.4,inner)
            m.b(s*x,W-a-b+3,0,w-.2,b-2.6,w-.2,shin)
            with m.g((s*x,W-a-b+3,0),(ankle,0,0),SD[s]+'_foot'): 
                m.b(s*x,W-a-b,fz/2-w/2-.4,w+.6,3.6,fz,foot,foot=True)
                if toe: toe(s*x,W-a-b)
            if extra: extra(s*x,W-a-b+3)
@contextlib.contextmanager
def arm(m,s,p,up,elbow,sleeve,fore,hand,w=5,L=(10,9),wrist=(0,0,0),x=8.4,cuff=None,pad=None):
    """어깨 p에서 내려오는 팔. 회전 z는 바깥쪽이 +. 손 자리에서 물건을 쥐게 한다"""
    X=s*x; y=p; a,b=L; o=lambda r:(r[0],s*r[1],s*r[2])
    with m.g((X,y,0),o(up),SD[s]+'_arm'):
        m.b(X,y-a,0,w,a+2,w+.2,sleeve)
        if pad: pad(X,y)
        with m.g((X,y-a,0),o(elbow),SD[s]+'_fore'):
            m.b(X,y-a-b,0,w-.2,b+.4,w,fore)
            if cuff: m.b(X,y-a-b,0,w+1,2.4,w+1.2,cuff)
            with m.g((X,y-a-b,0),o(wrist),SD[s]+'_hand'):
                m.b(X,y-a-b-4,0,w-1,4.2,w-.6,hand); yield X,y-a-b-2.4,0
def fingers(m,X,y,z,r,claw=None,L=3,curl=-30):
    for i in(-1,0,1): run(m,(X+i*1.5,y-1.2,z+.6),[(L,1.2,1.2,(curl*.5,0,i*9)),(L,1,1,(curl,0,0))],multi(lambda j:flat(claw,3) if claw and j else flat(r,3.2)),down=True)
def feather(r,b=3.4,rag=0,tip=None,glow=0,seed=0):
    def p(f,x,y,w,h):
        c=(w-1)/2; d=h-1-y; e=abs(x-c)
        if d<e*1.1 or (y<2 and e>1.6): return None
        if rag and x!=round(c) and nz(x>c,(y+seed)//2,seed)>1-rag and y>h*.3: return None
        v=b+(.8 if x==round(c-.3) else 0)-(x>c)*.7-(y<h*.3)*.8-(e>c-1)*.3
        q=cl(tip,v-.2) if tip and y>h*.62+e else cl(r,v)
        return lit(q) if glow and (glow>1 or d<h*.25) else q
    return p
def wing(m,s,p,base,L,r,paint,n=9,a0=18,a1=118,k=0,arm_r=None,cov=True,back=26,fw=6):
    """깃털 날개. a0..a1: 위에서 바깥 아래로 펼쳐지는 각도"""
    with m.g(p,(0,s*back,0)):
        with m.g(p,(0,0,-s*base)):
            for lay,(cnt,ll,zz,bb) in enumerate(((n,1,-.6,0),(n-1,.66,.1,.5),(n-2,.4,.8,.9)) if cov else ((n,1,0,0),)):
                for i in range(cnt):
                    t=i/(cnt-1); a=a0+(a1-a0)*t; q=L*ll*(1-.5*t**1.6)*(1+.05*math.sin(i*2.1)); o=L*.34*(1-t)
                    ox,oy=p[0]+s*o*math.sin(math.radians(a0+24)),p[1]+o*math.cos(math.radians(a0+24))
                    with m.g((ox,oy,p[2]),(180,0,0)):
                        with m.g((ox,oy,p[2]),(0,0,s*a)): m.b(ox,oy-q,p[2]-zz-i*.09,fw-lay*.6,q,0,paint(lay,i))
            if arm_r:
                with m.g(p,(0,0,-s*(a0+24))): m.b(p[0],p[1]-1,p[2]+.6,2.6,L*.37,2.2,flat(arm_r,3))
def stream(m,p,segs,paint): run(m,p,segs,paint,down=True)
def orb(m,p,r,ramp,glow=1):
    x,y,z=p
    for a,b_,c in((r,r*.72,r*.72),(r*.72,r,r*.72),(r*.72,r*.72,r)):
        m.b(x,y-b_,z,2*a,2*b_,2*c,lambda f,i,j,w,h:(lit if glow else tuple)(cl(ramp,len(ramp)-1.2-1.5*math.hypot((i+.5)/w-.42,(j+.5)/h-.4)*2+nz(i,j,f)*.3)))
def sprite(m,p,rows,pal,rot=(0,0,0),d=1.6,u=1,g=0):
    """픽셀 그림을 두께 있는 판으로. 가로로 이어진 칸은 상자 하나로 묶는다"""
    R_=rows.strip('\n').split('\n'); h=len(R_); w=max(map(len,R_)); R_=[q.ljust(w,'.') for q in R_]; x,y,z=p; m.push(p,rot)
    for j,q in enumerate(R_):
        i=0
        while i<w:
            if q[i]=='.': i+=1; continue
            e=i
            while e<w and q[e]!='.': e+=1
            n=e-i; C=[lit(pal[c]) if g else pal[c] for c in q[i:e]]
            m.b(x+(i+n/2-w/2)*u,y+(h/2-1-j)*u,z,n*u,u,d,lambda f,a,b,W,H,C=C,n=n:C[0] if f=='w' else C[-1] if f=='e' else C[n-1-a] if f=='s' else C[a],res=(n,1,1)); i=e
    m.pop()
def halo4(m,p,r,ramp,rot=(0,0,0),t=1.4,skip=(),g=1):
    x,y,z=p; q=flat(ramp,len(ramp)-1.6,g)
    with m.g(p,rot):
        for i,(dx,dz,w,d) in enumerate(((0,r,2*r+t,t),(0,-r,2*r+t,t),(r,0,t,2*r-t),(-r,0,t,2*r-t))):
            if i not in skip: m.b(x+dx,y,z+dz,w,t,d,q)
HEART='.oo.oo.\nowwoooo\nowooooo\noooooom\n.oooom.\n..oom..\n...m...'
HP=dict(o=lit(PNK[2]),w=lit(PNK[4]),m=lit(PNK[1]))
