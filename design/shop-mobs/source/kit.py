"""두 배 촘촘한 마크 상자 모델 도구 (32칸 = 1블록). 앞 +Z, 위 +Y. 면마다 픽셀 그림을 칠한다."""
import numpy as np, contextlib, random, json, base64, io
from PIL import Image
A=np.array
def hx(s): return tuple(int(s[i:i+2],16) for i in(0,2,4))
def ramp(s): return [hx(c) for c in s.split()]
def cl(r,i): return r[max(0,min(len(r)-1,int(round(i))))]
def lit(c): return c[:3]+(1,)
def rm(ax,d):
    t=np.radians(d);c,s=np.cos(t),np.sin(t)
    return {'x':A([[1,0,0],[0,c,-s],[0,s,c]]),'y':A([[c,0,s],[0,1,0],[-s,0,c]]),'z':A([[c,-s,0],[s,c,0],[0,0,1]])}[ax]
SH=dict(n=0,s=-.4,e=-.1,w=-.2,u=.7,d=-1.6); OF=dict(n=3,s=2,e=0,w=5,u=0,d=0)
FOLD=[0,.5,1,.1,-1,-.3,.6,0,-.9,.3,1,-.6]
R=random.Random(5)
def nz(p=.2): r=R.random(); return -1 if r<p/2 else 1 if r>1-p/2 else 0
# --- 재질
def cloth(rp,b=2.4,hem=None,rag=0,fold=1,seed=0):
    q=random.Random(seed); cut=[q.choice([0,0,1,rag]) if rag else 0 for _ in range(64)]
    def p(f,x,y,w,h):
        if f in 'ud': return cl(rp,b+SH[f]+nz(.2)*.5)
        o=OF[f]; dep=h-1-y; c=cut[(x+o*3)%64]
        if dep<c: return None
        if hem and dep-c in(0,1): return cl(hem,2.2+(dep==c)*-.8+(x%3==1)*.5)
        return cl(rp,b+FOLD[(x+o+seed)%12]*fold*(.35+.6*y/max(1,h-1))+SH[f]+.5-1.0*y/max(1,h-1)+nz(.14)*.5)
    return p
def plain(rp,b=2.4,v=.3,edge=.7): return lambda f,x,y,w,h: cl(rp,b+SH[f]+nz(v)*.7+(edge if y==0 else 0)-(edge if y==h-1 and h>2 else 0))
def hair(rp,b=2.2,rag=3,seed=1):
    q=random.Random(seed); cut=[q.randint(0,rag) for _ in range(64)]; st=[q.choice([-1,0,0,.8,1.2]) for _ in range(64)]
    return lambda f,x,y,w,h: cl(rp,b+st[(x+OF[f]*7)%64]+SH[f]*.6-(.8*y/max(1,h-1))+nz(.1)*.5) if f in 'ud' or h-1-y>=cut[(x+OF[f]*5)%64] else None
def fur(rp,b=2.6,rag=1): return lambda f,x,y,w,h: None if rag and f not in 'ud' and y==h-1 and (x*7+OF[f])%3==0 else cl(rp,b+SH[f]*.7+R.choice([-1,-.4,0,0,.5,1])-(y/max(1,h-1))*.8)
def wood(rp,b=2.4,vert=True):
    def p(f,x,y,w,h):
        a=x if vert else y; c=y if vert else x
        return cl(rp,b+SH[f]*.7+[0,.7,-.3,.3,-1.1,.2,.5][(a*3+OF[f])%7]+(-.8 if (c+a*5)%11==0 else 0)+nz(.1)*.5)
    return p
