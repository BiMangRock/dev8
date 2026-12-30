"""좀비 커맨더의 동작"""
from rig import *
def on(t,*at): return any(a<=t<=b for a,b in at)
def fall(t,a,b): return min(1,max(0,(t-a)/(b-a)))**2
def legs(a,amp,bend,z=3):
    """a=0에서 오른발이 지나간다. 앞으로 가져올 때 무릎이 굽는다"""
    o={}
    for sd,q in(('r',0),('l',math.pi)):
        w=a+q; h=-amp*sin(w); k=6+bend*max(0,cos(w))**1.4; o[sd+'l']=(h-2,0,z); o[sd+'s']=(k,0,0); o[sd+'t']=(-(h-2+k)*.75+max(0,-sin(w))*18*max(0,cos(w+.9)),0,0)
    return o
OM=dict(f=70,b=40,h=25,ra=35,la=35,rf=28,lf=28,rh=21,lh=21,rl=35,ll=35,rs=29,ls=29,rt=23,lt=23,w=27,wa=25,wb=21,wc=18,brow=40,j=46,glasses=30,cap=24)
OZ=dict(f=.92,glasses=.4,cap=.4); OZ['P:f']=.92
def alive(fn,L,back=True,lead=.032):
    """몸통이 먼저 가고 팔, 손, 날개 끝이 차례로 따라오며 살짝 지나쳤다 돌아온다. 관절마다 용수철로 자세를 쫓는다"""
    H=240; n=round(L*H)+1; base=fn(0); ks=[k for k in base if k in OM or k=='P:f']; X={k:np.atleast_1d(np.array(base[k],float)).copy() for k in ks}; U={k:np.zeros_like(X[k]) for k in ks}; R={k:[] for k in ks}
    for i in range(n):
        t=i/H; p=fn(min(L,t+lead*min(1,t/.1)))
        for k in ks:
            R[k].append(X[k].copy()); o=OM.get(k,46); z=OZ.get(k,.6); U[k]+=(o*o*(np.atleast_1d(np.array(p[k],float))-X[k])-2*z*o*U[k])/H; X[k]=X[k]+U[k]/H
    R={k:np.array(v) for k,v in R.items()}
    def at(t):
        p=fn(t); i=min(n-1,round(t*H)); w=ramp(t,L-.3,L) if back else 0
        for k in ks: p[k]=R[k][i]*(1-w)+np.atleast_1d(np.array(p[k],float))*w
        return p
    return at
_live={}
def live(name,fn,L,back=True):
    if name not in _live: _live[name]=alive(fn,L,back)
    return _live[name]
def blink(t,*at):
    """눈 깜박임: 반쯤, 감기, 반쯤. 0.2초"""
    for a in at:
        if a-.01<=t<a+.19: return 'half' if t<a+.04 or t>=a+.14 else 'blink'
# ------------------------------------------------------------ 좀비 커맨더
GP=3.2
C0=dict(f=(0,0,0),b=(-3,-8,0),h=(1,8,0),j=(0,0,0),brow=5,glasses=(0,0,0),cap=(0,0,0),ra=(10,10,30),rf=(-62,-46,0),rh=(0,0,0),la=(-42,30,30),lf=(-62,20,0),lh=(0,0,0),rl=(-6,0,4),rs=(4,0,0),rt=(4,0,0),ll=(3,0,6),ls=(5,0,0),lt=(-6,0,0),pet=(0,14,0),plant=1,wind=1,drag=0,gust=1,**{'P:f':(0,0,0),'P:glasses':(0,0,0),'P:cap':(0,0,0),'P:pet':(0,0,0),'D:flag':(0,0,0)})
def cface(p,eye='open',look=(0,0),grit=False,up=(0,0)):
    """커맨더 표정. eye: open half blink pain, look: 눈동자가 보는 쪽, grit: 이 악물기, up: 오른쪽과 왼쪽 눈썹 올리기"""
    p['P:pain']=(0,0,GP if eye=='pain' else 0); p['P:grit']=(0,-3.1,3.12) if grit else (0,0,0)
    if grit: p['j']=np.array(p['j'],float)*.25
    for i,sd in enumerate(('right','left')):
        p[f'P:{sd}_blink']=(0,0,3.17 if eye=='blink' else 0); p[f'P:{sd}_half']=(0,0,3.14 if eye=='half' else 0); p[f'P:{sd}_iris']=(.5*look[0],.3*look[1],0); p[f'P:{sd}_brow']=(0,up[i],0)
    return p
