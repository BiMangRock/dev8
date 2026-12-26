from kit import *
SK=ramp('6e4232 95604a b97e5f cf9878 e2b594'); NS=ramp('6b3a30 8f5343 ab6a54 c08068 d39a80')
TEAL=ramp('10302f 1a4a45 27695f 3a8a78 5fae95'); CRM=ramp('8a7350 b89f74 d9c597 ece0bd faf5e0'); GLD=ramp('6b3f12 a56a1c d99a2e f3c653 ffe99a')
LEA=ramp('24140f 41251a 633b27 875638 ab7850'); WD=ramp('33200f 543619 7a5128 9c6d3a bd8d54'); DW=ramp('1e120b 352012 4f321c 69462a 85603d'); RD=ramp('4e0f18 82202a b83636 dc5a48 f38c6c')
IR=ramp('4a4b50 74757a 9c9b9b c0bdb8 dfdbd2'); ST=ramp('2a2d36 474c58 6c7380 98a0aa ccd4da'); HB=ramp('24130d 3f2418 5c3825 7a4f35 976a49')
EM=ramp('0d6b3c 1fa85a 41da7c 8ff5b0'); MOS=ramp('203a16 34591f 4e7d2b 6d9f3a 93c14f'); CLO=ramp('302030 4c3148 6c4a62 8a677c a88a9a')
LAMP=ramp('ff9c2c ffc848 ffec90 fffce0'); LAV=ramp('b8321a f0661c ff9f30 ffd968'); ICE=ramp('5a93c8 88c2ea b4e2fa e4f8ff'); SNW=ramp('8fa6c8 b4c8e0 d4e2f0 edf5fb ffffff')
W=(247,244,234); K=(28,20,28)
def hand(m,x,y,z,rp=SK,open_=False):
    m.b(x,y-4,z,5,4,5,plain(rp,2.6))
    if open_:
        for i in(-1.7,0,1.7): m.b(x+i,y-7,z+.6,1.4,3.4,2,plain(rp,2.4,.1))
    else: m.b(x,y-6,z+.8,5,2.4,4,plain(rp,2.1))
def spawn_egg(m,x,y,z,c,sp,k=1):
    p=lambda f,X,Y,w,h: cl(sp,2.2) if (X*5+Y*3+OF[f])%7 in(0,1) else cl(c,2.6+SH[f]*.7-Y/h+(X==1)*.6)
    m.b(x,y,z,4,1,4,p); m.b(x,y+1,z,6,4,6,p); m.b(x,y+5,z,5,2,5,p); m.b(x,y+7,z,3,1,3,p)
G1=ramp('274d2a 3c7440 58a058 82c678 b4e6a0'); BL=ramp('1f3a6e 2f5ba0 4c84cc 80b0e8 c0dcfa'); PU=ramp('3a1c62 5e3296 8850c4 b080e4 dabcf8'); YE=ramp('8a5210 c4821c eeb030 ffd45c fff0a8')