def metal(rp,b=2.8,rivet=False,scr=.06): return lambda f,x,y,w,h: cl(rp,b+SH[f]*.8+(1 if y==0 or x==0 else 0)-(1 if y==h-1 or x==w-1 else 0)-(.8*y/max(1,h-1))+(.9 if (x+y)%13 in(4,5) and w>5 else 0)+(1.5 if rivet and w>6 and h>6 and x in(2,w-3) and y in(2,h-3) else 0)-(1.2 if R.random()<scr else 0))
def glow(rp,b=2): return lambda f,x,y,w,h: lit(cl(rp,b+(1 if 0<x<w-1 and 0<y<h-1 else 0)+nz(.2)*.6))
def on(base,face,rows,pal,ox=0,oy=0):
    rows=rows.strip('\n').split('\n')
    def p(f,x,y,w,h):
        if f in face and 0<=y-oy<len(rows) and 0<=x-ox<len(rows[y-oy]):
            k=rows[y-oy][x-ox]
            if k=='_': return None
            if k!='.': 
                v=pal[k]; return v
        return base(f,x,y,w,h)
    return p
class Model:
    def __init__(s): s.q=[]; s.T=[(np.eye(3),np.zeros(3))]
    @contextlib.contextmanager
    def j(s,p,x=0,y=0,z=0):
        """관절: p를 축으로 z→x→y 순서로 돌린다"""
        Rr,t=s.T[-1]; r=rm('y',y)@rm('x',x)@rm('z',z); p=A(p,float); s.T.append((Rr@r,Rr@(p-r@p)+t))
        try: yield
        finally: s.T.pop()
    @contextlib.contextmanager
    def at(s,p,yaw=0,k=1):
        Rr,t=s.T[-1]; s.T.append((Rr@rm('y',yaw)*k,Rr@A(p,float)+t))
        try: yield
        finally: s.T.pop()
    def b(s,x,y,z,w,h,d,paint,only='nsewud'):
        """x,z 가운데, y 바닥"""
        x0,x1,z0,z1,y1=x-w/2,x+w/2,z-d/2,z+d/2,y+h; Rr,t=s.T[-1]
        F={'n':((x0,y1,z1),(w,0,0),(0,-h,0)),'s':((x1,y1,z0),(-w,0,0),(0,-h,0)),'e':((x1,y1,z1),(0,0,-d),(0,-h,0)),'w':((x0,y1,z0),(0,0,d),(0,-h,0)),'u':((x0,y1,z0),(w,0,0),(0,0,d)),'d':((x0,y,z1),(w,0,0),(0,0,-d))}
        for f in only:
            o,u,v=F[f]; tw=max(1,round(sum(map(abs,u)))); th=max(1,round(sum(map(abs,v))))
            tx=np.zeros((th,tw,4),np.uint8); gl=np.zeros((th,tw,4),np.uint8)
            for j in range(th):
                for i in range(tw):
                    c=paint(f,i,j,tw,th)
                    if c is None: continue
                    tx[j,i]=(*c[:3],255)
                    if len(c)==4: gl[j,i]=(*c[:3],255)
            s.q.append((Rr@A(o,float)+t,Rr@A(u,float),Rr@A(v,float),tx,gl))
    def dump(s,W=1024):
        qs=sorted(range(len(s.q)),key=lambda i:-s.q[i][3].shape[0]); pos={}; x=y=row=0
        for i in qs:
            h,w=s.q[i][3].shape[:2]
            if x+w>W: x=0;y+=row;row=0
            pos[i]=(x,y); x+=w; row=max(row,h)
        H=1
        while H<y+row: H*=2
        T=np.zeros((H,W,4),np.uint8);G=np.zeros((H,W,4),np.uint8); P=[];U=[]
        for i,(o,u,v,tx,gl) in enumerate(s.q):
            a,b=pos[i];h,w=tx.shape[:2];T[b:b+h,a:a+w]=tx;G[b:b+h,a:a+w]=gl; e=.02
            c=[o,o+u,o+u+v,o+v]; t=[((a+e)/W,1-(b+e)/H),((a+w-e)/W,1-(b+e)/H),((a+w-e)/W,1-(b+h-e)/H),((a+e)/W,1-(b+h-e)/H)]
            for k in(0,3,2,0,2,1): P+=[round(float(q),3) for q in c[k]];U+=[round(q,6) for q in t[k]]
        def b64(a): f=io.BytesIO();Image.fromarray(a).save(f,'PNG');return 'data:image/png;base64,'+base64.b64encode(f.getvalue()).decode()
        return dict(p=P,u=U,t=b64(T),g=b64(G))
