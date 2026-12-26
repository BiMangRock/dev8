import os
from scene import *
OUT='/mnt/project-files/shop-mobs-2d-design'
C=[('shopkeeper','상점 주민','물건을 내밀며 흥정하는 떠돌이 상인','모자까지 약 2.3블록'),('shop_block','터렛 부품 거래소','설치하는 상점 블록','딱 한 블록 안에 들어감'),('bee','소환된 벌','배를 말아 침을 겨누는 아군','길이 약 1블록'),('maggot','기생 구더기','이빨 고리를 벌리며 기어오는 적','길이 약 1블록, 높이 반 블록'),('iron_golem','수호 철골렘','철판 틈으로 화덕 불빛이 새는 아군','키 약 2.6블록'),('snow_golem','수호 눈골렘','눈덩이를 던지는 장난꾸러기 아군','키 약 2블록')]
if __name__=='__main__':
    run(S,'scene.js'); [finish(s['name']) for s in S]
    T=[]
    for k in MOBS:
        for v,d in dict(f=(0,.06,1),s=(1,.06,0)).items(): T.append(dict(name=f'v_{k}_{v}',w=900,h=900,models=[dict(d=k+'0')],cam=dict(pos=[d[0]*500,45+d[1]*500,d[2]*500],at=[0,45,0],ortho=58),sun=[(-160 if v=='f' else 300),300,(300 if v=='f' else 160)],size=90))
    run(T,'scene.js'); h=''
    for k,n,d,z in C:
        I=[]
        for v in 'fs':
            im=bloom(f'v_{k}_{v}',8,.8); b=im.getchannel('A').point(lambda x:255 if x>220 else 0).getbbox(); im=im.crop((b[0]-8,b[1]-8,b[2]+8,b[3]+8)); im.save(f'out/v_{k}_{v}_c.png'); I.append((im.width,im.height))
        q=min(270/max(i[0] for i in I),270/max(i[1] for i in I))
        h+=f'<article><img class=p src="out/p_{k}_f.png"><h2>{n}</h2><p>{d}<br><b>{z}</b></p><div>'+''.join(f'<figure><span><img src="out/v_{k}_{v}_c.png" style="width:{i[0]*q}px"></span><figcaption>{t}</figcaption></figure>' for v,i,t in zip('fs',I,('앞','옆')))+'</div></article>'
    open('poster.html','w').write('''<meta charset=utf-8><link rel=stylesheet href="https://fonts.googleapis.com/css2?family=Black+Han+Sans&family=IBM+Plex+Sans+KR:wght@400;600&display=block"><style>*{box-sizing:border-box;margin:0}body{width:1920px;background:#2b2018;color:#f7ead2;font:25px/1.45 "IBM Plex Sans KR";padding:56px}h1{font:400 76px "Black Han Sans";margin-bottom:34px}main{display:grid;grid-template-columns:repeat(3,1fr);gap:28px}article{background:#3d2e22}.p{width:100%;display:block}h2{font:400 42px "Black Han Sans";padding:20px 24px 4px}p{padding:0 24px 20px}b{color:#ffcf70;font-weight:600}div{display:flex;gap:2px}figure{flex:1;background:#c9d3d2;color:#2b2018;text-align:center;padding:16px 0 10px;font-weight:600}span{height:280px;display:flex;align-items:end;justify-content:center}</style><h1>상점과 소환 몹</h1><main>'''+h+'</main>')
    subprocess.run(['node','shot.js'],check=True); os.makedirs(OUT,exist_ok=True)
    Image.open('poster.png').save(OUT+'/상점과_소환몹_도안.png'); Image.open('out/s_market_f.png').save(OUT+'/장면_시장.png'); Image.open('out/s_battle_f.png').save(OUT+'/장면_전투.png')
