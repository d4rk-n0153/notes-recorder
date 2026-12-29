package ir.ali.voicenote;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.*;
import android.animation.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    static final int BG=0xFF0B1220, CARD=0xFF16213A, TXT=0xFFF5F7FA, MUT=0xFF93A4C3, ACC=0xFF2DD4BF, ACC2=0xFF0EA5A4, DANGER=0xFFF43F5E;
    Typeface font;
    LinearLayout listBox;
    TextView status;
    Button recBtn;
    TextView recLabel;
    Asr asr=new Asr();
    volatile boolean recording=false, ready=false, fileBusy=false, fileCancel=false;
    Button fileBtn;
    WaveformView wave;
    TextView timer;
    long recStart=0;
    Handler uiHandler=new Handler(Looper.getMainLooper());
    Runnable tick;
    ProgressDialog prog;
    Thread recThread;
    TextView liveText;
    volatile String liveDisplay="";
    StringBuilder liveCommitted=new StringBuilder();
    String livePartial="";
    JSONArray notes=new JSONArray();
    boolean en=false;
    boolean diarize=true;
    boolean translateMode=false;
    String targetLang="en";
    Translator translator=null;
    Button transBtn;
    Diarizer diarizer=null;
    int statusState=0; //0 loading 1 ready 2 listening 3 saved 4 empty 5 perm 6 error
    String statusExtra="";
    String s(String fa,String e){return en?e:fa;}
    Typeface uiFont(){return en?null:font;}

    int dp(int v){return (int)(v*getResources().getDisplayMetrics().density);}
    GradientDrawable round(int color,int radius,int stroke){
        GradientDrawable g=new GradientDrawable(); g.setColor(color);
        g.setCornerRadius(dp(radius));
        if(stroke!=0)g.setStroke(dp(1),stroke);
        return g;
    }
    GradientDrawable grad(int c1,int c2,int radius){
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{c1,c2});
        g.setCornerRadius(dp(radius)); return g;
    }
    ObjectAnimator pulse;
    void startPulse(){
        stopPulse();
        pulse=ObjectAnimator.ofPropertyValuesHolder(recBtn,
            PropertyValuesHolder.ofFloat("scaleX",1f,1.08f,1f),
            PropertyValuesHolder.ofFloat("scaleY",1f,1.08f,1f));
        pulse.setDuration(900); pulse.setRepeatCount(ValueAnimator.INFINITE); pulse.start();
    }
    void stopPulse(){if(pulse!=null){pulse.cancel();pulse=null;}
        if(recBtn!=null){recBtn.setScaleX(1f);recBtn.setScaleY(1f);}}
    void styleRecBtn(){
        if(recBtn==null)return;
        recBtn.setBackground(recording?grad(DANGER,0xFFBE123C,24):grad(ACC,ACC2,60));
        recBtn.setText(recording?s("⏹","⏹"):s("🎙","🎙"));
        recBtn.setTextSize(40); recBtn.setTextColor(0xFF06231F);
        recBtn.setElevation(dp(10));
    }

    protected void onCreate(Bundle b){
        super.onCreate(b);
        en=getSharedPreferences("settings",MODE_PRIVATE).getBoolean("en",false);
        diarize=getSharedPreferences("settings",MODE_PRIVATE).getBoolean("diarize",true);
        translateMode=getSharedPreferences("settings",MODE_PRIVATE).getBoolean("translate",false);
        targetLang=getSharedPreferences("settings",MODE_PRIVATE).getString("targetLang","en");
        translator=new Translator(this);
        try{font=Typeface.createFromAsset(getAssets(),"Vazirmatn.ttf");}catch(Exception e){}
        loadNotes();
        buildUi();
        new Thread(this::initAsr).start();
    }

    void buildUi(){
        int dir=en?View.LAYOUT_DIRECTION_LTR:View.LAYOUT_DIRECTION_RTL;
        getWindow().getDecorView().setLayoutDirection(dir);
        // FrameLayout با جای ثابت: سربرگ بالا، نوت‌ها وسط، نوار ضبط پایین.
        // بدون weight خطی که روی گوشی علی ناحیه نوت‌ها را صفر می‌کرد.
        FrameLayout frame=new FrameLayout(this);
        frame.setBackground(grad(0xFF0B1220,0xFF101B31,0));
        frame.setLayoutDirection(dir);
        ScrollView sv=new ScrollView(this);
        sv.setLayoutDirection(dir); sv.setFillViewport(false); sv.setClipToPadding(false);
        sv.setPadding(0,dp(96),0,dp(284));
        LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(dir);
        root.setPadding(dp(20),dp(8),dp(20),dp(24));
        LinearLayout header=new LinearLayout(this); header.setOrientation(LinearLayout.HORIZONTAL);
        header.setLayoutDirection(dir); header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=new TextView(this); title.setText(s("نوت ریکوردر","Note Recorder"));
        title.setTextSize(26); title.setTextColor(TXT);
        if(uiFont()!=null)title.setTypeface(uiFont(),Typeface.BOLD); else title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1f));
        header.addView(title);
        Button langBtn=new Button(this); langBtn.setText(en?"فارسی":"EN"); langBtn.setTextSize(13);
        langBtn.setBackground(round(0xFF1B2A47,16,0)); langBtn.setTextColor(ACC);
        langBtn.setPadding(dp(14),dp(6),dp(14),dp(6)); langBtn.setMinHeight(dp(36)); langBtn.setMinimumHeight(dp(36));
        if(font!=null)langBtn.setTypeface(font);
        langBtn.setOnClickListener(v->{
            en=!en;
            getSharedPreferences("settings",MODE_PRIVATE).edit().putBoolean("en",en).apply();
            buildUi();
        });
        Button diarBtn=new Button(this);
        diarBtn.setText(s(diarize?"👥 گوینده: روشن":"👥 گوینده: خاموش",diarize?"👥 Speakers: on":"👥 Speakers: off"));
        diarBtn.setTextSize(12);
        diarBtn.setBackground(round(diarize?0xFF134E4A:0xFF1B2A47,16,0)); diarBtn.setTextColor(ACC);
        diarBtn.setPadding(dp(10),dp(6),dp(10),dp(6)); diarBtn.setMinHeight(dp(36)); diarBtn.setMinimumHeight(dp(36));
        if(uiFont()!=null)diarBtn.setTypeface(uiFont());
        diarBtn.setOnClickListener(v->{
            diarize=!diarize;
            getSharedPreferences("settings",MODE_PRIVATE).edit().putBoolean("diarize",diarize).apply();
            buildUi();
        });
        header.addView(diarBtn);
        header.addView(langBtn);
        header.setPadding(dp(20),dp(24),dp(20),dp(8));
        header.setBackgroundColor(0xFF0B1220);
        FrameLayout.LayoutParams hlp=new FrameLayout.LayoutParams(-1,dp(88));
        hlp.gravity=Gravity.TOP;
        header.setElevation(dp(12));
        status=new TextView(this); status.setText(statusText());
        status.setTextColor(MUT); status.setTextSize(13);
        if(uiFont()!=null)status.setTypeface(uiFont());
        LinearLayout.LayoutParams stp=new LinearLayout.LayoutParams(-1,-2);
        stp.topMargin=dp(6); stp.bottomMargin=dp(20); status.setLayoutParams(stp);
        root.addView(status);
        listBox=new LinearLayout(this); listBox.setOrientation(LinearLayout.VERTICAL);
        listBox.setLayoutDirection(dir);
        root.addView(listBox);
        sv.addView(root,new FrameLayout.LayoutParams(-1,-2));
        frame.addView(sv,new FrameLayout.LayoutParams(-1,-1));
        // سربرگ بعد از اسکرول اضافه می‌شود تا روی آن باشد و کلیک دکمه زبان برسد؛
        // قبلاً اسکرول تمام‌صفحه روی سربرگ بود و لمس دکمه زبان را می‌خورد.
        frame.addView(header,hlp);
        // نوار ضبط ثابت پایین صفحه، در محدوده شست
        LinearLayout bar=new LinearLayout(this); bar.setOrientation(LinearLayout.VERTICAL);
        bar.setLayoutDirection(dir);
        bar.setBackground(round(0xF2131E33,28,0));
        bar.setPadding(dp(20),dp(8),dp(20),dp(10));
        bar.setElevation(dp(16));
        liveText=new TextView(this);
        liveText.setText(liveDisplay.isEmpty()?s("متن زنده هنگام ضبط اینجا میاد…","Live text will appear here while recording…"):liveDisplay);
        liveText.setTextColor(liveDisplay.isEmpty()?MUT:TXT); liveText.setTextSize(16);
        liveText.setLineSpacing(0,1.4f); liveText.setMaxLines(3);
        liveText.setEllipsize(android.text.TextUtils.TruncateAt.START);
        liveText.setGravity(Gravity.TOP);
        if(font!=null)liveText.setTypeface(font);
        LinearLayout.LayoutParams ltp=new LinearLayout.LayoutParams(-1,dp(36));
        ltp.bottomMargin=dp(6); liveText.setLayoutParams(ltp);
        bar.addView(liveText);
        wave=new WaveformView(this);
        wave.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(22)));
        bar.addView(wave);
        timer=new TextView(this); timer.setText(faDigits("00:00"));
        timer.setTextColor(recording?DANGER:MUT); timer.setTextSize(15);
        timer.setGravity(Gravity.CENTER);
        if(uiFont()!=null)timer.setTypeface(uiFont(),Typeface.BOLD);
        bar.addView(timer);
        recLabel=new TextView(this);
        recLabel.setText(recording?s("در حال ضبط… برای پایان بزن","Recording… tap to stop"):s("برای ضبط بزن","Tap to record"));
        recLabel.setTextColor(MUT); recLabel.setTextSize(13); recLabel.setGravity(Gravity.CENTER);
        if(uiFont()!=null)recLabel.setTypeface(uiFont());
        bar.addView(recLabel);
        LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(dir); row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowLp=new LinearLayout.LayoutParams(-1,-2);
        rowLp.topMargin=dp(6); row.setLayoutParams(rowLp);
        fileBtn=new Button(this);
        fileBtn.setText(s("🎵 فایل صوتی","🎵 Audio file"));
        fileBtn.setTextSize(16); fileBtn.setTextColor(ACC);
        fileBtn.setBackground(round(0xFF1B2A47,20,0));
        fileBtn.setPadding(dp(16),dp(16),dp(16),dp(16)); fileBtn.setMinHeight(dp(64)); fileBtn.setMinimumHeight(dp(64));
        if(uiFont()!=null)fileBtn.setTypeface(uiFont());
        fileBtn.setLayoutParams(new LinearLayout.LayoutParams(0,dp(64),1f));
        fileBtn.setEnabled(ready&&!fileBusy&&!recording);
        fileBtn.setOnClickListener(v->pickAudioFile());
        row.addView(fileBtn);
        recBtn=new Button(this);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(88),dp(88));
        lp.setMarginStart(dp(16)); lp.setMarginEnd(dp(16));
        recBtn.setLayoutParams(lp);
        styleRecBtn();
        if(recording)startPulse();
        recBtn.setEnabled(ready);
        recBtn.setOnClickListener(v->toggleRecord());
        row.addView(recBtn);
        transBtn=new Button(this);
        transBtn.setText(s(translateMode?"🌐 ترجمه: روشن":"🌐 ترجمه","🌐 Translate"+(translateMode?": on":"")));
        transBtn.setTextSize(16); transBtn.setTextColor(translateMode?0xFF06231F:ACC);
        transBtn.setBackground(round(translateMode?ACC:0xFF1B2A47,20,0));
        transBtn.setPadding(dp(16),dp(16),dp(16),dp(16)); transBtn.setMinHeight(dp(64)); transBtn.setMinimumHeight(dp(64));
        if(uiFont()!=null)transBtn.setTypeface(uiFont());
        transBtn.setLayoutParams(new LinearLayout.LayoutParams(0,dp(64),1f));
        transBtn.setOnClickListener(v->{
            translateMode=!translateMode;
            getSharedPreferences("settings",MODE_PRIVATE).edit().putBoolean("translate",translateMode).apply();
            buildUi();
            Toast.makeText(this,s(translateMode?"ترجمه روشن شد؛ نگه دار برای زبان‌ها":"ترجمه خاموش شد",
                translateMode?"Translation on; long-press for languages":"Translation off"),Toast.LENGTH_SHORT).show();
        });
        transBtn.setOnLongClickListener(v->{showLanguagePacks();return true;});
        row.addView(transBtn);
        bar.addView(row);
        FrameLayout.LayoutParams blp=new FrameLayout.LayoutParams(-1,dp(260));
        blp.gravity=Gravity.BOTTOM;
        blp.setMargins(dp(12),0,dp(12),dp(12));
        frame.addView(bar,blp);
        setContentView(frame);
        renderNotes();
    }

    String faDigits(String t){
        if(en)return t;
        StringBuilder sb=new StringBuilder();
        for(char c:t.toCharArray())sb.append(c>='0'&&c<='9'?(char)('۰'+c-'0'):c);
        return sb.toString();
    }
    // تبدیل میلادی به شمسی (الگوریتم تقویم جلالی)
    String jalaliDate(long time){
        Calendar cal=Calendar.getInstance(); cal.setTimeInMillis(time);
        if(en)return new SimpleDateFormat("yyyy/MM/dd HH:mm",Locale.US).format(new Date(time));
        int gy=cal.get(Calendar.YEAR),gm=cal.get(Calendar.MONTH)+1,gd=cal.get(Calendar.DAY_OF_MONTH);
        int[] gdm={0,31,59,90,120,151,181,212,243,273,304,334};
        int jy=(gy<=1600)?0:979; gy-=(gy<=1600)?621:1600;
        int gy2=(gm>2)?gy+1:gy;
        int days=365*gy+(gy2+3)/4-(gy2+99)/100+(gy2+399)/400-80+gd+gdm[gm-1];
        jy+=33*(days/12053); days%=12053;
        jy+=4*(days/1461); days%=1461;
        if(days>365){jy+=(days-1)/365; days=(days-1)%365;}
        int jm,jd;
        if(days<186){jm=1+days/31; jd=1+days%31;}
        else{jm=7+(days-186)/30; jd=1+(days-186)%30;}
        String hm=String.format(Locale.US,"%02d:%02d",cal.get(Calendar.HOUR_OF_DAY),cal.get(Calendar.MINUTE));
        return faDigits(jy+"/"+String.format(Locale.US,"%02d/%02d",jm,jd)+" "+hm);
    }

    class WaveformView extends View{
        final ArrayDeque<Float> levels=new ArrayDeque<>();
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        WaveformView(Context c){super(c); paint.setStrokeCap(Paint.Cap.ROUND);}
        void push(float level){
            synchronized(levels){levels.addLast(Math.min(1f,level)); while(levels.size()>56)levels.removeFirst();}
            postInvalidate();
        }
        void clear(){synchronized(levels){levels.clear();} postInvalidate();}
        protected void onDraw(Canvas cv){
            super.onDraw(cv);
            int w=getWidth(),h=getHeight(); if(w==0)return;
            int bars=56; float step=(float)w/bars;
            paint.setStrokeWidth(Math.max(dp(3),step*0.45f));
            List<Float> copy; synchronized(levels){copy=new ArrayList<>(levels);}
            for(int i=0;i<bars;i++){
                float lv=i<copy.size()?copy.get(copy.size()-1-i):0f;
                float bh=Math.max(dp(3),lv*(h-dp(6)));
                float x=en? w-(i+0.5f)*step : (i+0.5f)*step;
                paint.setColor(recording?DANGER:(lv>0?ACC:0xFF2A3D63));
                paint.setAlpha(lv>0?255:140);
                cv.drawLine(x,(h-bh)/2f,x,(h+bh)/2f,paint);
            }
        }
    }

    String statusText(){
        switch(statusState){
            case 1: return s("آماده‌ست؛ ضبط کن، متن ذخیره می‌شه. صدا ذخیره نمی‌شه.","Ready. Record and the text is saved. Audio is not stored.");
            case 2: return s("دارم گوش می‌دم…","Listening…");
            case 3: return s("ذخیره شد ✓","Saved ✓");
            case 4: return s("متنی شنیده نشد؛ دوباره تلاش کن.","No speech heard. Try again.");
            case 5: return s("اجازه میکروفون داده نشد.","Microphone permission denied.");
            case 6: return s("خطا: ","Error: ")+statusExtra;
            case 7: return s("در حال تبدیل فایل صوتی… ","Transcribing audio file… ")+statusExtra;
            case 8: return s("این فایل صوتی پشتیبانی نمی‌شه یا خرابه.","This audio file is unsupported or corrupt.");
            case 9: return s("تبدیل فایل لغو شد.","File transcription cancelled.");
            case 10: return s("در حال تبدیل نهایی متن…","Finalizing text…");
            default: return s("در حال آماده‌سازی مدل فارسی…","Preparing the Persian model…");
        }
    }
    void setStatus(int state){statusState=state; if(status!=null)status.setText(statusText());}

    void initAsr(){
        try{
            String a=copyAsset("fa.tzf"), v=copyAsset("silero_vad.onnx");
            String r=asr.nativeInit(a,v);
            try{ diarizer=new Diarizer(copyAsset("campplus.onnx")); }catch(Exception ignored){ diarizer=null; }
            runOnUiThread(()->{
                if("ok".equals(r)){ready=true;setStatus(1);if(recBtn!=null)recBtn.setEnabled(true); if(fileBtn!=null)fileBtn.setEnabled(!fileBusy);}
                else{statusExtra=r;setStatus(6);}
            });
        }catch(Exception e){ runOnUiThread(()->{statusExtra=e.getMessage();setStatus(6);}); }
    }

    String copyAsset(String name)throws Exception{
        File f=new File(getFilesDir(),name);
        if(f.exists()&&f.length()>0) return f.getAbsolutePath();
        try(InputStream in=getAssets().open(name);OutputStream out=new FileOutputStream(f)){
            byte[]buf=new byte[1<<16];int n;while((n=in.read(buf))>0)out.write(buf,0,n);
        }
        return f.getAbsolutePath();
    }

    void toggleRecord(){
        if(recording){recording=false;stopPulse();recBtn.setText("…");recBtn.setEnabled(false);return;}
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},1);return;
        }
        recording=true;
        liveCommitted=new StringBuilder(); livePartial=""; liveDisplay="";
        if(liveText!=null){liveText.setText(s("دارم گوش می‌دم…","Listening…"));liveText.setTextColor(MUT);}
        styleRecBtn(); startPulse(); setStatus(2); if(recLabel!=null)recLabel.setText(s("در حال ضبط… برای پایان بزن","Recording… tap to stop"));
        if(fileBtn!=null)fileBtn.setEnabled(false);
        if(wave!=null)wave.clear();
        recStart=System.currentTimeMillis();
        if(timer!=null)timer.setTextColor(DANGER);
        tick=new Runnable(){public void run(){
            if(!recording)return;
            long sec=(System.currentTimeMillis()-recStart)/1000;
            if(timer!=null)timer.setText(faDigits(String.format(Locale.US,"%02d:%02d",sec/60,sec%60)));
            uiHandler.postDelayed(this,250);
        }};
        uiHandler.post(tick);
        recThread=new Thread(this::recordLoop); recThread.start();
    }

    void recordLoop(){
        // بافر اولیه float (نه List<Float> که برای ضبط بلند حافظه را منفجر می‌کرد)
        float[] audio=new float[16000*30];
        int audioLen=0;
        String error=null;
        AudioRecord ar=null;
        boolean liveOk=false;
        try{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
            int min=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_FLOAT);
            if(min<=0)throw new Exception("AudioRecord buffer error "+min);
            // بافر بزرگ (۴ ثانیه) تا وقتی تبدیل زنده روی همین نخ کار می‌کند صدا گم نشود
            int bufBytes=Math.max(min*2,16000*4*4);
            ar=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,
                AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_FLOAT,bufBytes);
            if(ar.getState()!=AudioRecord.STATE_INITIALIZED){
                ar.release();
                ar=new AudioRecord(MediaRecorder.AudioSource.MIC,16000,
                    AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_FLOAT,bufBytes);
            }
            if(ar.getState()!=AudioRecord.STATE_INITIALIZED)
                throw new Exception(s("میکروفون آماده نشد؛ شاید برنامه دیگری دارد از آن استفاده می‌کند.","Microphone failed to initialize; another app may be using it."));
            String ls=asr.nativeLiveStart();
            liveOk="ok".equals(ls);
            float[]buf=new float[4000]; // ۰٫۲۵ ثانیه
            ar.startRecording();
            if(ar.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)
                throw new Exception(s("ضبط شروع نشد.","Recording failed to start."));
            while(recording){
                int n=ar.read(buf,0,buf.length,AudioRecord.READ_BLOCKING);
                if(n<0){ // خطای خواندن: قبلاً بی‌صدا حلقه می‌زد و هیچ‌چیز ذخیره نمی‌شد
                    if(recording)error=s("خطای خواندن میکروفون (","Microphone read error (")+n+")";
                    break;
                }
                if(n==0)continue;
                if(audioLen+n>audio.length)audio=Arrays.copyOf(audio,Math.max(audio.length*2,audioLen+n));
                System.arraycopy(buf,0,audio,audioLen,n); audioLen+=n;
                float peak=0; for(int i=0;i<n;i++)peak=Math.max(peak,Math.abs(buf[i]));
                if(wave!=null)wave.push(peak);
                if(liveOk){
                    float[]chunk=(n==buf.length)?buf:Arrays.copyOf(buf,n);
                    parseLive(asr.nativeLivePush(chunk));
                    showLive();
                }
            }
        }catch(Exception e){
            error=e.getMessage()!=null?e.getMessage():e.toString();
        }finally{
            recording=false;
            if(ar!=null){try{ar.stop();}catch(Exception ignored){} ar.release();}
        }
        // متن زنده را ببند
        String liveFinal="";
        if(liveOk){
            try{parseLive(asr.nativeLiveFinish());}catch(Exception ignored){}
            liveFinal=liveCommitted.toString().trim();
            String part=livePartial.trim();
            if(!part.isEmpty()&&!liveFinal.endsWith(part))
                liveFinal=(liveFinal.isEmpty()?part:liveFinal+" "+part);
            showLive();
        }
        // تبدیل نهایی روی کل صدا برای بهترین متن؛ اگر خالی بود متن زنده ذخیره می‌شود
        String text="";
        if(audioLen>=1600){
            runOnUiThread(()->setStatus(10));
            float[]trimmed=Arrays.copyOf(audio,audioLen);
            float peak=0; for(float v:trimmed)peak=Math.max(peak,Math.abs(v));
            if(peak>0.02f&&peak<0.85f){
                float gain=Math.min(0.9f/peak,3.0f);
                for(int i=0;i<trimmed.length;i++)trimmed[i]*=gain;
            }
            try{text=transcribeLabelled(trimmed);}catch(Exception ignored){}
        }
        if(text.isEmpty())text=liveFinal;
        if(translateMode&&!text.trim().isEmpty())text=maybeTranslate(text);
        final String finalText=text, finalError=error;
        final int finalLen=audioLen;
        runOnUiThread(()->{
            stopPulse(); styleRecBtn(); if(recBtn!=null)recBtn.setEnabled(ready);
            if(recLabel!=null)recLabel.setText(s("برای ضبط بزن","Tap to record"));
            if(fileBtn!=null)fileBtn.setEnabled(ready&&!fileBusy);
            if(timer!=null){timer.setText(faDigits("00:00"));timer.setTextColor(MUT);}
            if(finalText.trim().isEmpty()){
                if(finalError!=null){statusExtra=finalError;setStatus(6);}
                else setStatus(4);
                return;
            }
            try{
                JSONObject note=new JSONObject();
                note.put("text",finalText.trim());
                note.put("time",System.currentTimeMillis());
                JSONArray nn=new JSONArray(); nn.put(note);
                for(int i=0;i<notes.length();i++)nn.put(notes.get(i));
                notes=nn; saveNotes(); renderNotes();
                setStatus(3);
            }catch(Exception e){statusExtra=e.getMessage();setStatus(6);}
        });
    }

    // رویدادهای جلسه زنده TinyASR: commit (قطعی) و partial (موقت)
    void parseLive(String json){
        if(json==null||json.isEmpty())return;
        try{
            JSONArray events=new JSONArray(json);
            for(int i=0;i<events.length();i++){
                JSONObject ev=events.optJSONObject(i); if(ev==null)continue;
                String type=ev.optString("type","");
                if("commit".equals(type)){
                    String w=wordsText(ev.optJSONArray("words"));
                    if(!w.isEmpty()){
                        if(liveCommitted.length()>0)liveCommitted.append(' ');
                        liveCommitted.append(w);
                    }
                    livePartial="";
                }else if("replace".equals(type)){
                    liveCommitted=new StringBuilder(wordsText(ev.optJSONArray("words")));
                    livePartial="";
                }else if("partial".equals(type)){
                    String open=wordsText(ev.optJSONArray("open"));
                    String tail=wordsText(ev.optJSONArray("tail"));
                    livePartial=(open+" "+tail).trim();
                }
            }
        }catch(Exception ignored){}
    }
    String wordsText(JSONArray words){
        if(words==null)return "";
        StringBuilder sb=new StringBuilder();
        for(int i=0;i<words.length();i++){
            JSONObject w=words.optJSONObject(i);
            String txt=w!=null?w.optString("text",""):words.optString(i,"");
            txt=txt.trim();
            if(txt.isEmpty()||txt.equals("...")||txt.equals("…"))continue;
            if(sb.length()>0)sb.append(' ');
            sb.append(txt);
        }
        return sb.toString();
    }
    void showLive(){
        String committed=liveCommitted.toString().trim();
        String part=livePartial.trim();
        String disp=committed;
        if(!part.isEmpty()&&!disp.endsWith(part))disp=disp.isEmpty()?part:disp+" "+part;
        if(disp.equals(liveDisplay))return;
        liveDisplay=disp;
        runOnUiThread(()->{
            if(liveText!=null&&!liveDisplay.isEmpty()){
                liveText.setText(liveDisplay); liveText.setTextColor(TXT);
            }
        });
    }

    // تبدیل با برچسب گوینده؛ اگر خاموش/خطا/یک گوینده، متن ساده برمی‌گردد
    String transcribeLabelled(float[] audio){
        if(diarize&&diarizer!=null){
            try{
                java.util.List<Diarizer.Seg> segs=diarizer.diarize(audio);
                java.util.Set<Integer> speakers=new java.util.HashSet<>();
                for(Diarizer.Seg sg:segs)speakers.add(sg.speaker);
                if(segs.size()>1&&speakers.size()>1){
                    StringBuilder sb=new StringBuilder();
                    int curSpeaker=-1;
                    for(Diarizer.Seg sg:segs){
                        int a=Math.max(0,sg.start-3200), b=Math.min(audio.length,sg.end+3200);
                        String txt=parseText(asr.nativeTranscribe(java.util.Arrays.copyOfRange(audio,a,b))).trim();
                        if(txt.isEmpty())continue;
                        if(sg.speaker!=curSpeaker){
                            if(sb.length()>0)sb.append("\n");
                            sb.append(s("شخص ","Speaker ")).append(faDigits(String.valueOf(sg.speaker+1))).append(": ");
                            curSpeaker=sg.speaker;
                        }else sb.append(' ');
                        sb.append(txt);
                    }
                    if(sb.length()>0)return sb.toString();
                }
            }catch(Exception ignored){}
        }
        return parseText(asr.nativeTranscribe(audio)).trim();
    }

    String parseText(String json){
        StringBuilder sb=new StringBuilder();
        if(json==null)return "";
        for(String line:json.split("\n")){
            line=line.trim(); if(line.isEmpty())continue;
            try{
                JSONArray arr=new JSONArray(line);
                for(int i=0;i<arr.length();i++){
                    String t=arr.getJSONObject(i).optString("text","");
                    if(sb.length()>0&&!t.isEmpty())sb.append(' ');
                    sb.append(t);
                }
            }catch(Exception ignored){}
        }
        return sb.toString();
    }

    void loadNotes(){
        String s=getSharedPreferences("notes",MODE_PRIVATE).getString("data","[]");
        try{notes=new JSONArray(s);}catch(Exception e){notes=new JSONArray();}
    }
    void saveNotes(){
        getSharedPreferences("notes",MODE_PRIVATE).edit().putString("data",notes.toString()).apply();
    }

    void renderNotes(){
        listBox.removeAllViews();
        if(notes.length()==0){
            TextView icon=new TextView(this);icon.setText("〰 🎙 〰");icon.setTextSize(30);icon.setTextColor(ACC);
            icon.setGravity(Gravity.CENTER);icon.setAlpha(0.5f);listBox.addView(icon);
            TextView t=new TextView(this);t.setText(s("هنوز نوتی نیست.\nاولین ویس رو ضبط کن تا متنش اینجا بیاد.","No notes yet.\nRecord your first voice note and its text will appear here."));
            t.setTextColor(MUT);t.setTextSize(16);t.setLineSpacing(0,1.6f);t.setGravity(Gravity.CENTER);
            t.setPadding(0,dp(10),0,0);
            if(uiFont()!=null)t.setTypeface(uiFont());listBox.addView(t);return;
        }
        for(int i=0;i<notes.length();i++){
            final int idx=i;
            JSONObject note=notes.optJSONObject(i);
            String text=note.optString("text","");
            long time=note.optLong("time",0);
            LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(round(0xFF182642,20,0));card.setPadding(dp(18),dp(16),dp(18),dp(16));card.setElevation(dp(3));
            LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(-1,-2);
            clp.bottomMargin=dp(14);card.setLayoutParams(clp);
            String[] lines=text.split("\n",2);
            TextView tv=new TextView(this);tv.setText(lines[0]);tv.setTextColor(TXT);tv.setTextSize(17);
            tv.setMaxLines(2); tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            if(font!=null)tv.setTypeface(font,Typeface.BOLD);card.addView(tv);
            if(lines.length>1&&!lines[1].trim().isEmpty()){
                TextView body=new TextView(this);body.setText(lines[1].trim());
                body.setTextColor(0xFFC7D2E6);body.setTextSize(16);body.setLineSpacing(0,1.6f);
                body.setMaxLines(4);body.setEllipsize(android.text.TextUtils.TruncateAt.END);
                if(font!=null)body.setTypeface(font);card.addView(body);
            }
            TextView dt=new TextView(this);
            dt.setText(jalaliDate(time));
            dt.setTextColor(MUT);dt.setTextSize(13);dt.setPadding(0,dp(6),0,dp(8));
            if(uiFont()!=null)dt.setTypeface(uiFont());card.addView(dt);
            LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(en?View.LAYOUT_DIRECTION_LTR:View.LAYOUT_DIRECTION_RTL);
            LinearLayout.LayoutParams rlp=new LinearLayout.LayoutParams(-1,dp(50));
            rlp.topMargin=dp(4);row.setLayoutParams(rlp);
            row.addView(smallBtn(s("📤 ارسال","📤 Share"),ACC,v->share(text)));
            row.addView(smallBtn(s("📋 کپی","📋 Copy"),ACC,v->{
                ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("note",text));
                Toast.makeText(this,s("کپی شد","Copied"),Toast.LENGTH_SHORT).show();
            }));
            row.addView(smallBtn(s("✏️ ویرایش","✏️ Edit"),ACC,v->editNote(idx,text)));
            row.addView(smallBtn(s("🌐 ترجمه","🌐 Translate"),ACC,v->translateNote(idx,text)));
            row.addView(smallBtn(s("🗑 حذف","🗑 Delete"),DANGER,v->{
                new AlertDialog.Builder(this).setTitle(s("حذف نوت؟","Delete note?"))
                    .setPositiveButton(s("حذف","Delete"),(d,w)->{
                        JSONArray nn=new JSONArray();
                        for(int j=0;j<notes.length();j++)if(j!=idx)nn.put(notes.opt(j));
                        notes=nn;saveNotes();renderNotes();
                    }).setNegativeButton(s("نه","Cancel"),null).show();
            }));
            card.addView(row);
            listBox.addView(card);
        }
    }

    Button smallBtn(String label,int color,View.OnClickListener l){
        Button b=new Button(this);b.setText(label);b.setTextSize(14);
        b.setSingleLine(true);b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));
        b.setBackground(round(0xFF24365E,14,0));b.setTextColor(color);b.setPadding(dp(4),dp(8),dp(4),dp(8));
        if(uiFont()!=null)b.setTypeface(uiFont(),Typeface.BOLD); else b.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(50),1f);
        lp.setMarginEnd(dp(6));b.setLayoutParams(lp);
        b.setOnClickListener(l);return b;
    }

    void share(String text){
        Intent i=new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,text);
        startActivity(Intent.createChooser(i,s("ارسال نوت","Share note")));
    }

    void editNote(int idx,String text){
        EditText et=new EditText(this);et.setText(text);
        et.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        if(font!=null)et.setTypeface(font);
        new AlertDialog.Builder(this).setTitle(s("ویرایش نوت","Edit note")).setView(et)
            .setPositiveButton(s("ذخیره","Save"),(d,w)->{
                try{notes.getJSONObject(idx).put("text",et.getText().toString());
                    saveNotes();renderNotes();}catch(Exception ignored){}
            }).setNegativeButton(s("نه","Cancel"),null).show();
    }

    public void onRequestPermissionsResult(int rc,String[]p,int[]g){
        if(rc==1&&g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)toggleRecord();
        else setStatus(5);
    }

    void pickAudioFile(){
        if(fileBusy||recording)return;
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("audio/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"audio/*","application/ogg","audio/ogg"});
        try{startActivityForResult(i,2);}catch(Exception e){statusExtra=e.getMessage();setStatus(6);}
    }

    protected void onActivityResult(int rc,int res,Intent data){
        super.onActivityResult(rc,res,data);
        if(rc==2&&res==RESULT_OK&&data!=null&&data.getData()!=null){
            Uri uri=data.getData();
            fileBusy=true; fileCancel=false;
            if(fileBtn!=null)fileBtn.setEnabled(false);
            if(recBtn!=null)recBtn.setEnabled(false);
            prog=new ProgressDialog(this);
            prog.setTitle(s("تبدیل فایل صوتی","Transcribe audio file"));
            prog.setMessage(s("در حال خواندن فایل…","Reading file…"));
            prog.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
            prog.setMax(100); prog.setCancelable(false);
            prog.setCanceledOnTouchOutside(false);
            prog.setButton(DialogInterface.BUTTON_NEGATIVE,s("لغو","Cancel"),(d,w)->{fileCancel=true;setStatus(9);});
            prog.show();
            setStatus(7);
            new Thread(()->transcribeFile(uri)).start();
        }
    }

    void fileProgress(int pct,String msg){
        runOnUiThread(()->{
            statusExtra=pct+"٪"; if(en)statusExtra=pct+"%";
            setStatus(7);
            if(prog!=null&&prog.isShowing()){prog.setProgress(pct); if(msg!=null)prog.setMessage(msg);}
        });
    }

    void fileDone(String text,int errState){fileDone(text,errState,null);}
    void fileDone(String text,int errState,String errMsg){
        runOnUiThread(()->{
            fileBusy=false;
            if(prog!=null&&prog.isShowing())prog.dismiss();
            if(fileBtn!=null)fileBtn.setEnabled(ready);
            if(recBtn!=null)recBtn.setEnabled(ready);
            if(errState!=0){
                if(errMsg!=null&&!errMsg.isEmpty()){statusExtra=errMsg;setStatus(6);
                    Toast.makeText(this,s("خطای تبدیل فایل: ","File transcription error: ")+errMsg,Toast.LENGTH_LONG).show();}
                else setStatus(errState);
                return;}
            if(text==null||text.trim().isEmpty()){setStatus(4);
                Toast.makeText(this,s("از این فایل متنی درنیامد؛ فایل دیگری را امتحان کن.","No text came from this file; try another file."),Toast.LENGTH_LONG).show();
                return;}
            try{
                JSONObject note=new JSONObject();
                note.put("text",text.trim());
                note.put("time",System.currentTimeMillis());
                JSONArray nn=new JSONArray(); nn.put(note);
                for(int i=0;i<notes.length();i++)nn.put(notes.get(i));
                notes=nn; saveNotes(); renderNotes(); setStatus(3);
            }catch(Exception e){statusExtra=e.getMessage();setStatus(6);}
        });
    }

    void transcribeFile(Uri uri){
        float[] audio;
        try{
            audio=decodeTo16kMono(uri);
        }catch(Exception e){
            fileDone(null,fileCancel?9:8,fileCancel?null:(e.getMessage()!=null?e.getMessage():e.toString())); return;
        }
        if(fileCancel){fileDone(null,9);return;}
        if(audio==null||audio.length<1600){fileDone(null,8);return;}
        // یک‌جا بده به TinyASR؛ خودش فایل بلند را مدیریت می‌کند.
        // برش‌های ۶۰ثانیه‌ای قبلی کلمات روی مرز برش را خراب/حذف می‌کرد.
        fileProgress(55,s("در حال تبدیل متن…","Transcribing…"));
        try{asr.nativeLiveFinish();}catch(Exception ignored){} // جلسه زنده باز نماند
        String text;
        try{text=transcribeLabelled(audio);}
        catch(Exception e){fileDone(null,8,e.getMessage()!=null?e.getMessage():e.toString());return;}
        if(fileCancel){fileDone(null,9);return;}
        if(translateMode&&text!=null&&!text.trim().isEmpty())text=maybeTranslate(text);
        fileProgress(100,s("در حال تبدیل متن…","Transcribing…"));
        fileDone(text,0);
    }

    float[] decodeTo16kMono(Uri uri)throws Exception{
        MediaExtractor ex=new MediaExtractor();
        ex.setDataSource(this,uri,null);
        int track=-1; MediaFormat fmt=null;
        for(int i=0;i<ex.getTrackCount();i++){
            MediaFormat f=ex.getTrackFormat(i);
            String mime=f.getString(MediaFormat.KEY_MIME);
            if(mime!=null&&mime.startsWith("audio/")){track=i;fmt=f;break;}
        }
        if(track<0){ex.release();throw new Exception("no audio track");}
        ex.selectTrack(track);
        String mime=fmt.getString(MediaFormat.KEY_MIME);
        int srcRate=fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE);
        int srcCh=fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)?fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT):1;
        long durUs=fmt.containsKey(MediaFormat.KEY_DURATION)?fmt.getLong(MediaFormat.KEY_DURATION):0;
        MediaCodec codec=MediaCodec.createDecoderByType(mime);
        codec.configure(fmt,null,null,0);
        codec.start();
        // growable mono float buffer at source rate
        float[] mono=new float[1<<20]; int monoLen=0;
        MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
        boolean inputDone=false, outputDone=false;
        long lastPct=-1;
        long lastProgress=System.currentTimeMillis();
        while(!outputDone){
            if(fileCancel){codec.stop();codec.release();ex.release();throw new Exception("cancelled");}
            if(System.currentTimeMillis()-lastProgress>20000){codec.stop();codec.release();ex.release();
                throw new Exception(s("خواندن فایل گیر کرد (قالب پشتیبانی نمی‌شود؟)","Reading the file stalled (unsupported format?)"));}
            if(!inputDone){
                int inIdx=codec.dequeueInputBuffer(10000);
                if(inIdx>=0){
                    java.nio.ByteBuffer in=codec.getInputBuffer(inIdx);
                    int size=ex.readSampleData(in,0);
                    if(size<0){
                        codec.queueInputBuffer(inIdx,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                        inputDone=true;
                    }else{
                        codec.queueInputBuffer(inIdx,0,size,ex.getSampleTime(),0);
                        ex.advance(); lastProgress=System.currentTimeMillis();
                    }
                }
            }
            int outIdx=codec.dequeueOutputBuffer(info,10000);
            if(outIdx==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
                // نرخ واقعی خروجی دیکودر ممکن است با نرخ فایل فرق کند
                // (مثلاً HE-AAC/SBR)؛ مبنا باید خروجی دیکودر باشد وگرنه
                // صدا با سرعت اشتباه به مدل می‌رسد و کلمات خراب می‌شوند.
                MediaFormat of=codec.getOutputFormat();
                if(of.containsKey(MediaFormat.KEY_SAMPLE_RATE))srcRate=of.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                if(of.containsKey(MediaFormat.KEY_CHANNEL_COUNT))srcCh=of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            }else if(outIdx>=0){
                java.nio.ByteBuffer out=codec.getOutputBuffer(outIdx);
                MediaFormat of=codec.getOutputFormat();
                int ch=of.containsKey(MediaFormat.KEY_CHANNEL_COUNT)?of.getInteger(MediaFormat.KEY_CHANNEL_COUNT):srcCh;
                if(of.containsKey(MediaFormat.KEY_SAMPLE_RATE))srcRate=of.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                int pcmEnc=of.containsKey(MediaFormat.KEY_PCM_ENCODING)?of.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;
                if(info.size>0&&out!=null){
                    out.position(info.offset); out.limit(info.offset+info.size);
                    // خروجی MediaCodec با ترتیب بایت بومی (little-endian) است؛
                    // ByteBuffer پیش‌فرض big-endian است و بدون این خط،
                    // نمونه‌های float کاملاً به‌هم‌ریخته خوانده می‌شدند.
                    out.order(java.nio.ByteOrder.nativeOrder());
                    if(pcmEnc==AudioFormat.ENCODING_PCM_FLOAT){
                        java.nio.FloatBuffer fb=out.asFloatBuffer();
                        int frames=fb.remaining()/ch;
                        if(monoLen+frames>mono.length)mono=Arrays.copyOf(mono,Math.max(mono.length*2,monoLen+frames));
                        for(int fr=0;fr<frames;fr++){
                            float sum=0; for(int c=0;c<ch;c++)sum+=fb.get();
                            mono[monoLen++]=sum/ch;
                        }
                    }else if(pcmEnc==AudioFormat.ENCODING_PCM_32BIT){
                        java.nio.IntBuffer ib=out.asIntBuffer();
                        int frames=ib.remaining()/ch;
                        if(monoLen+frames>mono.length)mono=Arrays.copyOf(mono,Math.max(mono.length*2,monoLen+frames));
                        for(int fr=0;fr<frames;fr++){
                            float sum=0; for(int c=0;c<ch;c++)sum+=(float)(ib.get()/2147483648.0);
                            mono[monoLen++]=sum/ch;
                        }
                    }else if(pcmEnc==AudioFormat.ENCODING_PCM_24BIT_PACKED){
                        int frames=(info.size/3)/ch;
                        if(monoLen+frames>mono.length)mono=Arrays.copyOf(mono,Math.max(mono.length*2,monoLen+frames));
                        boolean le=java.nio.ByteOrder.nativeOrder()==java.nio.ByteOrder.LITTLE_ENDIAN;
                        for(int fr=0;fr<frames;fr++){
                            float sum=0;
                            for(int c=0;c<ch;c++){
                                int b0=out.get()&0xFF,b1=out.get()&0xFF,b2=out.get()&0xFF;
                                int v=le?(b0|(b1<<8)|(b2<<16)):(b2|(b1<<8)|(b0<<16));
                                if((v&0x800000)!=0)v|=0xFF000000;
                                sum+=v/8388608f;
                            }
                            mono[monoLen++]=sum/ch;
                        }
                    }else if(pcmEnc==AudioFormat.ENCODING_PCM_8BIT){
                        int frames=info.size/ch;
                        if(monoLen+frames>mono.length)mono=Arrays.copyOf(mono,Math.max(mono.length*2,monoLen+frames));
                        for(int fr=0;fr<frames;fr++){
                            float sum=0; for(int c=0;c<ch;c++)sum+=((out.get()&0xFF)-128)/128f;
                            mono[monoLen++]=sum/ch;
                        }
                    }else{ // 16-bit PCM (پیش‌فرض دیکودرها)
                        java.nio.ShortBuffer sb=out.asShortBuffer();
                        int frames=sb.remaining()/ch;
                        if(monoLen+frames>mono.length)mono=Arrays.copyOf(mono,Math.max(mono.length*2,monoLen+frames));
                        for(int fr=0;fr<frames;fr++){
                            float sum=0; for(int c=0;c<ch;c++)sum+=sb.get()/32768f;
                            mono[monoLen++]=sum/ch;
                        }
                    }
                    if(durUs>0){
                        long pct=Math.min(49,info.presentationTimeUs*50/durUs);
                        if(pct!=lastPct){lastPct=pct;fileProgress((int)pct,s("در حال خواندن فایل…","Reading file…"));}
                    }
                }
                codec.releaseOutputBuffer(outIdx,false); lastProgress=System.currentTimeMillis();
                if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0)outputDone=true;
            }
        }
        codec.stop(); codec.release(); ex.release();
        if(monoLen==0)throw new Exception("empty audio");
        float[] audio;
        if(srcRate==16000){
            audio=Arrays.copyOf(mono,monoLen);
        }else{
            // ری‌سمپل با فیلتر پایین‌گذر (windowed sinc)؛ درون‌یابی خطی قبلی
            // فرکانس‌های بالای ۸kHz را روی باند گفتار تا می‌کرد (aliasing)
            // و تشخیص کلمات فایل‌های ۴۴٫۱/۴۸kHz را خراب می‌کرد، در حالی که
            // میکروفون مستقیم ۱۶kHz تمیز می‌دهد.
            int outLen=(int)((long)monoLen*16000/srcRate);
            audio=new float[outLen];
            double ratio=(double)srcRate/16000.0;          // نمونه ورودی به‌ازای هر خروجی
            double cutoff=Math.min(1.0,1.0/ratio);         // نسبت به نایکوئیست ورودی
            int half=(int)Math.ceil(16.0/cutoff);          // نیم‌پهنای کرنل (نمونه ورودی)
            for(int i=0;i<outLen;i++){
                double pos=i*ratio;
                int start=Math.max(0,(int)Math.ceil(pos-half));
                int end=Math.min(monoLen-1,(int)Math.floor(pos+half));
                double sum=0,wsum=0;
                for(int j=start;j<=end;j++){
                    double x=(j-pos)*cutoff;
                    double sinc=(Math.abs(x)<1e-9)?1.0:Math.sin(Math.PI*x)/(Math.PI*x);
                    double t=(j-pos)/half;                  // پنجره Blackman
                    double win=0.42+0.5*Math.cos(Math.PI*t)+0.08*Math.cos(2*Math.PI*t);
                    double w=sinc*win;
                    sum+=mono[j]*w; wsum+=w;
                }
                audio[i]=(wsum!=0)?(float)(sum/wsum):0f;
            }
        }
        // نرمال‌سازی بلندی: ویس‌های آماده اغلب خیلی آرام‌تر از ضبط مستقیم
        // میکروفون‌اند و VAD/مدل کلمات را از دست می‌دهد. فقط تقویت، حداکثر ۳ برابر.
        float peak=0;
        for(float v:audio)peak=Math.max(peak,Math.abs(v));
        if(peak>0.02f&&peak<0.85f){
            float gain=Math.min(0.9f/peak,3.0f);
            for(int i=0;i<audio.length;i++)audio[i]*=gain;
        }
        return audio;
    }


    // ترجمه متن نهایی: اصل + ترجمه زیرش، برچسب گوینده حفظ می‌شود
    String maybeTranslate(String text){
        try{
            translator.ensureBundled();
            StringBuilder out=new StringBuilder();
            for(String line:text.split("\n")){
                if(out.length()>0)out.append("\n");
                out.append(line);
                String clean=line.replaceFirst("^[^:：]{1,20}[:：]\\s*","").trim();
                if(clean.isEmpty())continue;
                String from=Translator.isPersian(clean)?"fa":"en";
                String to=from.equals("fa")?targetLang:"fa";
                if(from.equals(to))continue;
                String tr=translator.translate(from,to,clean);
                if(tr!=null&&!tr.trim().isEmpty())out.append("\n🌐 ").append(tr.trim());
            }
            return out.toString();
        }catch(Exception e){
            runOnUiThread(()->Toast.makeText(this,s("ترجمه انجام نشد: ","Translation failed: ")+e.getMessage(),Toast.LENGTH_LONG).show());
            return text;
        }
    }
    void translateNote(int idx,String text){
        Toast.makeText(this,s("در حال ترجمه…","Translating…"),Toast.LENGTH_SHORT).show();
        new Thread(()->{
            String out=maybeTranslate(text);
            runOnUiThread(()->{
                try{notes.getJSONObject(idx).put("text",out);saveNotes();renderNotes();}catch(Exception ignored){}
            });
        }).start();
    }
    // مدیریت زبان‌های ترجمه: فارسی↔انگلیسی همراه برنامه؛ بقیه دانلودی از آرگوس
    void showLanguagePacks(){
        ProgressDialog pd=new ProgressDialog(this);
        pd.setMessage(s("در حال گرفتن فهرست زبان‌ها…","Fetching language list…"));
        pd.setCancelable(true); pd.show();
        new Thread(()->{
            try{
                JSONArray index=translator.fetchIndex();
                java.util.List<JSONObject> pkgs=new java.util.ArrayList<>();
                for(int i=0;i<index.length();i++){
                    JSONObject o=index.getJSONObject(i);
                    String f=o.optString("from_code"),to=o.optString("to_code");
                    if(f.equals("fa")||to.equals("fa")||f.equals("en")||to.equals("en"))pkgs.add(o);
                }
                runOnUiThread(()->{
                    pd.dismiss();
                    String[] labels=new String[pkgs.size()];
                    for(int i=0;i<pkgs.size();i++){
                        JSONObject o=pkgs.get(i);
                        boolean inst=translator.installed(o.optString("from_code"),o.optString("to_code"))
                            ||(o.optString("from_code").equals("fa")&&o.optString("to_code").equals("en"))
                            ||(o.optString("from_code").equals("en")&&o.optString("to_code").equals("fa"));
                        labels[i]=(inst?"✓ ":"⬇ ")+o.optString("from_name")+" ← "+o.optString("to_name");
                    }
                    new AlertDialog.Builder(this)
                        .setTitle(s("زبان‌های ترجمه (فارسی↔انگلیسی همراه برنامه)","Translation languages (fa↔en bundled)"))
                        .setItems(labels,(d,w)->{
                            JSONObject o=pkgs.get(w);
                            String f=o.optString("from_code"),to=o.optString("to_code");
                            if(translator.installed(f,to)||(f.equals("fa")&&to.equals("en"))||(f.equals("en")&&to.equals("fa"))){
                                if(f.equals("fa")){targetLang=to;
                                    getSharedPreferences("settings",MODE_PRIVATE).edit().putString("targetLang",to).apply();
                                    Toast.makeText(this,s("زبان مقصد: ","Target: ")+o.optString("to_name"),Toast.LENGTH_SHORT).show();}
                                return;
                            }
                            ProgressDialog dl=new ProgressDialog(this);
                            dl.setTitle(s("دانلود زبان","Downloading language"));
                            dl.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);dl.setMax(100);
                            dl.setCancelable(false);dl.show();
                            new Thread(()->{
                                try{
                                    translator.downloadPack(o,pct->runOnUiThread(()->dl.setProgress(pct)));
                                    runOnUiThread(()->{dl.dismiss();
                                        Toast.makeText(this,s("زبان اضافه شد ✓","Language added ✓"),Toast.LENGTH_SHORT).show();});
                                }catch(Exception e){
                                    runOnUiThread(()->{dl.dismiss();
                                        Toast.makeText(this,s("دانلود نشد: ","Download failed: ")+e.getMessage(),Toast.LENGTH_LONG).show();});
                                }
                            }).start();
                        }).setNegativeButton(s("بستن","Close"),null).show();
                });
            }catch(Exception e){
                runOnUiThread(()->{pd.dismiss();
                    Toast.makeText(this,s("فهرست زبان‌ها نیامد (اینترنت؟): ","Could not fetch list: ")+e.getMessage(),Toast.LENGTH_LONG).show();});
            }
        }).start();
    }
}
