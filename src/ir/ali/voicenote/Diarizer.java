package ir.ali.voicenote;
import ai.onnxruntime.*;
import java.io.File;
import java.nio.FloatBuffer;
import java.util.*;

// تشخیص گوینده آفلاین: CAM++ (3D-Speaker, Apache-2.0) با ONNX Runtime.
// صدا به گفته‌ها بریده می‌شود، برای هر گفته بردار صدا ساخته و با شباهت
// کسینوسی خوشه‌بندی می‌شود؛ خروجی: برچسب گوینده برای هر بازه.
public class Diarizer {
    public static class Seg {
        public int start, end, speaker;
        Seg(int s,int e){start=s;end=e;}
    }
    OrtEnvironment env;
    OrtSession session;
    String inputName;

    public Diarizer(String modelPath) throws Exception {
        env=OrtEnvironment.getEnvironment();
        OrtSession.SessionOptions opt=new OrtSession.SessionOptions();
        opt.setIntraOpNumThreads(2);
        session=env.createSession(modelPath,opt);
        inputName=session.getInputNames().iterator().next();
    }

    // برش گفته‌ها با انرژی صدا: سکوت >۰٫۷ ثانیه مرز گفته است.
    public List<Seg> segment(float[] audio){
        int sr=16000, frame=480; // ۳۰ms
        int nf=audio.length/frame;
        float[] rms=new float[nf];
        float max=0;
        for(int i=0;i<nf;i++){
            double s=0; for(int j=0;j<frame;j++){float v=audio[i*frame+j]; s+=v*v;}
            rms[i]=(float)Math.sqrt(s/frame); max=Math.max(max,rms[i]);
        }
        float thr=Math.max(0.008f,max*0.06f);
        List<Seg> segs=new ArrayList<>();
        int start=-1, silence=0;
        for(int i=0;i<nf;i++){
            if(rms[i]>thr){ if(start<0)start=i; silence=0; }
            else if(start>=0){
                silence++;
                if(silence>=23){ // ۰٫۷ ثانیه سکوت
                    int end=i-silence+1;
                    if(end-start>=20)segs.add(new Seg(start*frame,end*frame)); // حداقل ۰٫۶ ثانیه
                    start=-1; silence=0;
                }
            }
        }
        if(start>=0&&nf-start>=20)segs.add(new Seg(start*frame,Math.min(audio.length,nf*frame)));
        // گفته‌های خیلی بلند را به تکه‌های حداکثر ۱۰ ثانیه‌ای بشکن
        List<Seg> out=new ArrayList<>();
        for(Seg s:segs){
            int a=s.start;
            while(s.end-a>160000){ out.add(new Seg(a,a+160000)); a+=160000; }
            if(s.end-a>=9600)out.add(new Seg(a,s.end));
            else if(!out.isEmpty())out.get(out.size()-1).end=s.end;
        }
        return out;
    }

