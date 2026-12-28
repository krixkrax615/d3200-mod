import numpy as np
def G(a,s):
    r=int(4*s+.5); k=np.exp(-.5*(np.arange(-r,r+1)/s)**2); k/=k.sum()
    for ax in (0,1):
        n=a.shape[ax]; pad=[(0,0),(0,0)]; pad[ax]=(r,r); p=np.pad(a,pad,mode='symmetric')
        N=p.shape[ax]+len(k); q=np.fft.irfft(np.fft.rfft(p,N,axis=ax)*np.fft.rfft(k,N).reshape((-1,1) if ax==0 else (1,-1)),N,axis=ax)
        a=np.take(q,np.arange(2*r,2*r+n),axis=ax)
    return a
def M(b,c,order=1,mode='nearest'):
    v=np.clip(c[0],0,b.shape[0]-1.001);u=np.clip(c[1],0,b.shape[1]-1.001);j=v.astype(int);i=u.astype(int);f=v-j;g=u-i
    return (b[j,i]*(1-g)+b[j,i+1]*g)*(1-f)+(b[j+1,i]*(1-g)+b[j+1,i+1]*g)*f
class R: pass
def least_squares(f,p,x_scale,loss=None):
    p=np.array(p,float);h=np.array(x_scale)*.05;lam=1e-3;r=f(p);C=lambda r:np.sum(np.sqrt(1+r*r)-1);c=C(r)
    for _ in range(80):
        J=np.stack([(f(p+h*e)-f(p-h*e))/(2*h@e) for e in np.eye(len(p))],1);w=1/np.sqrt(1+r*r)
        H=J.T@(J*w[:,None]);g=J.T@(w*r);ok=False
        for _ in range(10):
            d=-np.linalg.solve(H+lam*np.diag(np.diag(H)),g);r2=f(p+d);c2=C(r2)
            if c2<c: ok=True;break
            lam*=5
        if not ok: break
        done=(c-c2)<1e-7*c;p=p+d;r=r2;c=c2;lam=max(lam/5,1e-9)
        if done:break
    o=R();o.x=p;return o