_ci=seq((0,{**{k:(0,0,0) for k in('b','h','j','rh','glasses','P:glasses','pet','ra','rf')},'g':0}),
    (.55,dict(h=(2,2,0))),(.95,dict(h=(1,-24,2),b=(0,-3,0),pet=(0,-16,0))),(1.55,dict(h=(2,-26,3),b=(0,-3,0))),
    (2.0,dict(h=(7,12,-2),b=(1,3,0),pet=(0,14,0))),(2.12,{'P:glasses':(0,-3.2,.55),'glasses':(9,0,0)}),(2.3,dict(h=(9,14,-2),j=(3,0,0))),(3.0,dict(h=(8,-6,2),b=(1,0,0),pet=(0,-10,0))),(3.3,dict(h=(8,-7,2),g=0)),
    (3.72,dict(h=(4,-3,-1),g=1,b=(0,2,0),rh=(-10,0,0))),(3.8,{'P:glasses':(0,-3.0,.5)}),(3.96,{'h':(-5,-3,-4),'P:glasses':(0,.25,0),'glasses':(-4,0,0),'j':(0,0,0),'pet':(-14,4,0)}),(4.1,{'P:glasses':(0,0,0),'glasses':(0,0,0)}),(4.45,dict(h=(-3,0,-3),g=1,pet=(0,4,0))),
    (4.95,dict(g=0,rh=(6,0,0),h=(3,3,0))),(5.35,dict(h=(-1,1,0),rh=(0,0,0),b=(0,0,0))),(6,{k:(0,0,0) for k in('h','pet')}))
def c_idle(t,L):
    """6초: 둘러보고, 흘러내린 색안경 너머로 노려보다가 손가락으로 밀어 올린다"""
    a=TAU*t/3; q=_ci(t); g=float(np.ravel(q['g'])[0]); p=dict(C0)
    for k in('ra','rf'): p[k]=np.array(C0[k],float)*(1-g)+np.array(dict(ra=(-79,-5,10),rf=(-104,-5,0))[k])*g
    s=sin(a/2); p=add(p,h=q['h'],b=q['b'],glasses=q['glasses'],rh=q['rh'],j=q['j'],pet=q['pet'],P__glasses=q['P:glasses'])
    p=add(p,b=(1.5*sin(a),0,1.1*s),h=(-.9*sin(a-.5)+.9*sin(-.5),0,-1.1*s),la=(1.4*sin(a-.3)-1.4*sin(-.3),0,1.2*sin(a-.3)),ra=(1.2*sin(a-.5)-1.2*sin(-.5),0,1.6*sin(a-.4)),rf=(2*sin(a-.9)-2*sin(-.9),0,0),j=(1+1*sin(a),0,0),rl=(0,0,-1.1*s),ll=(0,0,1.1*s)); p['P:f']=(-.9*s,0,0)
    p['pet']=np.array(p['pet'])+(5*sin(a),7*sin(2*a),0); pk=ramp(t,2.05,2.2)*(1-ramp(t,3.8,3.95)); lo=ramp(t,2.55,2.65)-2*ramp(t,3.0,3.1)+ramp(t,3.5,3.6)
    p['brow']=5+5*pk; return cface(p,blink(t,.5,1.5,2.5,2.98,3.55,5.0) or 'open',(lo,.2*pk),4.02<=t<=4.75,(.1*pk,.75*ramp(t,2.6,2.75)*(1-ramp(t,3.6,3.8))+.3*ramp(t,4,4.1)*(1-ramp(t,4.7,4.9))))
