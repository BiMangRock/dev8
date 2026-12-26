from world import *; from check import *
B=32
def bits(m,c,n,sp,rp,sd,g=0):
    q=random.Random(sd)
    for _ in range(n):
        p=[c[i]+q.gauss(0,sp) for i in range(3)]; k=q.choice([1.4,2,2.8])
        with m.j(p,x=q.uniform(0,90),y=q.uniform(0,90)): m.b(p[0],max(1,p[1]),p[2],k,k,k,(glow if g else plain)(rp,q.uniform(1,3)))
D={'w':village().dump(2048)}
for k,f in MOBS.items():
    for a in((0,) if k=='shop_block' else (0,1)): m=Model(); f(m,*([a] if k!='shop_block' else [])); D[k+str(a)]=m.dump()
fx=Model(); 
# 날아가는 눈덩이와 눈가루, 주먹에 튀는 조각
for i in range(5): pass
sb=(3.7*B,1.5*B,7.2*B); fx.b(sb[0],sb[1],sb[2],9,9,9,plain(SNW,3))
for i in range(1,8): bits(fx,(sb[0]+i*7,sb[1]+5+i*1.6,sb[2]-i*3.2),4,1.6+i*.3,SNW,i)
hit=(-1.0*B,1.6*B,6.0*B); bits(fx,hit,30,10,ramp('62783a a8b26a cdd092 b04c64 ebeabf'),3); bits(fx,hit,14,12,LAV,9,1)
D['fx']=fx.dump(256)
def M(d,x,z,yaw=0,y=0,k=1): return dict(d=d,p=[x*B,y*B,z*B],yaw=yaw,k=k)
def P(p,a,f): return dict(pos=[q*B for q in p],at=[q*B for q in a],fov=f)
L=[[a*B,b*B,c*B] for a,b,c in LAMPS]
W_=dict(w=1920,h=1080,fog=['#f6cda2',18*B,46*B],size=17*B,sun=[-420,430,520],sc='#ffe0b0',si=.78,hs='#e6ddf5',hg='#a88468',hi=.62,lamps=L)
st=[M('w',0,0),M('shop_block0',1.15,3.2,8),M('shopkeeper0',-.45,3.35,14),M('iron_golem0',-3.7,1.5,34),M('snow_golem0',3.7,2.0,-26)]
mk=st+[M('bee0',-1.75,2.6,38,1.95,.8),M('bee1',2.1,3.9,-38,1.25,.8),M('bee0',.55,1.0,10,2.35,.8)]
bt=[M('w',0,0),M('fx',0,0),M('iron_golem1',-2.7,4.4,72),M('maggot1',-.75,6.1,70,1.4,.75),M('maggot1',.7,7.6,-60,0,.75),M('maggot0',2.3,8.7,-140,0,.75),M('maggot1',-.4,9.0,-172,0,.75),M('maggot1',-3.3,8.2,120,0,.75),M('snow_golem1',6.3,5.6,-62),M('bee1',1.75,6.6,-42,.75,.8),M('bee1',1.0,4.2,30,1.75,.8),M('bee0',-.3,2.6,25,2.75,.8),M('shopkeeper1',3.2,1.9,-6),M('shop_block0',4.7,1.5,-10)]
S=[dict(name='s_market',models=mk,cam=P((.7,1.75,8.9),(.1,1.32,2.2),44),**W_),
   dict(name='s_battle',models=bt,cam=P((1.7,2.7,13.4),(1.6,1.15,4.5),43),**W_)]
Q=dict(W_,w=1200,h=1000)
def close(n,ms,p,a,f=34): S.append(dict(name=n,models=ms,cam=P(p,a,f),**Q))
close('p_shopkeeper',st,(-1.6,1.75,6.6),(-.42,1.12,3.35),40)
close('p_shop_block',st,(2.6,1.75,5.6),(1.15,.45,3.2),31)
close('p_bee',[M('w',0,0),M('bee0',.2,4,14,1.1)],(-1.6,2.2,6.4),(.15,1.62,3.85),27)
close('p_maggot',[M('w',0,0),M('maggot1',.6,4,-20),M('maggot0',2.2,2.6,-50)],(-1.0,.95,6.1),(.72,.3,3.9),22)
close('p_iron_golem',st,(-1.6,1.3,6.6),(-3.6,1.42,1.5),36)
close('p_snow_golem',bt[:1]+[M('snow_golem1',3.7,2.4,-26)],(1.8,1.3,6.4),(3.6,1.05,2.4),35)
dump(D,'scene.js')
def finish(n):
    f=Image.open(f'out/{n}.png'); w,h=f.size; y=np.linspace(0,1,h)[:,None,None]; g=A([[150,176,222]])*(1-y)+A([[255,205,150]])*y; bg=np.repeat(g,w,1).astype(np.uint8); sky=Image.fromarray(bg)
    q=random.Random(3); c=Image.new('L',(w//40+1,h//24+1)); px=c.load()
    for _ in range(9):
        a,b,l=q.randrange(c.width),q.randrange(c.height*2//3),q.randrange(3,8)
        for i in range(l): px[min(c.width-1,a+i),b]=120; (0<i<l-1) and b and px.__setitem__((min(c.width-1,a+i),b-1),120)
    sky.paste((255,240,225),(0,0),c.resize((c.width*40,c.height*24),0).crop((0,0,w,h))); sky.paste(f,(0,0),f); sky.convert('RGBA').save(f'out/{n}.png'); bloom(n,14,.85).convert('RGB').save(f'out/{n}_f.png')
if __name__=='__main__':
    only=sys.argv[1:] ; S=[s for s in S if not only or s['name'] in only]; run(S,'scene.js')
    for s in S: finish(s['name'])
