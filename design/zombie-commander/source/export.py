"""python3 export.py : 좀비 커맨더의 bbmodel, 텍스처, 발광 텍스처를 out/에 만든다.
우리 좌표(+z 정면)를 y축으로 180도 돌려 Blockbench 좌표(정면 -Z)로 옮기고, 게임 크기(16칸 = 1블록)로 0.5배 한다."""
import base64,io,json,os,uuid
import numpy as np
from PIL import Image
from kit import euler
from motion import make,mat,ANIMS,SWAY
SC=.5; FN=dict(n='north',s='south',e='west',w='east',u='up',d='down')
P=lambda p:[round(-p[0]*SC,4)+0.,round(p[1]*SC,4)+0.,round(-p[2]*SC,4)+0.]
Rr=lambda r:[round(-r[0],3)+0.,round(r[1],3)+0.,round(-r[2],3)+0.]
def pack(faces):
    """같은 그림은 한 번만 넣고, 큰 것부터 줄 맞춰 채운다. 구멍 난 그림은 둘레를 한 칸 비워 옆 그림이 새지 않게 한다"""
    U={}
    for f in faces:
        tx,al,gl=f; a=np.dstack([np.where(al[...,None],tx,0),al*255,gl*255]).astype(np.uint8); U.setdefault((a.shape,a.tobytes()),a)
    items=sorted(U.items(),key=lambda q:(-q[1].shape[0],-q[1].shape[1],q[0][1]))
    for w,h in((128,128),(256,128),(256,256),(512,256),(512,512)):
        A=np.zeros((h,w,5),np.uint8); occ=np.zeros((h,w),bool); at={}; ok=True
        for k,a in items:
            g=0 if (a[...,3]>0).all() else 1; n,m=a.shape[0]+2*g,a.shape[1]+2*g; I=np.pad(occ.astype(np.int32).cumsum(0).cumsum(1),((1,0),(1,0)))
            fr=(I[n:,m:]-I[:-n,m:]-I[n:,:-m]+I[:-n,:-m])==0; y,x=np.unravel_index(fr.argmax(),fr.shape)
            if not fr[y,x]: ok=False; break
            occ[y:y+n,x:x+m]=True; x,y=x+g,y+g; A[y:y+a.shape[0],x:x+a.shape[1]]=a; at[k]=(int(x),int(y))
        if ok: return A,at
    raise SystemExit('텍스처가 넘친다')
def thin(T,V,tol):
    """곧은 구간의 키를 솎는다"""
    keep={0,len(T)-1}; st=[(0,len(T)-1)]
    while st:
        a,b=st.pop()
        if b-a<2: continue
        q=((T[a+1:b]-T[a])/(T[b]-T[a]))[:,None]; e=np.abs(V[a+1:b]-(V[a]*(1-q)+V[b]*q)).max(1); i=int(e.argmax())
        if e[i]>tol: i+=a+1; keep.add(i); st+=[(a,i),(i,b)]
    return sorted(keep)
