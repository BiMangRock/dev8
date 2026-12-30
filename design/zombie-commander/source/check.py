"""이음매 검사: 반복은 처음과 끝이 같고, 한 번 하는 동작은 대기 첫 자세에서 시작해 돌아온다(death 제외). 땅속으로 들어가는 곳도 잰다."""
import sys; from motion import *
for k in(sys.argv[1:] or ANIMS):
    r=make(k); first=list(ANIMS[k])[0]; base=r.bake(first)['world'][0]; pt=lambda w:np.array([M@np.array(b['pivot'])+o for (M,o),b in zip(w,r.B)])
    d=lambda x,y:max(np.abs(pt(x)-pt(y)).max(),max(np.abs(p[0]-s[0]).max() for p,s in zip(x,y))*10)
    al=[(c['bone'],c['lo'],c['hi']) for c in r.m.cubes]
    for a in ANIMS[k]:
        W=(q:=r.bake(a))['world']; J=[np.abs(pt(x)-pt(y)).max(1) for x,y in zip(W,W[1:])]; i=max(range(len(J)),key=lambda i:J[i].max()); lo=[r.low(w,al) for w in W[::4]]
        print(k,a,'처음-끝 %.2f'%d(W[0],W[-1]),'대기와 %.2f'%d(W[0],base),'한 프레임 최대 %.1f'%J[i].max(),r.B[J[i].argmax()]['name'],'@%.2f'%(i/r.fps),'가장 낮은 곳 %.1f @%.1f'%(min(lo),lo.index(min(lo))*4/r.fps))