def shopkeeper(m,act=0):
    """상점 주민: 한쪽 다리에 무게를 싣고, 물건을 내밀며 흥정하는 떠돌이 상인"""
    HY=23
    # 다리: 오른다리는 딛고 왼다리는 살짝 앞으로
    for s,hx_,kx,yw in((-1,-13,16,-10),(1,4,0,14)):
        with m.j((s*4,HY,0),x=hx_,y=yw):
            m.b(s*4,12,0,7,12,7.4,cloth(LEA,2.2,seed=s+3,fold=.7))
            with m.j((s*4,12,0),x=kx):
                m.b(s*4,3,0,6.4,9.4,6.8,cloth(LEA,1.7,fold=.7)); m.b(s*4,5,0,7.6,4,8,plain(HB,2.4)); m.b(s*4,8.4,0,8.4,1.6,8.8,plain(CRM,1.8))
                m.b(s*4,0,1.2,7.4,5,10,plain(HB,1.8)); m.b(s*4,0,1.4,7.8,1.2,10.6,plain(DW,.8,.1))
    with m.j((0,HY,0),z=-3,x=4):
        # 외투 자락 (살짝 벌어짐)
        for i,(a,w,l) in enumerate(((28,8,15),(70,9,17),(115,9,18),(160,9,19),(-160,9,19),(-115,9,17),(-70,9,18),(-28,8,14))):
            t=np.radians(a); x,z=7*np.sin(t),4.6*np.cos(t)
            with m.j((x,HY+2,z),y=a,x=-(12+(i*5)%9)): m.b(x,HY+2-l,z,w,l,1,cloth(TEAL,2.3,GLD if i%2 else GLD,seed=i*3))
        m.b(0,HY,0,14,21,8.6,cloth(CRM,2.8,seed=2,fold=.5))
        for s in(-1,1):
            m.b(s*5.4,HY,0,5.4,20.6,10,cloth(TEAL,2.6,seed=4+s)); m.b(s*2.9,HY+2,4.9,1.4,19,.8,plain(GLD,2.4))
            m.b(s*1.2,HY+6,4.5,1,12,.5,plain(LEA,2)) if s<0 else None
        for y in(8,12,16): m.b(0,HY+y,4.6,1.6,1.6,.8,metal(GLD,3))
        m.b(0,HY+1,0,15.6,3.6,11,plain(LEA,1.9)); m.b(0,HY+.8,5.4,4.6,4,1,metal(GLD,2.8))
        # 허리춤 물건: 주머니, 열쇠, 돌돌 만 종이
        with m.j((7.4,HY+2,3),z=8,y=30): m.b(8,HY-6,3,5.4,7,4.4,cloth(LEA,3)); m.b(8,HY-1,3,6,2.6,5,plain(LEA,2)); m.b(8,HY-1.6,5.4,1.4,1.4,.8,metal(GLD,3))
        with m.j((-7,HY+2,4),z=-6): m.b(-7.6,HY-1,4.6,3,3,.8,on(metal(GLD,3),'ns','...\n._.\n...',{})); m.b(-8,HY-6,4.6,1,5.4,.8,metal(GLD,2)); m.b(-6.8,HY-5,4.9,1,4.4,.8,metal(IR,2.6))
        # 배낭 끈과 배낭 (몸보다 살짝 기울어짐)
        for s in(-1,1): m.b(s*5.6,HY+5,5.4,2.2,16,.8,plain(LEA,2.8)); m.b(s*5.6,HY+20.6,0,2.4,.9,11.4,plain(LEA,3))
        with m.j((0,HY+8,-5),z=5,x=-3):
            BP=ramp('3a2416 5e3c22 855a34 a87a4c c89c6c'); z=-11
            m.b(0,HY-1,z,19,23,11.6,cloth(BP,2.3,fold=.6)); m.b(0,HY+15,z,20.4,8,13,plain(BP,3)); m.b(0,HY-1.4,z,19.8,3,12.4,plain(LEA,1.6))
            for s in(-1,1): m.b(s*5.6,HY+7,z-6.2,2,14,1,plain(LEA,2)); m.b(s*5.6,HY+8,z-6.8,2.8,2.8,.8,metal(GLD,2.8)); m.b(s*11,HY+1,z,4,10,8,cloth(BP,2)); m.b(s*11,HY+9.4,z,4.8,2.6,8.8,plain(LEA,2.6))
            # 담요, 냄비, 두루마리, 석궁
            m.b(0,HY+23,z,24,6,6.4,lambda f,x,y,w,h: cl(RD if x%8<5 else CRM,2.4+SH[f]*.6-(y==h-1)+(y==0)*.6) if f not in'ew' else cl(CRM,2+(x+y)%2)); 
            for x in(-7,7): m.b(x,HY+22.6,z,1.6,7,7.4,plain(LEA,1.8))
            for x,l,rp,a in((-5,15,CRM,9),(3,12,BL,-7)):
                with m.j((x,HY+24,z+4),z=a): m.b(x,HY+20,z+5,3,l,3,cloth(rp,2.8,fold=.4)); m.b(x,HY+18+l-4,z+5,3.6,1.6,3.6,plain(RD,2))
            with m.j((-13,HY+12,z),z=-9): m.b(-15,HY+1,z,2,7,7,metal(IR,1.6)); m.b(-14.6,HY+8,z,1,6,1.4,metal(IR,2))
            with m.j((13,HY+20,z+3),z=-6 if not act else 12):
                m.b(14.6,HY+11,z+3,1,9,1,metal(ST,2)); m.b(14.6,HY+10,z+3,6,1.4,6,metal(ST,1.6)); m.b(14.6,HY+4.4,z+3,4.6,5.6,4.6,on(glow(LAMP,1.6),'nsew','',{})); m.b(14.6,HY+3.4,z+3,6,1.2,6,metal(ST,1.6))
                for a in(-2.6,2.6):
                    for c in(-2.6,2.6): m.b(14.6+a,HY+4,z+3+c,.8,6.4,.8,metal(ST,1.4))
            m.b(12,HY+20.4,z+3,6,1.6,1.6,wood(DW,2,False))
        # 목도리
        m.b(0,HY+19.4,.6,13,4.4,11.4,cloth(RD,2.4,fold=.8)); 
        with m.j((4,HY+20,6),z=12,x=-10): m.b(4.4,HY+8,6.4,5,13,1.2,lambda f,x,y,w,h: None if y==h-1 and x%2 else cl(CRM if y in(h-4,h-3) else RD,2.4+FOLD[x%12]*.6-y*.05))
        # 머리: 손님 쪽으로 고개를 돌리고 갸웃
        with m.j((0,HY+22,0),y=-16,z=6,x=3):
            Y=HY+22
            fc='''
................
................
................
................
................
.HHHH......HH...
HHHHHH...HHHHHH.
.........H...HH.
.WWWGK....WWGKK.
.WWGGK....WGGKK.
.ddddd....ddddd.
................
..r..........r..
.rrr........rrr.
................
...mm.......mm..
....mmmmmmmmm...
................'''
            pal=dict(H=HB[1],W=W,G=(38,150,92),K=(14,60,44),d=SK[1],r=(214,138,112),m=(96,42,40))
            m.b(0,Y,0,16,18,15,on(plain(SK,2.8,.15,0),'n',fc,pal)); m.b(0,Y+1.6,8.6,4,8.4,4.4,plain(NS,2.6,.1)); m.b(0,Y+1,9,4.8,3,5,plain(NS,2.3,.1))
            for s in(-1,1):
                with m.j((s*2,Y+3.6,8),z=s*-16): m.b(s*4.6,Y+2.6,8.4,6.4,2.4,1.8,hair(HB,2.6,0)); m.b(s*8,Y+3.4,8.2,1.6,2.6,1.4,hair(HB,3,0))
                m.b(s*8.6,Y+5,-.5,1.6,4.4,3.2,plain(SK,2.2)); m.b(s*8.1,Y+7,-1.4,1,9,9,hair(HB,2,4,seed=s+5))
            m.b(0,Y+1,-6.8,17,16,3.4,hair(HB,1.9,4)); 
            with m.j((0,Y+1,-8),x=14): m.b(0,Y-6,-8.6,4.4,8,3.4,hair(HB,2.2,2)); m.b(0,Y-.4,-8.6,5,1.6,4,plain(RD,2.4))
            # 챙이 휘어진 모자
            with m.j((0,Y+15,0),z=-7,x=-4):
                HT=ramp('2a1a14 46301f 684a30 8a6844 ac8a60'); m.b(0,Y+14.6,0,21,1.8,19,cloth(HT,2.2,fold=.3))
                for s in(-1,1):
                    with m.j((s*10,Y+15,0),z=s*32): m.b(s*12.4,Y+14.6,0,5.4,1.6,17,plain(HT,2.4))
                m.b(0,Y+16,-.4,15,6.6,13.6,cloth(HT,2.8,fold=.4)); m.b(0,Y+16,-.4,15.8,2.6,14.4,plain(TEAL,2.8)); m.b(-1,Y+22,-1,11.6,2.2,10.4,plain(HT,2.8)); m.b(4.6,Y+15.8,7,3.4,3.4,1,metal(GLD,3))
                for a,l in((-26,14),(-40,11)):
                    with m.j((8,Y+17,0),z=a,x=-14): m.b(8.4,Y+17,0,3.6,l,1,lambda f,x,y,w,h: None if y==0 and x in(0,w-1) and w>2 else cl(RD if y>4 else CRM,2.8+(x==1)*.8))
        # 왼팔(손님 앞): 스폰알을 내민다
        with m.j((-9.4,HY+18,0),x=-42 if not act else -62,z=-12,y=-6):
            m.b(-9.4,HY+7,0,6.6,13,7,cloth(TEAL,2.6,seed=8)); m.b(-9.4,HY+17,0,7.6,3.6,8,cloth(TEAL,3))
            with m.j((-9.4,HY+8,0),x=-46):
                m.b(-9.4,HY+2,0,7,7.6,7.4,cloth(CRM,2.8,fold=.6)); m.b(-9.4,HY+1.6,0,7.8,2,8.2,plain(TEAL,3)); m.b(-9.4,HY-3,0,4.8,5,4.8,plain(SK,2.4))
                with m.j((-9.4,HY-3,0),x=88):
                    m.b(-9.4,HY-4.4,1.6,6.4,2.2,7,plain(SK,2.8)); spawn_egg(m,-9.4,HY-2.2,1.8,G1,CRM)
                    for q in(-3.4,3.4): m.b(-9.4+q,HY-3.6,3,1.4,3.4,2,plain(SK,2.6))
        # 오른팔: 허리에 손
        with m.j((9.4,HY+18,0),z=38 if not act else 128,x=10 if not act else -14):
            m.b(9.4,HY+7,0,6.6,13,7,cloth(TEAL,2.5,seed=5)); m.b(9.4,HY+17,0,7.6,3.6,8,cloth(TEAL,3))
            with m.j((9.4,HY+8,0),z=-92,x=-12) if not act else m.j((9.4,HY+8,0),z=34): m.b(9.4,HY-1,0,6.6,10,6.8,cloth(CRM,2.6,fold=.6)); m.b(9.4,HY-1.6,0,7.6,2,7.8,plain(TEAL,3)); hand(m,9.4,HY-1,0,open_=bool(act))

