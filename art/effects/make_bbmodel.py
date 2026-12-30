"""geo.json + animation.json + png -> Blockbench .bbmodel (Bedrock 형식)"""
import json,uuid,base64,os,sys
from PIL import Image; import io
A=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../..',os.environ.get('CVT_VERSION','1.18.2'),'src/main/resources/assets/changmin_villager_turret'); O=sys.argv[1]; os.makedirs(O,exist_ok=True)
for n in('shockwave','raged_shockwave'):
    uid=lambda s:str(uuid.uuid5(uuid.NAMESPACE_URL,f'changmin_villager_turret/{n}/{s}'))
    g=json.load(open(f'{A}/geo/{n}.geo.json'))['minecraft:geometry'][0]; an=json.load(open(f'{A}/animations/{n}.animation.json'))['animations']
    both=Image.alpha_composite(Image.open(f'{A}/textures/entity/{n}.png').convert('RGBA'),Image.open(f'{A}/textures/entity/{n}_glow.png').convert('RGBA')); bf=io.BytesIO(); both.save(bf,'PNG'); png=bf.getvalue();   # Blockbench에서는 바탕과 빛을 겹친 그림으로 보여 준다
    el=[]; kids={}
    R=lambda v:[round(q,4)+0 for q in v]
    for b in g['bones']:
        ids=[]
        for i,c in enumerate(b.get('cubes',[])):
            o,s=c['origin'],c['size']; fr=[-(o[0]+s[0]),o[1],o[2]]; p=c.get('pivot',[0,0,0]); r=c.get('rotation',[0,0,0]); F={}
            for f in('north','east','south','west','up','down'):
                q=c['uv'].get(f)
                if not q: F[f]={'uv':[0,0,0,0],'texture':None};continue
                (u,v),(w,h)=q['uv'],q['uv_size']; F[f]={'uv':[u+w,v+h,u,v] if f in('up','down') else [u,v,u+w,v+h],'texture':0}
            k=uid(f"cube/{b['name']}/{i}"); ids.append(k)
            el.append({'name':b['name'],'box_uv':False,'rescale':False,'locked':False,'render_order':'default','allow_mirror_modeling':True,'from':R(fr),'to':R([fr[j]+s[j] for j in range(3)]),'autouv':0,'color':0,'inflate':c.get('inflate',0),
              'rotation':R([-r[0],-r[1],r[2]]),'origin':R([-p[0],p[1],p[2]]),'faces':F,'type':'cube','uuid':k})
        kids[b['name']]=ids
    def node(b):
        p=b.get('pivot',[0,0,0])
        return {'name':b['name'],'origin':R([-p[0],p[1],p[2]]),'rotation':[0,0,0],'color':0,'uuid':uid('group/'+b['name']),'export':True,'mirror_uv':False,'isOpen':b['name'] in('bone','bone2','orbit'),'locked':False,'visibility':True,'autouv':0,'children':kids[b['name']]+[node(q) for q in g['bones'] if q.get('parent')==b['name']]}
    AN=[]
    for name,a in an.items():
        ad={uid('group/'+b):{'name':b,'type':'bone','keyframes':[{'channel':ch,'data_points':[dict(zip('xyz',map(str,k['vector'])))],'uuid':uid(f'key/{name}/{b}/{ch}/{t}'),'time':float(t),'color':-1,'interpolation':'linear'} for ch,ks in tr.items() for t,k in ks.items()]} for b,tr in a['bones'].items()}
        AN.append({'uuid':uid('anim/'+name),'name':name,'loop':'once','override':False,'length':a['animation_length'],'snapping':100,'selected':False,'anim_time_update':'','blend_weight':'','start_delay':'','loop_delay':'','animators':ad})
    d=g['description']; tw,th=d['texture_width'],d['texture_height']
    T={'path':'','name':n+'_합친그림.png','folder':'','namespace':'','id':'0','width':tw,'height':th,'uv_width':tw,'uv_height':th,'particle':False,'render_mode':'default','render_sides':'double','visible':True,'internal':True,'saved':False,'uuid':uid('tex'),'source':'data:image/png;base64,'+base64.b64encode(png).decode()}
    json.dump({'meta':{'format_version':'4.10','model_format':'bedrock','box_uv':False},'name':n,'model_identifier':n,'visible_box':[16,5,1.5],'variable_placeholders':'','variable_placeholder_buttons':[],'resolution':{'width':tw,'height':th},'elements':el,'outliner':[node(b) for b in g['bones'] if 'parent' not in b],'textures':[T],'animations':AN},open(f'{O}/{n}.bbmodel','w'),ensure_ascii=False)
    print(n,len(el))
