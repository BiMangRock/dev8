from mobs import *
GR_=ramp('35581f 4a7a2a 60963a 77ad48 93c45e'); DT=ramp('3f2a1a 5c3f27 7a5636 94693f ad8455'); PT=ramp('6e5228 8f6d38 ab8748 c29f5c d8b878'); CB=ramp('3f4046 5c5d63 7a7b80 98999c b6b6b4')
OK=ramp('4e3518 77552b 9c7441 b88f55 d2ac70'); SP=ramp('24160c 3c2616 573a22 6e4c2e 8a643e'); LF=ramp('1c3a16 2c5820 3f762c 57923c 74ae50'); RF=ramp('3a1712 5e271c 85392a a5503a c47252'); WL_=ramp('8d7c62 b5a383 d3c3a2 e7dabd f5ecd6')
def tx(t):
    n=lambda p=.6:R.choice([-1,-.5,0,0,.5,1])*p
    def p(f,x,y,w,h):
        if t=='grass':
            if f=='u': return cl(GR_,2.2+n(1))
            return cl(GR_,1.9+n()) if y<3+(x*7%5==0)+(x*3%4==1) else cl(DT,2+n(1))
        if t=='path': return cl(PT,2.3+n(1)) if f=='u' else cl(DT,2+n())
        if t=='dirt': return cl(DT,2+n(1))
        if t=='cobble':
            c=[(3,3),(10,2),(14,8),(6,9),(1,12),(11,13),(15,15)]; d=sorted(min(abs(x-a),16-abs(x-a))**2+min(abs(y-b),16-abs(y-b))**2 for a,b in c); return cl(CB,.6 if d[1]-d[0]<6 else 2.8-d[0]*.05+n(.5))
        if t=='brick': return cl(CB,.9 if y%8==7 or (x+(y//8)*8)%16==15 else 2.8+(y%8==0)*.8+n(.5))
        if t in('oak','spruce','roof'): rp=dict(oak=OK,spruce=SP,roof=RF)[t]; return cl(rp,.7 if y%4==3 else 1.4 if (x+(y//4)*5)%16==0 else 2.5+n(.7)+(y%4==0)*.5)
        if t=='log': return cl(SP,2.4+[0,.8,-.6,.3,-1,.5][x%6]+n(.4)) if f not in'ud' else cl(OK,2+((max(abs(x-7.5),abs(y-7.5))//2)%2)*.9)
        if t=='wall': return cl(WL_,2.6+n(.6)-(y>13)*.4)
        if t=='leaf': return cl(LF,2.2+n(1.8)) if R.random()>.16 else None
        if t=='win':
            if x in(0,15) or y in(0,15) or x in(7,8) or y in(7,8): return cl(SP,2.4+n(.4))
            return lit(cl(LAMP,2-(x+y)/16+n(.4)))
        if t=='hay': return cl(YE,1.8+[0,1,-.5,.6][x%4]+n(.6)) if y not in(3,4,11,12) else cl(RD,2)
    return p
def village():
    V={}; q=random.Random(4); X0,X1,Z0,Z1=-15,16,-11,15
    pz=lambda x: 2.2+1.6*np.sin(x/4)
    for x in range(X0,X1):
        for z in range(Z0,Z1):
            sq=(x-1)**2+(z-3)**2<26+q.random()*6; V[x,-1,z]='path' if (abs(z-pz(x))<1.6 or sq or abs(x+3)<1 and z<0) and q.random()>.06 else 'cobble' if sq and q.random()<.4 else 'grass'
    def house(x0,z0,w,d,h):
        for x in range(x0,x0+w):
            for z in range(z0,z0+d):
                for y in range(h):
                    ex,ez=x in(x0,x0+w-1),z in(z0,z0+d-1)
                    if not(ex or ez): continue
                    V[x,y,z]='log' if ex and ez else 'cobble' if y==0 else 'wall' if y<h-1 else 'spruce'
        m=x0+w//2; f=z0+d-1
        for x in range(x0+1,x0+w-1,2): 
            if x!=m: V[x,1,f]='win'
        for z in range(z0+1,z0+d-1,2): V[x0+w-1,1,z]='win'; V[x0,1,z]='win'
        V[m,0,f]='spruce';V[m,1,f]='spruce'
        for i in range((d+2)//2+1):
            for x in range(x0-1,x0+w+1):
                for z in(z0-1+i,z0+d-i):
                    if z0-1+i<=z0+d-i: V[x,h+i,z]='roof'
            for x in(x0,x0+w-1):
                for z in range(z0+i,z0+d-i): V[x,h+i,z]='wall'
    house(-12,-9,7,5,4); house(1,-10,8,6,4); house(11,-4,5,6,4)
    def tree(x,z,h):
        for y in range(h): V[x,y,z]='log'
        for y,r in((h-2,2),(h-1,2),(h,1),(h+1,1)):
            for a in range(-r,r+1):
                for b in range(-r,r+1):
                    if (abs(a)+abs(b)<2*r or q.random()<.3) and (x+a,y,z+b) not in V: V[x+a,y,z+b]='leaf'
    tree(-13,1,5); tree(-2,-9,6); tree(13,6,5); tree(-11,8,4)
    V[8,0,-2]='hay';V[9,0,-2]='hay';V[8,1,-2]='hay'; V[-6,0,-3]='hay'
    m=Model(); D={'n':(0,0,1),'s':(0,0,-1),'e':(1,0,0),'w':(-1,0,0),'u':(0,1,0),'d':(0,-1,0)}
    solid=lambda k:k in V and V[k]!='leaf'
    with m.at((0,0,0),0,2):
        for (x,y,z),t in V.items():
            for f,(a,b,c) in D.items():
                if solid((x+a,y+b,z+c)) or (f=='d' and y<0) or (t=='leaf' and (x+a,y+b,z+c) in V and f in'nwd'): continue
                base=tx(t); N=[solid((x+i,y+1,z+j)) for i,j in((-1,0),(1,0),(0,-1),(0,1))]
                def p(F,i,j,w,h):
                    v=base(F,i,j,w,h)
                    if v is None or len(v)==4: return v
                    k=1
                    if F=='u':
                        for on_,ds in zip(N,(i,15-i,j,15-j)):
                            if on_: k=min(k,.62+.06*ds)
                    elif F!='d' and solid((x+a,y-1,z+c)): k=min(1,.7+.05*(15-j))
                    return tuple(int(q*k) for q in v)
                m.b(x*16+8,y*16,z*16+8,16,16,16,p,f)
        # 풀, 꽃
        for _ in range(170):
            x,z=q.randrange(X0,X1),q.randrange(Z0,Z1)
            if V.get((x,-1,z))!='grass' or (x,0,z) in V: continue
            k=q.random(); cx,cz=x*16+8+q.uniform(-4,4),z*16+8+q.uniform(-4,4); hgt=[q.randint(3,11) for _ in range(12)]
            for yw in(45,-45):
                with m.j((cx,0,cz),y=yw):
                    if k<.7: m.b(cx,0,cz,12,12,.02,lambda f,i,j,w,h: cl(GR_,1.4+(12-j)*.2) if h-j<=hgt[i%12] and (i+j//4)%2==0 else None,'ns')
                    else:
                        rp=[RD,YE,PU,CRM,BL][int(k*97)%5]; m.b(cx,0,cz,8,12,.02,lambda f,i,j,w,h: cl(rp,2.6+(i==3)) if j<4 and abs(i-3.5)+abs(j-1.5)<3.2 else cl(MOS,2.4) if i in(3,4) and j>=4 or (j==8 and i in(5,6)) else None,'ns')
        # 울타리와 등불
        for x,z,l in((-6,5,1),(-7,5,0),(-8,5,0),(6,-1,1),(7,-1,0),(9,9,1),(10,9,0),(11,9,0),(-5,-3,1)):
            a,b=x*16+8,z*16+8; m.b(a,0,b,4,16,4,wood(OK,2.2))
            if l: 
                m.b(a,16,b,4,8,4,wood(OK,2.4)); m.b(a,24,b,6,7,6,glow(LAMP,1.4)); m.b(a,31,b,7,1.6,7,metal(ST,1.6)); m.b(a,23.4,b,7,1.2,7,metal(ST,1.6))
            else:
                for y in(6,12): m.b(a+8,y,b,12,3,2,wood(OK,2.4,False))
    return m
LAMPS=[(-5.5,1.8,5.5),(6.5,1.8,-.5),(9.5,1.8,9.5),(-4.5,1.8,-2.5)]