CI=c_idle(0,6); CI['la']=np.array(CI['la'],float)
def c_walk(t,L):
    """행진: 디딘 발로 무게를 옮기고, 허리와 어깨가 엇갈려 돌고, 팔꿈치와 손이 늦게 따라온다"""
    a=TAU*t/L; c=sin(a); d=sin(a-.5); p={**C0,**legs(a,27,48)}; dip=cos(2*a-.5)
    p=add(p,b=(8+2*dip,-2+8*c,-2.4*cos(a)),h=(-6-1.8*cos(2*a-1.1),-6-7*c,2*cos(a-.35)),la=(-6-5*d,0,0),lf=(-8+5*sin(a-.9),0,0),j=(1.5+1.5*cos(2*a-1.4),0,0)); p['P:f']=(1.5*cos(a),0,.7*sin(2*a)); p['f']=(0,-3*c,0)
    p['ra']=(28*sin(a-.25)-5,0,12+2*cos(2*a)); p['rf']=(-30+16*sin(a-.9),0,0); p['rh']=(10*sin(a-1.5),0,0)
    p['D:flag']=(9-5*d,0,3.5*cos(a-.3)); p['plant']=.3; p['drag']=.6; p['gust']=1.4; p['wind']=1.4; p['P:cap']=(0,.5*max(0,cos(2*a-.9)),0); p['cap']=(1.5*cos(2*a-1.5),0,0); p['pet']=(10*sin(2*a),14,7*sin(a-.6)); p['brow']=11
    return cface(p,'open',(0,0),False)
_cb=seq((0,CI),(.2,dict(b=(12,-4,0),h=(4,6,0),rl=(-14,0,4),rs=(26,0,0),rt=(-12,0,0),ll=(-4,0,6),ls=(26,0,0),lt=(-22,0,0),la=(-30,20,24),lf=(-70,10,0),plant=.6)),
    (.5,dict(b=(-12,-10,0),h=(-8,8,0),j=(22,0,0),rl=(-4,0,5),rs=(2,0,0),rt=(2,0,0),ll=(6,0,8),ls=(2,0,0),lt=(-8,0,0),la=(-138,16,18),lf=(-24,0,0),ra=(-10,0,34),rf=(-60,0,0),plant=0,wind=2.2,**{'D:flag':(-6,0,18)})),
    (.72,{'D:flag':(-4,0,-22),'b':(-8,-14,4)}),(.94,{'D:flag':(-10,0,10),'b':(-14,-10,-2),'la':(-146,16,16)}),
    (1.08,dict(b=(20,-10,0),h=(-8,10,0),j=(30,0,0),la=(-52,28,30),lf=(-50,14,0),rl=(-34,0,6),rs=(42,0,0),rt=(-8,0,0),ll=(18,0,8),ls=(30,0,0),lt=(-46,0,0),ra=(-30,0,40),rf=(-90,0,0),plant=1,wind=2.6,**{'D:flag':(0,0,0),'P:cap':(0,1.6,0)})),
    (1.26,dict(b=(12,22,0),h=(-8,-20,0),ra=(-92,4,8),rf=(-6,0,0),rh=(-6,0,0),**{'P:cap':(0,0,0)})),(1.62,dict(j=(18,0,0),b=(10,22,0),wind=1.4)),(2,CI))
def cact(p,t,strain=(),shout=(),brow=12):
    """힘줄 때 이를 악물고, 외칠 때 눈썹을 올린다"""
    g=on(t,*strain); u=max([ramp(t,a,a+.1)*(1-ramp(t,b-.15,b)) for a,b in shout] or [0]); k=max([ramp(t,a-.12,a)*(1-ramp(t,b,b+.25)) for a,b in(*strain,*shout)] or [0]); p['brow']=5+(brow-5)*k; return cface(p,'open',(0,0),g,(.5*u,.5*u))