def b64(im): b=io.BytesIO(); im.save(b,'PNG'); return 'data:image/png;base64,'+base64.b64encode(b.getvalue()).decode()
def build(key,out='out'):
    r=make(key); B=r.B; uid=lambda s:str(uuid.uuid5(uuid.NAMESPACE_URL,key+'/'+s))
    kids=[[] for _ in B]; own=[[] for _ in B]
    for i,b in enumerate(B):
        if b['parent'] is not None: kids[b['parent']].append(i)
    for j,c in enumerate(r.m.cubes): own[c['bone']].append(j)
    # 움직이지 않는 조각은 뼈로 남기지 않고, 가장 가까운 움직이는 뼈에 기울인 상자로 붙인다
    live=lambda b:b['joint'] or b['tag'] in SWAY
    need=[False]*len(B)
    for i in reversed(range(len(B))): need[i]=live(B[i]) or any(need[k] for k in kids[i])
    gone={i for i in range(len(B)) if not need[i]}; home={}
    for i in range(len(B)):
        if i not in gone: continue
        M,o,k=np.eye(3),np.zeros(3),i
        while k in gone: q=mat(B[k]['rot']); pv=np.array(B[k]['pivot']); M,o=q@M,q@(o-pv)+pv; k=B[k]['parent']
        for j in own[i]:
            c=r.m.cubes[j]; mid=(np.array(c['lo'])+c['hi'])/2; h=(np.array(c['hi'])-c['lo'])/2; p=M@mid+o; home[j]=(k,p-h,p+h,p,euler(M))
        own[k]+=own[i]; own[i]=[]
    A,at=pack([f for c in r.m.cubes for f in c['faces'].values()]); H,W_=A.shape[:2]
    col=Image.fromarray(A[...,:4],'RGBA'); g=A[...,:4].copy(); g[A[...,4]==0]=0; glow=Image.fromarray(g,'RGBA'); el=[]
    for j,c in enumerate(r.m.cubes):
        bi,lo_,hi_,pv,rt=home.get(j,(c['bone'],c['lo'],c['hi'],B[c['bone']]['pivot'],None)); a,b=P(lo_),P(hi_); lo=[min(q) for q in zip(a,b)]; hi=[max(q) for q in zip(a,b)]; bn=B[bi]; F={}
        for f,n in FN.items():
            if f not in c['faces']: F[n]={'uv':[0,0,0,0],'texture':None}; continue
            tx,al,gl=c['faces'][f]; q=np.dstack([np.where(al[...,None],tx,0),al*255,gl*255]).astype(np.uint8); x,y=at[(q.shape,q.tobytes())]; h,w=q.shape[:2]
            F[n]={'uv':[x+w,y+h,x,y] if f in'ud' else [x,y,x+w,y+h],'texture':0}
        el.append({'name':bn['name'] if bn['joint'] else bn['tag'].strip('_'),'box_uv':False,'rescale':False,'locked':False,'from':lo,'to':hi,'autouv':0,'color':0,'origin':P(pv),**({'rotation':Rr(rt)} if rt else {}),'faces':F,'type':'cube','uuid':uid(f'cube/{j}')})
    def cubes(i): return [uid(f'cube/{j}') for j in own[i]]
    def node(i): b=B[i]; return {'name':b['name'],'origin':P(b['pivot']),'rotation':Rr(b['rot']),'color':0,'uuid':uid('bone/'+b['name']),'export':True,'mirror_uv':False,'isOpen':b['joint'],'locked':False,'visibility':True,'autouv':0,'children':cubes(i)+[node(k) for k in kids[i] if k not in gone]}
    anims=[];nk=0
    for an,(fn,L,loop,cyc) in ANIMS[key].items():
        k=r.bake(an); T=np.arange(len(k['frames']))/k['fps']; ad={}
        for i,b in enumerate(B):
            if i in gone: continue
            ks=[]
            for ci,(ch,sg,tol,zero) in enumerate((('rotation',(1,-1,-1),.35 if r.fps==20 else .25,0),('position',(1,1,-1),.03,0),('scale',(1,1,1),.01,1))):
                V=np.array([f[i][ci] for f in k['frames']],float)
                if np.abs(V-zero).max()<1e-3: continue
                # 4.10 형식은 X, Y 회전과 X 위치의 부호를 뒤집어 적는다. 좌표 변환과 합치면 아래 부호가 된다
                V=V*sg*(SC if ch=='position' else 1)
                for n in thin(T,V,tol*((3.5 if r.fps==20 else 6) if b['tag'] in SWAY else 1)): nk+=1; ks.append({'channel':ch,'data_points':[dict(zip('xyz',(str(round(float(q),3)+0.) for q in V[n])))],'uuid':uid(f'key/{an}/{i}/{ch}/{n}'),'time':round(float(T[n]),3),'color':-1,'interpolation':'linear'})
            if ks: ad[uid('bone/'+b['name'])]={'name':b['name'],'type':'bone','keyframes':ks}
        anims.append({'uuid':uid('anim/'+an),'name':an,'loop':'loop' if loop else 'once','override':False,'length':L,'snapping':r.fps,'selected':False,'anim_time_update':'','blend_weight':'','start_delay':'','loop_delay':'','animators':ad})
    tex=lambda n,im,i:{'path':'','name':n+'.png','folder':'','namespace':'','id':str(i),'width':W_,'height':H,'uv_width':W_,'uv_height':H,'particle':False,'render_mode':'default','render_sides':'auto','visible':True,'internal':True,'saved':False,'uuid':uid('tex/'+n),'source':b64(im)}
    os.makedirs(out,exist_ok=True); col.save(f'{out}/{key}.png'); glow.save(f'{out}/{key}_glow.png')
    json.dump({'meta':{'format_version':'4.10','model_format':'bedrock','box_uv':False},'name':key,'model_identifier':key,'visible_box':[6,6,2],'variable_placeholders':'','resolution':{'width':W_,'height':H},'elements':el,'outliner':[node(i) for i,b in enumerate(B) if b['parent'] is None],'textures':[tex(key,col,0),tex(key+'_glow',glow,1)],'animations':anims},open(f'{out}/{key}.bbmodel','w'),ensure_ascii=False,separators=(',',':'))
    print(key,'뼈',len(B)-len(gone),'상자',len(el),'텍스처',(W_,H),'키',nk,os.path.getsize(f'{out}/{key}.bbmodel')//1024,'KB')
if __name__=='__main__':
    for k in ANIMS: build(k)