def shop_block(m):
    """터렛 부품 거래소: 한 블록 안에 들어가는 가판대"""
    ST2=ramp('45464e 64666e 85878c a5a7a8 c4c4c0')
    br=lambda f,x,y,w,h: cl(ST2,1 if (y%4==3 or (x+(y//4%2)*4)%8==7) else 2.6+SH[f]*.5+nz(.3)*.7)
    m.b(0,0,0,32,4,32,br)
    m.b(0,4,-1,28,13,26,wood(WD,2.2)); 
    for s in(-1,1):
        for z in(-13,12): m.b(s*14,4,z,3.6,14,3.6,wood(DW,2.4))
        m.b(s*14,18,-13.6,2.6,11,2.6,wood(DW,2.6))
    m.b(0,17,0,32,2,32,wood(WD,3,False)); 
    # 앞으로 늘어진 천과 서랍 셋
    m.b(-3,7,15.9,13,12,.8,lambda f,x,y,w,h: None if y>h-4 and abs(x-w/2+.5)>(h-y)*1.9 else cl(GLD,2.8) if y in(1,2) or x in(0,w-1) else cl(TEAL,2.7+FOLD[x%12]*.5) if not(4<=y<=8 and abs(x-6)+abs(y-6)<=2) else cl(EM,2.6-(x>6)))
    m.b(-3,18.9,8,13,.5,15.6,cloth(TEAL,2.8,fold=.3))
    for i,(x,y,o) in enumerate(((8.4,11.4,3),(8.4,5.4,0))): m.b(x,y,12.4+o/2,8,5,1.6+o,wood(WD,3.1,False)); m.b(x,y+2,13.6+o,2.4,1.4,1,metal(GLD,3))
    with m.j((8,15,15),z=14): m.b(7,15.4,14.6,3.4,3.4,2,metal(IR,2.6)); m.b(10,15.8,14.2,4.4,1.4,1.4,metal(GLD,2.4))
    # 옆면 선반
    for s in(-1,1):
        m.b(s*13.9,6,-1,.8,9.4,19,lambda f,x,y,w,h: cl(DW,.6+(y>h-3)*.4)); m.b(s*14.6,5,-1,2.4,1.4,20,wood(WD,3,False))
        for z,c,sp in((-7,YE,DW),(0,BL,CRM),(7,PU,YE)) if s>0 else ((-7,G1,CRM),(0,RD,CRM),(7,IR,ST)): spawn_egg(m,s*13.4,6.2,z-1,c,sp)
    # 상판 위: 저울, 펼친 장부와 깃펜, 동전, 스폰알 둥지, 촛불
    m.b(-10,19,6,5,1.4,5,metal(GLD,2)); m.b(-10,20,6,1.2,8,1.2,metal(GLD,3))
    with m.j((-10,27,6),z=9):
        m.b(-10,27,6,11,1,1.2,metal(GLD,3))
        for s,g in((-1,1),(1,0)):
            m.b(-10+s*5,23,6,.5,4,.5,metal(GLD,1.6)); m.b(-10+s*5,22.4,6,5,1,5,metal(GLD,2.6)); m.b(-10+s*5,23.4,6,2.4,2,2.4,glow(EM,1.4) if g else metal(ST,2))
    with m.j((2,19,7),y=-12):
        for s in(-1,1):
            with m.j((2,19.4,7),z=s*7): m.b(2+s*3.2,19.2,7,6.2,1.4,8,lambda f,x,y,w,h: cl(CRM,3.2-(y%2==1 and 0<x<w-1)*1.3) if f=='u' else cl(CRM,1.6))
        with m.j((6,20,5),z=-38): m.b(6,20,5,.8,8,.8,plain(CRM,3)); m.b(6,23,5,.8,5.6,2.4,plain(RD,2.6))
    for x,z,n in((10,9,5),(13,8,3),(11.4,12.4,2)):
        for i in range(n): m.b(x+(i%2)*.4,19+i,z,3,1,3,plain(GLD,2.6+(i%2)*.7,.2,0))
    m.b(-13.4,19,13.4,2.6,3.4,2.6,plain(CRM,3.2)); m.b(-13.4,22.4,13.4,1,2.2,1,glow(LAMP,2))
    m.b(-8,19,-6,6,4,6,wood(DW,3)); m.b(-8,23,-6,4,1.6,4,metal(IR,2.6)); m.b(5,19,-6,8,3,6,cloth(LEA,3)); m.b(5,22,-6,5,1.6,4,plain(GLD,3))
    m.b(0,19,-12.4,27,9,1,wood(WD,1.6))
    # 처진 천막: 줄마다 높이가 조금씩 다르다
    for i in range(8):
        x=-14+i*4; rp=RD if i%2==0 else CRM; sag=[0,.5,.8,1,1,.8,.5,0][i]
        with m.j((x,31-sag,-14),x=17):
            m.b(x,30-sag,-7.6,4,1.2,15,cloth(rp,1.7,fold=.35,seed=i)); m.b(x,26.4-sag,-.2,4,4.6,.9,lambda f,X,y,w,h,rp=rp: None if y==h-1 and X in(0,w-1) else cl(rp,2.4-(y==0)))

def bee(m,act=0):
    """소환된 벌: 배를 말아 침을 겨누고 날아드는 꿀벌"""
    BK=ramp('140d10 251a1a 3a2a24 54402f 74593d'); FL=ramp('9a6a1c c99530 ecc05a fbe096 fff6d0'); Y=ramp('8a4a0c bf7614 eda422 ffc93e ffe788'); y=20
    WG=ramp('86aacc a9cbe6 cbe4f4 e8f6fd ffffff')
    with m.j((0,y,0),x=-10 if not act else -24):
        # 가슴: 복슬복슬한 털
        m.b(0,y-5,0,13,12,10,fur(FL,2.4)); m.b(0,y-4,0,14.4,9,8,fur(FL,2.2)); m.b(0,y-3.4,0,11,9,12,fur(FL,2.7))
        # 배: 세 마디가 아래로 말림
        ab=lambda k:(lambda f,x,yy,w,h: (cl(BK,1.8+R.choice([-.5,0,.6])) if ((x if f=='e' else w-1-x if f=='w' else yy if f in'ud' else 99)+k)%6<3 and f in 'ewud' else cl(Y,2.6+SH[f]*.7+R.choice([-.8,0,.5])-(yy/max(1,h-1)*.9 if f in 'ew' else 0))) if f not in 's' else cl(BK,2))
        with m.j((0,y+3,-5),x=-14 if not act else -30):
            m.b(0,y-6,-9,13,13,9,ab(0))
            with m.j((0,y+2,-13),x=-16 if not act else -28):
                m.b(0,y-5.4,-16,11,11,7,ab(3))
                with m.j((0,y+1,-19),x=-18 if not act else -26):
                    m.b(0,y-4,-21,8,8,5,ab(0)); m.b(0,y-2.6,-24,4.6,4.6,2.4,plain(BK,2)); m.b(0,y-1.4,-27,1.8,1.8,5,metal(ST,3)); m.b(0,y-1,-30,.9,.9,3,metal(ST,3.6))
        # 머리
        with m.j((0,y,5),x=12 if not act else 26,z=5):
            eye=lambda f,x,yy,w,h: W if (x,yy) in((1,1),(2,1),(1,2)) and f=='n' else cl(BK,1+((x+yy)%3==0)*1.2+(yy>h-3)*1.4)
            m.b(0,y-5,9.4,11,10.6,8,fur(Y,2.6,0)); m.b(0,y+4,8.6,8,2.6,6,fur(FL,3,0))
            for s in(-1,1):
                m.b(s*4.8,y-2.4,11,4.4,7,6.6,eye); m.b(s*3.4,y+4.2,13.8,3.4,1,1,plain(BK,1.6))
                with m.j((s*2,y+5,12),x=32,z=s*-20):
                    m.b(s*2,y+5,12,1,5,1,plain(BK,1.4))
                    with m.j((s*2,y+10,12),x=48): m.b(s*2,y+10,12,1,5,1,plain(BK,1.8)); m.b(s*2,y+14,12,1.8,2,1.8,plain(BK,2.6))
                with m.j((s*1.6,y-4,13),z=s*14): m.b(s*1.6,y-7.4,13,1.2,3.6,1.6,plain(BK,2))
            m.b(0,y-3.6,13.4,3.4,2.6,1,plain(FL,3)); m.b(0,y-4.6,13.2,2,1.4,1.2,plain(BK,1))
        # 다리 여섯: 마디가 꺾임. 뒷다리엔 꽃가루
        for s in(-1,1):
            for z,a,b_,l in((3.4,-34,40,5),(0,6,34,5.4),(-3.4,34,20,6.4)):
                with m.j((s*4,y-4,z),z=s*26,x=a):
                    m.b(s*4,y-4-l,z,1.8,l+1,1.8,plain(BK,2))
                    with m.j((s*4,y-4-l,z),z=s*-34,x=b_):
                        m.b(s*4,y-9.6-l,z,1.3,5.8,1.3,plain(BK,1.4))
                        if z<-3: m.b(s*4,y-7.6-l,z-.4,3.4,4,3.4,fur(Y,3,0))
        # 날개 두 쌍 (위로 젖힘)
        wing=lambda f,x,yy,w,h: None if (x in(0,w-1) and yy in(0,h-1)) else cl(WG,1 if (x+yy*2)%7==0 or yy==h//2 else 2.8+nz(.2)*.5)
        for s in(-1,1):
            up=(30 if not act else 48)
            with m.j((s*3.4,y+6,1),z=s*up,y=s*20): m.b(s*13,y+6,-1,20,.7,9,wing)
            with m.j((s*3.4,y+6,-2),z=s*(up-16),y=s*38): m.b(s*10,y+5.6,-4,14,.7,7,wing)

def maggot(m,act=0):
    """기생 구더기: 몸을 말아 올리며 기어와 이빨 고리를 벌리는 벌레"""
    PL=ramp('4d5a2a 7a8a45 a8b26a cdd092 ebeabf'); GR=ramp('28351a 425425 62783a 84994e a8b86c'); MG=ramp('2e0c1c 54162f 842a48 b04c64 d8848c'); BO=ramp('8c7a56 b8a67c dccfa6 f3ebcd ffffff')
    def seg(rp,k):
        def p(f,x,y,w,h):
            if f in 'ew':
                if y==h//2 and x==w//2: return MG[1]
                if (y+k)%5==0 and x>w-3: return cl(MG,2)
                return cl(rp,2.9+SH[f]-(y/h)*1.4-(x in(0,w-1))*.9+nz(.25)*.5)
            if f=='u': return cl(MG,2.4) if abs(x-w/2+.5)<1 and (y+k)%3 else cl(rp,3.2+nz(.3)*.6-(y in(0,h-1))*.8)
            return cl(rp,2.2+SH[f]*.6+nz(.3)*.5)
        return p
    def legs(w,y,z):
        for s in(-1,1): m.b(s*(w/2-1.4),y-1.4,z,2.4,2.4,2.2,plain(GR,1.6))
    # 꼬리에서 가운데까지: 등이 솟았다 내려오며 기는 모양
    P=[(-22,.2,5,5,4,-6),(-18.4,.6,8,7.4,5,-12),(-13.8,1.6,11,9.6,5.4,-14),(-8.6,3.4,13,11,5.8,-6),(-3,3.8,13.6,11.6,6,6),(2.6,2.4,13,11.4,5.8,14)]
    yaw=0
    for i,(z,y,w,h,d,a) in enumerate(P):
        x=[3.4,2.4,1,-.2,-.6,-.2][i]
        with m.j((x,y,z),x=a,y=[-22,-16,-10,-4,2,4][i]):
            m.b(x,y,z,w,h,d,seg(PL if i%2 else GR,i)); m.b(x,y+.7,z+d/2,w-2,h-1.6,1.6,plain(MG,1.2)); 
        if i in(1,2,5): legs(w,1.4,z)
    # 앞몸을 치켜듦
    with m.j((0,5,5),x=-34 if not act else -52,y=6):
        m.b(0,1,8,12.4,11,5.6,seg(PL,1)); m.b(0,2,5,11,9.4,3,plain(MG,1.2)); legs(12,2,8)
        with m.j((0,6,11),x=-6 if not act else 4):
            m.b(0,1.6,13,11.4,10,5,seg(GR,2)); m.b(0,2.4,10.6,9.6,8.6,2,plain(MG,1.2)); legs(11,2.6,13)
            with m.j((0,6,15),x=26 if not act else 30,z=7):
                # 입: 안으로 겹겹이 난 이빨
                m.b(0,1,17.6,10.4,10.4,5,seg(PL,3),'sewud'); m.b(0,1,20,10.4,10.4,.2,lambda f,x,y,w,h: cl(PL,2.4+nz(.3)*.5) if (x-4.5)**2+(y-5.4)**2>15 else (18,5,12) if (x-4.5)**2+(y-5.4)**2<4 else cl(MG,1.6+((x+y)%2)*.9),'n')
                for q in range(8):
                    t=np.radians(45*q+10); 
                    with m.j((0,5.6,20),z=45*q+10):
                        with m.j((0,9.6,20),x=34): m.b(0,7.8,20.8,1.5,3.2,1.2,plain(BO,2.8,.1)); m.b(0,6.8,20.8,.8,1.4,.8,plain(BO,3.4,.1))
                for s in(-1,1):
                    m.b(s*3.4,10.6,18.4,2.6,2.2,2.6,lambda f,x,y,w,h: lit((214,255,110)) if (x,y)==(1,0) else (30,10,26)); m.b(s*4.8,8.8,17,1.6,1.8,1.8,lambda f,x,y,w,h: (30,10,26))
                    with m.j((s*5,4,20),y=s*-24,z=s*10): m.b(s*5.6,2.4,21,2,2.6,4,plain(BO,1.8)); m.b(s*5.2,2.8,23.6,1.2,1.5,2,plain(BO,3))
                # 침
                m.b(1.6,-2.6,20.4,.8,3.6,.8,plain(ramp('9ac83c c0ea58 dcff8a'),1.4))
    for x,y,z in((-3.6,14.6,-5),(3.2,14,1),(2.6,11.6,-14)): m.b(x,y,z,2.8,1.6,2.8,plain(MG,3.4))

def iron_golem(m,act=0):
    """수호 철골렘: 금 간 철판 틈으로 화덕 불빛이 새는, 덩굴 감긴 거인"""
    I=ramp('5c5650 868078 ada69c cfc8bd ebe5da'); I2=ramp('3c3835 5e5852 7e776f a0988d c2baad'); CU=ramp('54281a 86442a b86a40 d8925c f0ba86')
    mt=lambda b=2.7,riv=False: metal(I,b,riv,.05)
    def crack(base,seed,dens=1):
        q=random.Random(seed); pts={}
        def p(f,x,y,w,h):
            if f not in pts:
                S={};
                for _ in range(dens if f in 'nse' else 0):
                    a,b=q.randrange(2,max(3,w-2)),0 if q.random()<.5 else h//2
                    for i in range(max(4,h//2)): S[(a,b)]=i; b+=1; a+=q.choice([-1,0,0,1])
                pts[f]=S
            if (x,y) in pts[f]: return lit(cl(LAV,1.6+(pts[f][(x,y)]%3==1))) 
            if (x-1,y) in pts[f]: return cl(I2,1.4)
            return base(f,x,y,w,h)
        return p
    def vine(x,y,z,l,ax='n'):
        for i in range(l): 
            o=[0,.8,0,-.8][i%4]; m.b(x+(o if ax=='n' else 0),y-i*2-2,z+(o if ax!='n' else 0),3 if ax=='n' and i%2 else 2,2.2,1.4 if ax=='n' else 2.6,lambda f,X,Y,w,h: cl(MOS,2.4+nz(.5)))
        
    H=32
    # 다리: 성큼 내딛는 걸음
    for s,a,k in((-1,-22,18),(1,16,14)) if act else ((-1,-7,6),(1,5,4)):
        with m.j((s*8,H,0),x=a,z=s*4):
            m.b(s*8,15,0,11,18,10,crack(mt(2.6),s+40)); m.b(s*8,24,0,13,6,12,mt(2.2,True))
            with m.j((s*8,16,0),x=k):
                m.b(s*8,4,0,12,12.6,11,mt(2.4)); m.b(s*8,12.6,1.4,12.6,5,11,metal(CU if s>0 else I2,2.6,True)); m.b(s*8,0,1.6,14,5.4,15,metal(I2,2.6)); 
                for t in(-4,0,4): m.b(s*8+t,0,9.6,3.4,3.4,2,metal(I2,2))
    with m.j((0,H,0),x=8 if not act else 20,y=0 if not act else -20):
        m.b(0,H-2,0,18,10,12,metal(I2,2.2)); m.b(0,H+3,0,20,3,13.4,plain(LEA,2)); m.b(0,H+5,0,15,5,10,glow(LAV,1))
        # 갈비처럼 겹친 철판 몸통
        m.b(0,H+9,0,30,9,18,crack(mt(2.4,True),3,2)); m.b(0,H+17,.6,37,12,21,crack(mt(2.8,True),9,3)); m.b(0,H+28,-1,32,4,18,mt(3.2))
        m.b(9,H+18.6,11.4,12,8,1,metal(CU,2.6,True)); m.b(-12,H+11,9.4,7,5,1,metal(CU,2.2,True))
        with m.j((-6,H+25,11),z=-14): m.b(-6,H+22,11.4,11,3,1.2,plain(LEA,2.6))
        for x,l in((-17,7),(-14.4,4),(-11.6,2)): vine(x,H+30,11.6,l)
        for z,l in((-6,6),(-2,3)): vine(18.8,H+29,z,l,'e'); vine(-18.8,H+30,z,l+1,'e')
        m.b(-9,H+30.4,3,16,2.4,12,lambda f,x,y,w,h: None if y==h-1 and f not in'ud' and x%3==0 else cl(MOS,2.4+SH[f]*.6+nz(.5)))
        # 양귀비
        m.b(-13,H+32,6,1,4,1,plain(MOS,2)); m.b(-13,H+36,6,4,1.6,4,plain(RD,3)); m.b(-13,H+37,6,1.6,1.2,1.6,plain(YE,3))
        # 고개: 앞으로 내밀고 아래를 굽어봄
        with m.j((0,H+27,8),x=6 if not act else -12,y=-14 if not act else 18,z=3):
            Y=H+24
            fc='''
................
................
................
.SSSSS....SSSSS.
SDDDDDS..SDDDDDS
.DWOKD....DOKWD.
.DDDDD....DDDDD.
................
................
................
................
................
................
................
....DDDDDDDD....
...D........D...
................
................
................'''
            m.b(0,Y+5,8,11,6,8,metal(I2,1.8)); m.b(0,Y+7,12,16,19,15,on(crack(mt(2.9),17),'n',fc,dict(S=I2[1],D=I2[0],W=lit(LAV[3]),O=lit(LAV[2]),K=lit(LAV[1])))); m.b(0,Y+10,20.6,4.4,9.6,4,mt(2.4)); m.b(0,Y+22.4,19.8,16.6,2.4,2,mt(3)); m.b(0,Y+7,12.4,17,3,15.6,metal(I2,2.6))
            m.b(-5,Y+26,9,7,1.4,8,lambda f,x,y,w,h: cl(MOS,2.4+nz(.5)))
        # 팔: 위팔, 아래팔, 손가락 있는 주먹
        for s in(-1,1):
            if act: a,z_,e=((-82,2,-8) if s<0 else (46,20,-60))
            else: a,z_,e=((-10,-9,-22) if s<0 else (12,9,-30))
            with m.j((s*21,H+25,0),x=a,z=s*abs(z_)):
                m.b(s*22,H+17,0,15,14,16,crack(mt(2.8,True),s+21)); m.b(s*22,H+29,0,12,3,13,mt(3.4)); m.b(s*22,H+5,0,10,13,10,metal(I2,2.6))
                with m.j((s*22,H+6,0),x=e):
                    m.b(s*22,H+3,0,11.4,5,11.4,plain(LEA,2)); m.b(s*22,H-13,0,13.6,17,13.6,crack(mt(2.6),s+31,2)); m.b(s*22,H-12,0,15,4,15,metal(CU if s<0 else I2,2.6,True))
                    m.b(s*22,H-22,0,13,10,12,metal(I2,2.8))
                    for t in range(4): m.b(s*22-4.6+t*3.1,H-24,3.6,2.8,6,6,mt(2.6)); 
                    m.b(s*22-s*7,H-20,2,3,6,5,mt(2.4))
                    if s>0: vine(22,H+2,7.4,4)

def snow_golem(m,act=0):
    """수호 눈골렘: 몸을 뒤로 젖히고 눈덩이를 던지는 장난꾸러기"""
    PK=ramp('7a3408 ae5510 dd7c1c f49e36 ffc266'); TW=ramp('2a180e 46291a 654028 85593a a57a54'); WL=ramp('1d3a66 2b5894 407cbc 6ea6dc b0d4f4')
    sn=lambda b=3.2: plain(SNW,b,.35,.4)
    # 아래 눈덩이: 모서리를 덜어낸 울퉁불퉁한 덩어리
    m.b(0,1,0,22,16,22,sn(3)); m.b(0,3,0,25,11,19,sn(3)); m.b(0,3,0,19,11,25,sn(3)); m.b(0,0,0,24,3,23,sn(2.4))
    for x,z,w in((13,8,6),(-12,10,5),(-14,-3,4),(8,14,4)): m.b(x,0,z,w,w*.5,w,sn(3))
    lean=-6 if not act else -15
    with m.j((0,15,0),x=lean,z=4 if not act else -9,y=0 if not act else 16):
        m.b(0,15,0,18,13,18,sn(3.2)); m.b(0,17,0,20,9,15,sn(3.2)); m.b(0,17,0,15,9,20,sn(3.2))
        for y in(18.4,22.6): m.b(-.4,y,10,2.4,2.4,1.2,plain(ST,1))
        # 목도리: 끝자락이 바람에 날림
        kn=lambda f,x,y,w,h: cl(RD if (x//3)%3 else CRM,2.4+(y%2)*.7+SH[f]*.6)
        m.b(0,26.4,0,18,4.4,18,kn); m.b(6,25.4,9.4,5,5,2,kn)
        with m.j((8,28,-6),y=-60,x=0,z=0):
            with m.j((8,28,-6),z=-8): m.b(15,25.6,-6,13,5,1.6,kn)
            with m.j((20,28,-6),z=16): m.b(26,27.4,-6,11,4.8,1.4,lambda f,x,y,w,h: None if f in'ns' and x==(w-1 if f=='n' else 0) and y%2 else kn(f,x,y,w,h))
        # 호박 머리: 갸웃하며 웃음
        with m.j((0,30,0),z=-9 if not act else 8,y=-14 if not act else -10,x=5 if not act else 12):
            fc='''
......................
......................
......................
...KKK.........KKKK...
..KK!KK.......KK!KKK..
..K!@!KK.....KK!@!!K..
..KK!!KK.....KKK!!KK..
...KKKK.......KKKKK...
......................
..........KK..........
.KK......KKKK......KK.
.K!K..............K!K.
..K!KK..KK..KK..KK!K..
..KK!!KK!!KK!!KK!!KK..
...KK!!!@@!!@@!!!KK...
....KKK!!KK!!KK!KK....
......KKKKKKKKKK......
......................'''
            rib=lambda f,x,y,w,h: cl(PK,2.8+SH[f]*.8-(x%5==4)*1.3+(x%5==1)*.6-(y>h-3)*.8+nz(.15)*.5)
            m.b(0,30,0,22,18,20,on(rib,'n',fc,{'K':(58,22,10),'!':lit(LAMP[1]),'@':lit(LAMP[2])})); m.b(0,31,0,23,15,18,lambda f,x,y,w,h: rib(f,x,y,w,h),'ew'); m.b(0,48,0,17,1.4,15,rib)
            # 삐뚤어진 털모자
            with m.j((4,47,0),z=-13,x=-5):
                rw=lambda f,x,y,w,h: cl(CRM if (y//2)%3==1 else WL,2.6+(x%2)*.7+SH[f]*.6)
                m.b(2,47,-1,18,4,17,lambda f,x,y,w,h: cl(CRM,2.4+(x%2)*1.2+SH[f]*.5)); m.b(2.4,51,-1,15,5,14,rw)
                with m.j((4,56,-1),z=-24): m.b(4,55,-1,10,5,9.4,rw); m.b(6,59.6,-1,5,4,5,rw); m.b(7,62.6,-1,5.4,5,5.4,fur(CRM,3,0))
        # 나뭇가지 팔 (마디와 손가락)
        def twig(s,a,z_,e,ball):
            with m.j((s*9,24,0),x=a,z=s*z_):
                m.b(s*9,13,0,2.8,12,2.8,wood(TW,2.4))
                with m.j((s*9,15,0),z=s*30): m.b(s*9,10,0,1.4,5,1.4,wood(TW,2))
                with m.j((s*9,13,0),x=e,z=s*10):
                    m.b(s*9,2,0,2.4,12,2.4,wood(TW,2.8)); m.b(s*9,3.4,0,3.6,1.6,3.6,wood(TW,1.8))
                    for t in(-32,0,34):
                        with m.j((s*9,2.6,0),z=t): m.b(s*9,-2.6,0,1.3,5.4,1.3,wood(TW,3))
                    if ball: m.b(s*9,-9,0,9,9,9,sn(3.4)); m.b(s*9,-8,0,10.4,7,7,sn(3.2)); m.b(s*9,-8,0,7,7,10.4,sn(3.2))
        if act: twig(-1,-150,46,-30,1); twig(1,-62,34,-16,0)
        else: twig(-1,-40,38,-74,1); twig(1,8,56,-12,0)
MOBS=dict(shopkeeper=shopkeeper,shop_block=shop_block,bee=bee,maggot=maggot,iron_golem=iron_golem,snow_golem=snow_golem)
