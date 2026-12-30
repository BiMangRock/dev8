import numpy as np, contextlib, zlib
from PIL import Image, ImageFilter
def hx(s): s=s.lstrip('#'); return np.array([int(s[i:i+2],16) for i in (0,2,4)],float)
def sh(c,k):
    c=np.asarray(c,float); 
    if k<0: t=min(1,-k*.17); return c*(1-t)+c*np.array([.25,.22,.42])*t
    t=min(1,k*.13); return c*(1-t)+np.array([255,250,225])*t
PAL={'K':'#1b1620','k':'#3a2d33','w':'#f7f4ea','W':'#cfd3d6','g':'#2fbf6b','G':'#157a43','r':'#d8392f','R':'#8e1f22','o':'#ff9a2e','y':'#ffd84a','Y':'#c9912a',
'b':'#3f7fe0','B':'#1f3f8f','c':'#7ff0ff','C':'#2bb3cf','p':'#c46bff','P':'#6a2bb0','m':'#ff6fb5','M':'#c23a7e','n':'#7a4f2e','N':'#4b2f1d','s':'#8d9196','S':'#565a61','l':'#8fd14f','L':'#4d8a2e','t':'#e0b98a','T':'#b98457','a':'#c98a62','e':'#5b3626'}
class M:
    def __init__(s,c,kind='plain',bev=1,glow=False,noise=.55,**k): s.c=hx(c);s.kind=kind;s.bev=bev;s.glow=glow;s.noise=noise;s.k=k
    def tex(s,w,h,face,rng):
        lv=rng.choice([-1,0,0,0,1],size=(h,w))*s.noise
        k=s.kind; X,Y=np.meshgrid(np.arange(w),np.arange(h)); vert=np.zeros((h,w))
        if k=='plank':      # horizontal boards, 4px
            r=Y%4; lv=lv*.8; lv[r==3]=-2.2; lv[r==0]+=.7
            off=(Y//4*5)%11; lv[((X+off)%11==0)&(r!=3)]=-1.6
        elif k=='vplank':
            r=X%4; lv=lv*.8; lv[r==3]=-2; lv[r==0]+=.6
        elif k=='log':
            lv=rng.choice([-1,0,0,1],size=(1,w)).repeat(h,0)*1.0+lv*.5
        elif k=='brick':
            r=Y%4; o=(Y//4%2)*3; lv[r==0]+=.8; lv[((X+o)%7==6)]=-2; lv[r==3]=-2.2
        elif k=='scale':
            o=(Y//2%2)*2; q=(X+o)%4; lv=np.where(Y%2==0,.9,0)+np.where(q==3,-1.6,0)+lv*.3
        elif k=='fur': lv=rng.choice([-1.3,-.3,.4,1.1],size=(h,w))
        elif k=='straw': lv=np.where((X+Y)%3==0,-1.2,.4)+lv*.7
        elif k=='hive': lv=lv*.6+np.choose(Y%4,[1.2,.4,-.4,-2])
        elif k=='coil': lv=np.choose(Y%3,[1.8,0,-1.8])+lv*.3
        elif k=='cloth': lv=lv*.6+np.where(X%4==3,-.7,0); 
        elif k=='hay': lv=rng.choice([-1,0,1,1.4],size=(1,w)).repeat(h,0)+lv*.6
        elif k=='crystal': lv=np.where((X*1.0/max(w,1)+Y*.5/max(h,1))<.6,1.6,-.4)+lv*.5
        elif k=='metal': lv=lv*.35+(1-2*Y/max(h-1,1))*.7+np.where((X-Y)%9==0,.8,0)
        if s.bev and w>1 and h>1:
            b=s.bev; lv=lv.astype(float); lv[0]+=1.3*b; lv[:,0]+=.6*b; lv[-1]-=1.4*b; lv[:,-1]-=.7*b
        out=np.zeros((h,w,3))
        for v in np.unique(lv.round(1)): out[lv.round(1)==v]=sh(s.c,v)
        return out
A=np.array
def rm(ax,d):
    t=np.radians(d);c,s=np.cos(t),np.sin(t)
    return {'x':A([[1,0,0],[0,c,-s],[0,s,c]]),'y':A([[c,0,s],[0,1,0],[-s,0,c]]),'z':A([[c,-s,0],[s,c,0],[0,0,1]])}[ax]
class Model:
    def __init__(s,name): s.f=[];s.T=[(np.eye(3),np.zeros(3))];s.seed=zlib.crc32(name.encode());s.n=0
    @contextlib.contextmanager
    def rot(s,ax,d,p=(0,0,0)):
        R,t=s.T[-1]; r=rm(ax,d); p=A(p,float); s.T.append((R@r, R@(p-r@p)+t))
        try: yield
        finally: s.T.pop()
    def box(s,x,y,z,w,h,d,mat,n=None,e=None,west=None,up=None,back=None,cut=False,off=(0,0)):
        """x,z centre; y bottom. n=front decal, e=+x side, west, up. cut: only decal pixels are drawn"""
        s.n+=1; rng=np.random.default_rng(s.seed+s.n)
        x0,x1,z0,z1,y1=x-w/2,x+w/2,z-d/2,z+d/2,y+h; R,t=s.T[-1]
        F={'n':((x0,y1,z1),(w,0,0),(0,-h,0),n),'s':((x1,y1,z0),(-w,0,0),(0,-h,0),back),
           'e':((x1,y1,z1),(0,0,-d),(0,-h,0),e),'w':((x0,y1,z0),(0,0,d),(0,-h,0),west),
           'u':((x0,y1,z0),(w,0,0),(0,0,d),up),'d':((x0,y,z1),(w,0,0),(0,0,-d),None)}
        for k,(o,u,v,dc) in F.items():
            u,v=A(u,float),A(v,float); lu,lv=abs(u).sum(),abs(v).sum()
            if lu<.01 or lv<.01: continue
            tw,th=max(1,round(lu)),max(1,round(lv)); 
            if dc: 
                R_=dc.strip('\n').split('\n'); 
                if cut: th,tw=len(R_),max(map(len,R_))
            tex=mat.tex(tw,th,k,rng); al=np.ones((th,tw),bool); gl=np.full((th,tw),mat.glow)
            if dc:
                if cut: al[:]=False
                for j,row in enumerate(R_):
                    for i,ch in enumerate(row.strip() if 0 else row):
                        jj,ii=j+off[1],i+off[0]
                        if ch in '. ' or jj>=th or ii>=tw: continue
                        al[jj,ii]=True
                        if ch=='#': continue
                        g=ch in '!@$%&'
                        tex[jj,ii]=hx({'!':'#ffe98a','@':'#8ff6ff','$':'#ff8a2a','%':'#ff9de0','&':'#7dffb0'}[ch] if g else PAL[ch]); gl[jj,ii]=g
            elif cut: continue
            nrm=np.cross(v,u); nrm=nrm/np.linalg.norm(nrm)
            s.f.append((R@A(o,float)+t,R@u,R@v,R@nrm,tex,al,gl))
def flat(m,x,y,z,dec,th=1,u=1,glow=False,noise=.5):
    """extrude an ASCII sprite into cubes; x,z centre, y bottom"""
    G={'!':'#ffe98a','@':'#8ff6ff','$':'#ff8a2a','%':'#ff9de0','&':'#7dffb0'}
    R=dec.strip('\n').split('\n');W_=max(map(len,R))
    for j,r in enumerate(R):
        for i,c in enumerate(r):
            if c in '. ': continue
            m.box(x+(i-W_/2+.5)*u,y+(len(R)-1-j)*u,z,u,u,th,M(G.get(c) or PAL[c],glow=c in G or glow,noise=noise,bev=0))
FLIPX={}   # 반대쪽에서 볼 때 그림자 방향도 뒤집는다
VIEWS={'front':np.eye(3),'side':rm('y',-90),'persp':rm('x',24)@rm('y',-36)}
def render(m,view,S,W,H,by,ss=1):
    """W,H in units; by = units below y=0"""
    S0=S;S=S*ss;V=VIEWS[view];w,h=W*S,H*S
    img=np.zeros((h,w,3),np.float32);Z=np.full((h,w),-1e9,np.float32);G=np.zeros((h,w),bool)
    L=A([-.35,.8,.5]) if view!='side' else A([.5,.8,.35]); 
    for o,u,v,nr,tex,al,gl in m.f:
        nv=V@nr
        if nv[2]<1e-3: continue
        o,u,v=V@o,V@u,V@v; T=A([[u[0],v[0]],[-u[1],-v[1]]])*S
        if abs(np.linalg.det(T))<1e-6: continue
        O=A([o[0]*S+w/2,h-by*S-o[1]*S]); c=np.stack([O,O+T[:,0],O+T[:,1],O+T.sum(1)])
        a=np.maximum(np.floor(c.min(0)).astype(int),0);b=np.minimum(np.ceil(c.max(0)).astype(int),[w,h])
        if (b<=a).any(): continue
        X,Y=np.meshgrid(np.arange(a[0],b[0])+.5-O[0],np.arange(a[1],b[1])+.5-O[1]); Ti=np.linalg.inv(T)
        q=Ti[0,0]*X+Ti[0,1]*Y;r=Ti[1,0]*X+Ti[1,1]*Y
        ok=(q>=0)&(q<1)&(r>=0)&(r<1); z=o[2]+q*u[2]+r*v[2]
        th,tw=al.shape; i=np.clip((q*tw).astype(int),0,tw-1);j=np.clip((r*th).astype(int),0,th-1)
        sl=np.s_[a[1]:b[1],a[0]:b[0]]; ok&=(z>Z[sl]+1e-4)&al[j,i]
        # shading by world normal
        if view=='persp': k=.62+.2*max(nr[1],0)+.42*max(nr[2],0)+.14*max(nr[0],0)+.06*max(-nr[0],0)
        else: k=.86+.14*nv[2]+.12*max(nr[1],0)-.1*max(-nr[1],0)
        g=gl[j,i]; col=tex[j,i]*np.where(g,1,k)[...,None]
        img[sl][ok]=col[ok];Z[sl][ok]=z[ok];G[sl][ok]=g[ok]
    # drop shadow + depth contour from screen-space depth
    def sft(dx,dy):
        o=np.full_like(Z,-1e9);o[max(dy,0):h+min(dy,0),max(dx,0):w+min(dx,0)]=Z[max(-dy,0):h-max(dy,0),max(-dx,0):w-max(dx,0)];return o
    hit=Z>-1e8; k=np.ones((h,w),np.float32); u=S
    d=sft(u*FLIPX.get('s',1),u)-Z; k[(d>.9)&hit]=.74
    d=sft(0,u)-Z; k[(d>.9)&hit]=.68
    t=max(1,S//6)
    for dx,dy in((t,0),(-t,0),(0,t),(0,-t)):
        d=sft(dx,dy)-Z; k[(d>1.4)&hit]*=.8
    k[G]=1; img*=k[...,None]
    # soft darkening toward ground
    a=(hit*255).astype(np.uint8); rgb=np.clip(img,0,255).astype(np.uint8)
    im=Image.fromarray(np.dstack([rgb,a]))
    gm=Image.fromarray(np.dstack([rgb,(G&hit).astype(np.uint8)*255]))
    if ss>1: im=im.resize((W*S0,H*S0),Image.LANCZOS); gm=gm.resize(im.size,Image.BOX)
    q=gm.resize((im.width//4,im.height//4),Image.BOX); arr=np.asarray(q).astype(np.float32); arr[...,:3]*=arr[...,3:]/255
    def bl(x): return np.asarray(Image.fromarray(np.clip(x,0,255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(S0*.3)),np.float32)
    ch=[bl(arr[...,i]) for i in range(4)]; al=ch[3]; c=np.dstack([np.where(al>0,x*255/np.maximum(al,1),0) for x in ch[:3]]+[np.minimum(al*.55,62)])
    halo=Image.fromarray(np.clip(c,0,255).astype(np.uint8)).resize(im.size,Image.BICUBIC)
    base=Image.alpha_composite(halo,im); lite=np.asarray(halo).copy(); lite[...,3]=(lite[...,3]*.15).astype(np.uint8)
    return Image.alpha_composite(base,Image.fromarray(lite))
