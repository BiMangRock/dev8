"""좀비 커맨더의 3D 모델. 2D 도안(characters-2d-design v3)을 뼈대가 있는 모델로 옮겼다.
좌표: +z 정면, 캐릭터의 오른손이 -x, 2칸 = 마크 1픽셀(게임에서 0.5배)."""
from kit import *
MODELS={}
def model(name):
    def d(fn):
        def mk(): m=K(name); m.plant=None; fn(m); return m
        MODELS[name]=mk; return fn
    return d
AUR=R('2c1c0c 5a3c18 8c6426 b88c3c dcb866 f4e0a8'); CRI=R('1c060c 3c0c16 64141f 8c2028 b83c3c e08068'); BB=R('0e0c14 1a1822 2a2734 3f3a4c 5a546a 7e7890')
INK=hx('0c080c')
def panel(m,name,p,w,h,z,art,pal,base,res=None):
    """머리 속에 숨어 있다가 앞으로 나오는 표정 판. 앞면만 있다"""
    pf=on(base,n=(art,pal))
    with m.g((p[0],p[1],z),(0,0,0),name): m.b(p[0],p[1],z,w,h,1,lambda f,x,y,W,H:pf(f,x,y,W,H) if f=='n' else None,res=res)
def grip(m,s,X,y,z,r,b=2.8):
    """물건을 감아쥔 손가락과 엄지"""
    for i in(-1.5,-.2,1.1): m.b(X+s*.2,y+i-.6,z+2.6,4.2,1.1,1.6,flat(r,b))
    m.b(X-s*2.4,y-.2,z+1.6,1.4,2.4,2.4,flat(r,b+.3))

# ============================================================ 좀비 커맨더
def pet(m,name,p,k):
    """어깨의 구더기. 마디마다 꿈틀거린다"""
    x,y,z=p; GR=R('3c1418 6c282c a4685a d0ab8e e6d0b0 f4e8d0')
    with m.g(p,(0,0,0),name):
        with m.kind('worm'):
            with contextlib.ExitStack() as st:
                for i,w in enumerate((3.2,4.8,5.4,4.6,3.6)):
                    q=(x,y+w*.4*k,z+(i-2)*2.5*k); st.enter_context(m.g((x,y+1.6*k,z+(i-2.4)*2.5*k),(0,0,0))); c=GR if i<4 else BONE
                    m.b(x,y,q[2],w*k,w*.9*k,2.9*k,on(flat(c,3.1-(i%2)*.7),n=('k.k\n...\n.r.',dict(k=INK,r=hx('8e2430')))) if i==4 else flat(c,3.1-(i%2)*.7))