def c_buff(t,L): p=cact(live('buff',_cb,L)(t),t,((.18,1.06),),((1.08,1.7),),15); p['gust']=1+1.6*ramp(t,1,1.12)*(1-ramp(t,1.3,1.9)); p['pet']=np.array(p['pet'])+(0,0,12*sin(t*12)*sin(math.pi*t/L)); return p
_ca=seq((0,CI),(.3,dict(b=(-8,-34,0),h=(4,30,0),ra=(46,0,34),rf=(-52,0,0),rh=(-30,0,0),rl=(8,0,5),rs=(16,0,0),rt=(-24,0,0),ll=(-12,0,7),ls=(10,0,0),lt=(2,0,0),j=(4,0,0),la=(-14,20,58),lf=(-40,10,0))),(.38,dict(ra=(50,0,34),b=(-9,-36,0))),
    (.54,dict(b=(18,26,0),h=(-10,-24,0),j=(28,0,0),ra=(-98,-6,4),rf=(-4,0,0),rh=(24,0,0),rl=(-32,0,5),rs=(34,0,0),rt=(-2,0,0),ll=(22,0,7),ls=(12,0,0),lt=(-32,0,0))),(.8,dict(b=(13,22,0),rh=(-4,0,0),ra=(-90,-2,6))),(1.05,dict(ra=(-98,-2,6),j=(10,0,0))),(1.2,dict(ra=(-88,-2,6),j=(24,0,0))),(1.4,dict(j=(12,0,0))),(2,CI))
def c_attack(t,L): p=cact(live('attack',_ca,L)(t),t,((.14,.47),(1.36,1.62)),((.5,1.3),),14); p['gust']=1+1.2*ramp(t,.4,.55)*(1-ramp(t,.9,1.6)); p['wind']=1+.6*sin(math.pi*t/L); return p
_cu=seq((0,CI),(.35,dict(b=(30,0,0),h=(10,6,0),rl=(-52,0,8),rs=(82,0,0),rt=(-30,0,0),ll=(-40,0,10),ls=(80,0,0),lt=(-40,0,0),ra=(20,0,50),rf=(-60,0,0),la=(-34,26,30),lf=(-74,14,0),plant=.7,**{'P:cap':(0,-.3,0)})),(.55,dict(b=(32,0,0))),
    (.9,dict(b=(-20,-6,0),h=(-14,6,0),j=(30,0,0),rl=(-30,0,10),rs=(70,0,0),rt=(20,0,0),ll=(20,0,10),ls=(60,0,0),lt=(20,0,0),ra=(-150,0,30),rf=(-20,0,0),la=(-150,10,22),lf=(-16,0,0),lift=17,plant=0,wind=2.4,drag=0,**{'D:flag':(-10,0,8),'P:cap':(0,2.6,0)})),(1.0,dict(lift=18)),
    (1.18,dict(b=(34,0,0),h=(-18,6,0),j=(34,0,0),rl=(-56,0,12),rs=(76,0,0),rt=(-20,0,0),ll=(14,0,12),ls=(66,0,0),lt=(-60,0,0),ra=(-40,0,70),rf=(-14,0,0),la=(-60,26,30),lf=(-34,10,0),lift=0,plant=1,wind=3,**{'D:flag':(0,0,0),'P:cap':(0,0,0)})),(1.4,dict(b=(28,0,0))),
    (1.85,dict(b=(-4,-8,0),h=(-10,8,0),j=(34,0,0),rl=(-14,0,8),rs=(10,0,0),rt=(4,0,0),ll=(12,0,10),ls=(8,0,0),lt=(-20,0,0),ra=(-120,0,56),rf=(-26,0,0),la=(-46,30,30),lf=(-58,20,0),wind=2.2)),(2.3,dict(j=(26,0,0),b=(-8,-8,0))),(3,CI))
def c_ult(t,L): p=cact(live('ult',_cu,L)(t),t,((.16,.66),(1.02,1.5)),((.72,1.0),(1.6,2.4)),16); p['gust']=1+2*ramp(t,.6,.9)*(1-ramp(t,1.6,2.7)); p['drag']=-1.1*ramp(t,.95,1.12)*(1-ramp(t,1.2,1.7)); s=ramp(t,1.5,1.8)*(1-ramp(t,2.2,2.6)); return add(p,h=(0,0,1.6*sin(t*42)*s))
_ch=seq((0,CI),(.1,dict(b=(-22,18,5),h=(-18,-18,-10),j=(26,0,0),ra=(34,0,46),rf=(-50,0,0),la=(-56,30,24),lf=(-40,20,0),rl=(-20,0,5),rs=(16,0,0),rt=(0,0,0),ll=(18,0,7),ls=(16,0,0),lt=(-24,0,0),glasses=(16,0,-6),cap=(-10,0,6),plant=.4,**{'P:f':(0,0,-5),'P:glasses':(0,-4.2,.9),'P:cap':(0,2.6,0),'P:pet':(0,3,0),'D:flag':(-8,0,-8)})),
    (.26,dict(b=(14,6,3),h=(-6,0,-6),j=(2,0,0),ra=(-46,-46,6),rf=(-96,-20,0),cap=(4,0,0),plant=1,**{'P:cap':(0,0,0),'P:pet':(0,0,0)})),(.42,dict(b=(12,2,2),h=(-8,2,-3),glasses=(14,0,-3),**{'P:glasses':(0,-3.8,.9)})),(.6,CI))
