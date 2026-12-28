"""measure.py PHOTO.jpg CLIP.MOV [more clips]  : where does the first frame of each clip sit inside the photo?
Photo = full sensor (6016 wide). 1080p 1:1 frame = 1984 sensor columns; 720p = full width, binned.
Prints the crop start as a fraction of the photo width/height. Tries a few zoom factors (focus breathing, 16:9 crop)."""
import sys,subprocess,numpy as np
sys.path.insert(0,__file__.rsplit('/',1)[0].rsplit('\\',1)[0]); from mini import G
def img(p,args,w,h):
    r=subprocess.run(['ffmpeg','-v','error',*args,'-i',p,'-frames:v','1','-vf',f'scale={w}:{h}:flags=area','-f','rawvideo','-pix_fmt','gray','-'],capture_output=True).stdout
    return np.frombuffer(r,np.uint8).reshape(h,w).astype(float)
def match(F,c):
    H,W=F.shape; c=c-c.mean(); hh,ww=c.shape; n=c.size
    FT=np.fft.rfft2(F,(H+hh,W+ww)); num=np.fft.irfft2(FT*np.conj(np.fft.rfft2(c,(H+hh,W+ww))),(H+hh,W+ww))[:H-hh+1,:W-ww+1]
    I=np.zeros((H+1,W+1));I[1:,1:]=F.cumsum(0).cumsum(1);I2=np.zeros((H+1,W+1));I2[1:,1:]=(F*F).cumsum(0).cumsum(1)
    s=lambda I:I[hh:,ww:]-I[:-hh,ww:]-I[hh:,:-ww]+I[:-hh,:-ww]
    v=s(I2)-s(I)**2/n; m=num/np.sqrt(np.maximum(v,1e-3)*(c*c).sum()); m[v<n*.002]=0
    j,i=np.unravel_index(m.argmax(),m.shape); return float(m.max()),i,j
def locate(photo,clip,args=(),label=''):
    PW,PH=1504,1000; F=G(np.log(img(photo,[],PW,PH)+8),1.5)
    r=subprocess.run(['ffprobe','-v','error','-select_streams','v','-show_entries','stream=height','-of','csv=p=0',clip],capture_output=True,text=True).stdout.strip()
    cols,rows=(1984,1116) if r=='1080' else (6016,3384)
    best=None
    for z in (.84,.88,.92,.95,.98,1.0,1.02,1.05,1.08):
        w=int(round(PW*cols/6016*z)); h=int(round(w*9/16))
        if w>PW or h>PH: continue
        c=G(np.log(img(clip,list(args),w,h)+8),1.5); m,i,j=match(F,c)
        if best is None or m>best[0]: best=(m,z,i,j,w,h)
    m,z,i,j,w,h=best
    print(f'{label or clip[-12:]}: match {m:.3f} zoom {z} | starts {i/PW*100:5.1f}% across, {j/PH*100:5.1f}% down | width {w/PW*100:.0f}% of the photo | centred would be {(PW-w)/2/PW*100:.1f}% across, {(PH-h)/2/PH*100:.1f}% down')
if __name__=='__main__':
    for c in sys.argv[2:]: locate(sys.argv[1],c)