FLAG='''
ggggggggggggggggggggggggggg
gyyyyyyyyyyyyyyyyyyyyyyyyyg
gy.......................yg
gy.......wwwwwwww........yg
gy......wwwwwwwwww.......yg
gy......wwwwwwwwww.......y_
gy......wkkkwwkkkw.......yg
gy......wkkkwwkkkw.......yg
gy......wwkwwwwkww........g
gy.......wwwkkwww........y_
gy........wwwwww.........yg
gy........wkwkw..........yg
gy.....w..wkwkw..w.......y_
gy......ww......ww.......yg
gy........ww..ww..........g
gy........ww..ww.........y_
gy......ww......ww.......yg
gyyyyyyyyyyyy_yyyyyyyyy_yg_
gggggg_gggggg_ggg_ggggg____'''.strip('\n').split('\n')
@model('zombie_commander')
def _(m):
    W=24; boot=metal(BLK,2.6); sk=flesh(ZOM,2.7,2); gold=metal(AUR,3)
    for s in(-1,1): leg(m,s,W,(0,0,0),0,cloth(IND,2.5,seed=s),boot,boot,x=3.4,w=5.4,extra=lambda X,Y:m.b(X,Y+6,0,6,1.6,6,flat(BLK,3.4)))
    with m.g((0,W,0),(0,0,0),'body'):
        coat=lambda j,i:cloth(TEAL,2.6-(j==0)*.2,trim=AUR if j else None,seed=i,tr=1)
        skirt(m,W+2,6,4.4,[(9,6.6,0),(8,7.4,-5)],coat,n=9,tilt=-12)
        m.b(0,W-1,0,12,6,8,cloth(TEAL,2.6)); m.b(0,W+5,0,13.4,14,8.6,on(cloth(TEAL,3,seed=2,fold=.7),n=('''
..y..........
yyy..........
yyyyy........
.yyyyy.......
..yyYyyy.....
....yyyyy....
.....yYyyyy..
.......yyyyy.
.........yyyy
..........yyy
...........yy''',dict(y=AUR[4],Y=AUR[2])),s=('...........yy\n.........yyyy\n.......yyyyy.\n.....yyyyy...\n...yyyyy.....\n.yyyyy.......\nyyyy.........\nyy...........',dict(y=AUR[3]))))
        m.b(0,W+1.4,0,13.8,3.4,9,cloth(LEA,2.2)); m.b(0,W+1,4.8,5,4,1,gold); m.b(-5,W+.4,4.6,2.4,3.6,1.6,flat(LEA,3)); m.b(5,W+.4,4.6,2.4,3.6,1.6,flat(LEA,3))
        for x,y,c in((2.6,15,RED),(5,14.6,NAV)): m.b(x,W+y,4.6,1.8,2.4,.8,flat(c[1:],3)); m.b(x,W+y-1.8,4.7,1.8,1.8,1,flat(AUR,3.6))
        m.b(0,W+18.4,-.4,12.4,3,8.8,cloth(TEAL,2.2,trim=AUR)); m.b(0,W+20.4,-.4,6,2.6,6,flesh(ZOM,1.8))
        cape(m,(0,W+18.6,-4.8),4,4,[(13,8),(13,6),(8,-6)],lambda j,i:cloth(OLV,2.2+(i%2)*.3,rag=4 if j==2 else 0,seed=i+j,hem=AUR if j==2 else None),rot=(9,0,0),fan=5)
        def ep(X,y):
            s=1 if X>0 else -1; m.b(X+s*.4,y+.6,0,7.4,2,8,gold)
            for z in(-3,-1,1,3): m.b(X+s*3.6,y-2.6,z,1,3.6,1.2,flat(AUR,3.2+.3*z%1))
        with arm(m,1,W+17,(-42,30,30),(-62,20,0),cloth(TEAL,2.9),cloth(TEAL,2.7),sk,w=5.4,x=9,cuff=gold,pad=ep) as (X,y,z):
            grip(m,1,X,y,z,ZOM); h0=(m.T[-1][0]@np.array((X,y,z+1.4))+m.T[-1][1])[1]
            with m.item('flag',(X,y,z+1.4)):
                q=lambda v:v-h0+y; z1=z+1.4; m.plant=('flag',h0); m.b(X,q(0),z1,1.8,78,1.8,flat(LEA,2.8)); m.b(X,q(0),z1,2.4,3,2.4,gold); m.b(X,q(78),z1,4,2,4,gold); m.b(X,q(80),z1,2.4,4,2.4,metal(AUR,3.6)); m.b(X,q(84),z1,1.2,2,1.2,metal(AUR,4))
                for v in(58,75): m.b(X,q(v),z1,2.6,1.4,2.6,gold)
                with m.kind('banner'),contextlib.ExitStack() as st:
                    for i in range(9):
                        x0=X+.6+i*3; st.enter_context(m.g((x0,q(66),z1),(0,0,0)))
                        def pf(f,a,b,w,h,i=i):
                            if f in 'ud': return cl(OLV,3 if f=='u' else 1.4)
                            c=i*3+(a if f=='n' else 2-a if f=='s' else 2 if f=='e' else 0); c=FLAG[b][c] if c<len(FLAG[b]) else '_'; v=((b*2+i)%7==0)*-.5
                            return None if c=='_' else INK if c=='k' else cl(AUR,3+v) if c=='y' else cl(BONE,3.6+v) if c=='w' else cl(OLV,2.7+v)
                        m.b(x0+1.5,q(57),z1,3.1,19,1,pf,res=(3,19,1))
        with arm(m,-1,W+17,(0,0,0),(0,0,0),cloth(TEAL,3),cloth(TEAL,2.8),sk,w=5.4,x=9,cuff=gold,pad=ep) as (X,y,z):
            m.b(X,y-2.6,z+1.6,4,2.4,2.2,flat(ZOM,2.5)); m.b(X+2.4,y-1,z+1.4,1.4,2.8,2.2,flat(ZOM,3))
            with m.g((X-1.4,y-1.4,z+.6),(0,0,0),'finger'): m.b(X-1.4,y-5.8,z+.6,1.6,4.6,1.6,flat(ZOM,3.1))
        pet(m,'pet',(10.2,W+19.8,0),.8)
        H=W+21.6
        with m.g((0,H,0),(0,0,0),'head'):
            f0='''
............
............
............
............
.kkkk..kkkk.
.kwwk..kwwk.
.dwwd..dwwd.
.....DD.....
d...D..D...d'''
            P=dict(d=ZOM[1],D=ZOM[1],k=hx('1c2018'),w=BONE[4]); base=flesh(ZOM,2.9,5); m.b(0,H+3.4,0,12,9,11,on(base,n=(f0,P),e=('...........\n...........\n...........\n...........\n......d....\n.....dd....\n......dd...',P))); m.b(0,H+4.6,5.8,2.2,2.6,1.4,flat(ZOM,3.4)); m.b(0,H+1.6,-2.6,11.6,2,5.6,flesh(ZOM,2.4,5)); m.b(0,H+1,-.3,10,3,9.6,flat(RED,.3))
            # 색안경 뒤의 눈: 움직이는 눈동자와 눈꺼풀, 그리고 눈썹과 악문 이
            for s in(-1,1):
                with m.g((s*3,H+6.5,5.3),(0,0,0),SD[s]+'_iris'): m.b(s*3,H+5.8,5.36,1.1,1.3,.4,flat([hx('2a1210')]*6,2))
                panel(m,SD[s]+'_blink',(s*3,H+5.4),4,3,1.95,'dddd\neeee\nkkkk',dict(P,e=ZOM[2]),base); panel(m,SD[s]+'_half',(s*3,H+6.4),4,2,1.95,'dddd\nkkkk',P,base)
                with m.g((s*3,H+9.6,5.6),(0,0,0),SD[s]+'_brow'): m.b(s*3.1,H+9.1,5.9,4.4,1,.9,flat(R('10140f 1a2018 262e22 343e2e 465240 56644e'),2.4)); m.b(s*4.6,H+9.9,5.8,1.6,.6,.7,flat(R('10140f 1a2018 262e22 343e2e 465240 56644e'),2.8))
            panel(m,'grit',(0,H+5),10,2,1.95,'wwvkwwvkwwvkwwvkwwvk\nwwvkwwvkwwvkwwvkwwvk\nkkkkkkkkkkkkkkkkkkkk\nwvkwwvkwwvkwwvkwwvkw',dict(w=BONE[3],v=BONE[2],k=hx('3a1214')),flat(RED,.3),(20,4,1))
            for x,h in((-4,1.4),(-2,1),(.4,1.5),(3.6,1.2)): m.b(x,H+3.6-h,4.9,1.3,h,1,bone(3))
            for s in(-1,1): m.b(s*6.4,H+5,-.6,1.2,3.4,2.4,flesh(ZOM,2.5))
            panel(m,'pain',(0,H+3.4),12,9,1.95,'''
............
............
............
.kk......kk.
..kkk..kkk..
.kk.d..d.kk.
.d........d.
.....DD.....
dd..D..D..dd''',dict(P,k=hx('141a12')),base)
            with m.g((0,H+3,-2),(0,0,0),'jaw'):
                m.b(0,H-1,.2,11,3,11,flesh(ZOM,2.5,8)); m.b(0,H-1.4,4.8,5,2.4,2,flat(ZOM,3)); m.b(0,H+1.6,.2,9.4,.6,9.4,flat(RED,1))
                for x,h in((-3,1.8),(1.8,1.2),(3.2,1.9)): m.b(x,H+1.8,5,1.3,h,1.2,bone(3.4))
            with m.g((0,H+8,6),(0,0,0),'glasses'):
                g=metal(BLK,1.6); m.b(0,H+8.1,6.2,13,1.2,1.2,g)
                for s in(-1,1): m.b(s*3.1,H+5.2,6.2,5,3.4,1.2,on(flat(BLK,.8),n=('.WW..\nWW...\nW....',dict(W=STL[3])))); m.b(s*6.7,H+7.6,.8,.8,1.4,11.6,g)
            with m.g((0,H+11,-5),(0,0,0),'cap'):
                cb=(H+11); m.b(0,cb,0,13.2,3,12.4,on(cloth(OLV,1.6),n=('.............\nyyyyyyyyyyyyy',dict(y=AUR[3])))); m.b(0,cb+2.8,.2,17,3,15,cloth(OLV,2.8,seed=3)); m.b(0,cb+5.8,-.6,13,1.4,11,cloth(OLV,3.4))
                with m.g((0,cb,6),(16,0,0)): m.b(0,cb-.4,8.2,12.4,1.2,5,flat(BLK,2.6)); m.b(0,cb-.5,10.6,12.6,1.4,.8,gold)
                m.b(0,cb+1.6,7.6,6,6,1.2,on(gold,n=('.wwww.\nwwwwww\nwkwwkw\nwwkkww\n.wkkw.\n.w..w.',dict(w=BONE[4],k=INK))))