def c_hurt(t,L):
    p=add(live('churt',_ch,L)(t),h=(0,0,2*sin(t*40)*max(0,1-t/.4)*min(1,t*12))); p['brow']=5+9*ramp(t,.02,.1)*(1-ramp(t,.4,.58)); cface(p,'pain' if .03<=t<=.44 else blink(t-.1,.4) if t<.55 else 'open',grit=.03<=t<=.44); p['P:pain']=p['P:pain'] if .03<=t<=.44 else (0,0,0)
    p['gust']=1+1.4*sin(math.pi*t/L); p['wind']=1+sin(math.pi*t/L); return p
_cd=seq((0,CI),(.12,dict(b=(-26,20,6),h=(-22,-18,-10),j=(28,0,0),ra=(34,0,56),rf=(-40,0,0),rl=(-24,0,5),rs=(18,0,0),ll=(20,0,7),ls=(14,0,0),lt=(-24,0,0),glasses=(16,0,-6),cap=(-14,0,8),plant=.3,**{'P:f':(0,0,-5),'P:glasses':(0,-4.2,.9),'P:cap':(0,3,0),'D:flag':(-10,0,-8)})),
    (.45,dict(b=(20,-14,-6),h=(20,10,8),j=(6,0,0),ra=(-50,-40,6),rf=(-96,-20,0),rl=(16,0,8),rs=(24,0,0),rt=(-34,0,0),ll=(-20,0,8),ls=(30,0,0),lt=(-8,0,0),plant=1,la=(-64,24,20),lf=(-50,20,0),**{'P:f':(0,0,-8),'D:flag':(-7,0,8)})),
    (.8,dict(b=(26,10,6),h=(24,-8,-6),rl=(-16,0,8),rs=(44,0,0),rt=(-26,0,0),ll=(2,0,8),ls=(44,0,0),lt=(-44,0,0),**{'D:flag':(-5,0,-6)})),
    (1.2,dict(b=(12,0,4),h=(18,0,4),rl=(-8,0,7),rs=(100,0,0),rt=(34,0,0),ll=(-4,0,8),ls=(100,0,0),lt=(34,0,0),la=(-92,20,20),lf=(-34,10,0),ra=(-10,0,16),rf=(-30,0,0),**{'P:f':(0,0,-2),'D:flag':(-3,0,3)})),
    (1.45,dict(b=(16,0,4))),(1.9,dict(b=(-4,0,0),h=(-8,-4,0),j=(10,0,0),ra=(-109,0,4),rf=(-97,0,0),rh=(0,0,0))),(2.35,dict(b=(-6,0,0),h=(-10,-4,2),j=(14,0,0))),
    (2.5,dict(ra=(-60,10,60),rf=(-90,0,0),la=(-80,20,30),lf=(-20,0,0),b=(-10,0,0),h=(-16,0,4),f=(-8,0,0))),
    (2.92,dict(f=(-86,0,0),b=(2,0,0),h=(14,0,0),j=(24,0,0),rl=(-10,0,8),rs=(20,0,0),rt=(-10,0,0),ll=(-4,0,12),ls=(12,0,0),lt=(-6,0,0),ra=(-6,0,74),rf=(-14,0,0),la=(-14,0,84),lf=(-20,0,0),**{'P:f':(0,0,2)})),(3.06,dict(rl=(-26,0,8),ll=(-18,0,12),h=(4,0,0))),(3.25,dict(rl=(-3,0,8),rs=(5,0,0),ll=(-2,0,12),ls=(4,0,0),h=(8,14,0),j=(16,0,0),ra=(-2,0,76),rf=(-4,0,0),la=(0,0,86),lf=(-6,0,0))),(4,dict(h=(4,26,0),j=(8,0,0))))