    // ویژگی فیلتربانک کالدی: ۸۰ باند مل، قاب ۲۵ms، گام ۱۰ms، Povey، پیش‌تأکید ۰٫۹۷
    float[] fbank(float[] audio,int start,int end){
        int sr=16000, win=400, shift=160, fft=512, bins=80;
        int len=end-start;
        if(len<win)return null;
        int frames=1+(len-win)/shift;
        // ضرایب مل
        double melLow=1127*Math.log(1+20.0/700), melHigh=1127*Math.log(1+8000.0/700);
        double[] melPts=new double[bins+2];
        for(int i=0;i<bins+2;i++){
            double mel=melLow+(melHigh-melLow)*i/(bins+1);
            melPts[i]=700*(Math.exp(mel/1127)-1); // هرتز
        }
        float[] feat=new float[frames*bins];
        double[] re=new double[fft], im=new double[fft];
        for(int f=0;f<frames;f++){
            int off=start+f*shift;
            double mean=0; for(int i=0;i<win;i++)mean+=audio[off+i]; mean/=win;
            double prev=audio[off]-mean;
            Arrays.fill(re,0); Arrays.fill(im,0);
            for(int i=0;i<win;i++){
                double v=audio[off+i]-mean;
                double emph=(i==0)?v-0.97*prev:v-0.97*(audio[off+i-1]-mean);
                double povey=Math.pow(0.5-0.5*Math.cos(2*Math.PI*i/(win-1)),0.85);
                re[i]=emph*povey;
            }
            fft(re,im);
            double[] power=new double[fft/2+1];
            for(int i=0;i<=fft/2;i++)power[i]=re[i]*re[i]+im[i]*im[i];
            for(int b=0;b<bins;b++){
                double f0=melPts[b],f1=melPts[b+1],f2=melPts[b+2],sum=0;
                int k0=(int)Math.floor(f0*fft/sr),k2=(int)Math.ceil(f2*fft/sr);
                for(int k=Math.max(0,k0);k<=Math.min(fft/2,k2);k++){
                    double hz=(double)k*sr/fft,w;
                    if(hz<=f0||hz>=f2)continue;
                    w=(hz<f1)?(hz-f0)/(f1-f0):(f2-hz)/(f2-f1);
                    sum+=w*power[k];
                }
                feat[f*bins+b]=(float)Math.log(Math.max(sum,1.1920929e-7));
            }
        }
        // حذف میانگین هر باند در طول زمان (CMN)
        for(int b=0;b<bins;b++){
            double m=0; for(int f=0;f<frames;f++)m+=feat[f*bins+b]; m/=frames;
            for(int f=0;f<frames;f++)feat[f*bins+b]-=m;
        }
        return feat;
    }
    void fft(double[] re,double[] im){
        int n=re.length;
        for(int i=1,j=0;i<n;i++){
            int bit=n>>1;
            for(; (j&bit)!=0; bit>>=1)j^=bit;
            j^=bit;
            if(i<j){double t=re[i];re[i]=re[j];re[j]=t; t=im[i];im[i]=im[j];im[j]=t;}
        }
        for(int len=2;len<=n;len<<=1){
            double ang=-2*Math.PI/len;
            for(int i=0;i<n;i+=len){
                for(int k=0;k<len/2;k++){
                    double wr=Math.cos(ang*k),wi=Math.sin(ang*k);
                    int a=i+k,b=i+k+len/2;
                    double tr=re[b]*wr-im[b]*wi, ti=re[b]*wi+im[b]*wr;
                    re[b]=re[a]-tr; im[b]=im[a]-ti; re[a]+=tr; im[a]+=ti;
                }
            }
        }
    }

    float[] embedding(float[] audio,Seg s) throws Exception {
        float[] feat=fbank(audio,s.start,s.end);
        if(feat==null)return null;
        int frames=feat.length/80;
        try(OnnxTensor t=OnnxTensor.createTensor(env,FloatBuffer.wrap(feat),new long[]{1,frames,80});
            OrtSession.Result r=session.run(Collections.singletonMap(inputName,t))){
            float[][] out=(float[][])r.get(0).getValue();
            float[] e=out[0];
            double n=0; for(float v:e)n+=v*v; n=Math.sqrt(n);
            if(n>0)for(int i=0;i<e.length;i++)e[i]/=n;
            return e;
        }
    }

    // خوشه‌بندی برخط: شباهت با مرکز هر گوینده؛ زیر آستانه = گوینده تازه
    public List<Seg> diarize(float[] audio) throws Exception {
        List<Seg> segs=segment(audio);
        List<float[]> centroids=new ArrayList<>();
        List<Integer> counts=new ArrayList<>();
        for(Seg s:segs){
            float[] e=embedding(audio,s);
            if(e==null){s.speaker=centroids.isEmpty()?0:segs.get(Math.max(0,segs.indexOf(s)-1)).speaker; continue;}
            int best=-1; double bestSim=-1;
            for(int i=0;i<centroids.size();i++){
                double sim=0; float[] c=centroids.get(i);
                for(int j=0;j<e.length;j++)sim+=e[j]*c[j];
                if(sim>bestSim){bestSim=sim;best=i;}
            }
            if(best<0||bestSim<0.45){
                centroids.add(e.clone()); counts.add(1); s.speaker=centroids.size()-1;
            }else{
                s.speaker=best;
                float[] c=centroids.get(best); int cnt=counts.get(best);
                double n=0;
                for(int j=0;j<e.length;j++){c[j]=(c[j]*cnt+e[j])/(cnt+1); n+=c[j]*c[j];}
                n=Math.sqrt(n); if(n>0)for(int j=0;j<e.length;j++)c[j]/=n;
                counts.set(best,cnt+1);
            }
        }
        return segs;
    }
}