_grip={}
def c_death(t,L):
    """안경과 모자가 벗겨지고, 깃대에 매달려 무릎을 꿇는다. 마지막 경례 뒤 뒤로 넘어가고 깃발이 옆으로 쓰러진다"""
    p=live('cdeath',_cd,L,False)(t); p['ground']='all'; v=ramp(t,1.75,1.95)*(1-ramp(t,2.42,2.55)); p['brow']=5+9*ramp(t,.02,.12)*(1-ramp(t,1.6,1.9))-9*ramp(t,3.2,3.6)
    cface(p,'open' if t<.03 else 'pain' if t<.62 or 2.45<t<3.12 else 'half' if t<.78 or 1.05<t<1.75 or 3.12<=t<3.5 else 'blink' if t<1.05 or t>=3.5 or 1.75<=t<1.83 else 'open' if t<1.75 else 'half',(0,.5*v),.03<t<.5 or 1.0<t<1.7 or 2.45<t<3.05,(.5*v,.5*v)); s=ramp(t,.7,1)*(1-ramp(t,1.5,1.7))+ramp(t,1.85,1.95)*(1-ramp(t,2.35,2.5)); p=add(p,b=(0,0,1.1*sin(t*40)*s),ra=(1.6*sin(t*46)*s,0,0),h=(0,0,1.4*sin(t*36)*s))
    p['G:glasses']=fall(t,.5,.86); p['T:glasses']=(1,3,24); p['E:glasses']=(0,-28,0); p['G:cap']=fall(t,.62,1.12); p['T:cap']=(-25,.4,-7); p['E:cap']=(0,34,0); p['W:cap']=np.array((-34,7,2))*ramp(t,.5,.9); p['free']=('glasses','cap','pet')
    a=88*fall(t,2.42,3.12); a-=5*sin(math.pi*min(1,max(0,(t-3.12)/.22)))
    if t>2.42:
        g,h=c_death.grip; r=math.radians(a); p['G:flag']=1; p['T:flag']=(g[0]+h*sin(r),h*cos(r)+1.2*sin(r),g[2]); p['E:flag']=(0,0,0); p['D:flag']=(0,-90*ramp(t,2.42,3),-a); p['plant']=0
    p['wind']=1-ramp(t,2.6,3.1); p['droop']=-3.0*ramp(t,2.8,3.2); p['gust']=1-.85*ramp(t,2.7,3.1); p['drag']=-.9*ramp(t,2.5,2.7)+.35*ramp(t,2.85,3)
    # 어깨의 구더기는 넘어질 때 뛰어내려 기어간다
    q=ramp(t,2.35,2.75); u=max(0,t-2.75); p['G:pet']=q; p['T:pet']=(20,1+22*q*(1-q)*2,-6+u*9); p['E:pet']=(0,10,0); p['gust']=p['gust'] if t<2.7 else .3; return p
c_death.grip=None
ANIMS=dict(zombie_commander=dict(idle=(c_idle,6.,1,3),walk=(c_walk,1.2,1,1),buff=(c_buff,2.,0,2),attack=(c_attack,2.,0,1),altimate=(c_ult,3.,0,3),hurt=(c_hurt,.6,0,1),death=(c_death,4.,0,2)))
def make(key):
    r=Rig(key); r.anims=ANIMS[key]; r.fps=30
    for f,n,t0 in((c_death,'flag',2.42),):     # 손을 놓는 순간의 자리에서 쓰러지기 시작한다
        if n in r.ix and f.grip is None:
            L=ANIMS[key]['death'][1]; f.grip=((0,0,0),0); W=None; q=r.bake('death')['world'][int(t0*r.fps)]; j=r.ix[n]; M,o=q[j]; pv=np.array(r.B[j]['pivot']); h=r.m.plant[1]; g=M@pv+o; f.grip=(g,g[1])
    return r
