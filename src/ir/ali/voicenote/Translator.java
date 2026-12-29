package ir.ali.voicenote;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;
import android.content.Context;

// ترجمه آفلاین آرگوس: مدل‌های فارسی↔انگلیسی داخل برنامه‌اند؛
// زبان‌های دیگر از فهرست آرگوس دانلود و بعد آفلاین استفاده می‌شوند.
public class Translator {
    static { System.loadLibrary("translate"); }
    // dir: پوشه مدل آرگوس (شامل model/ و sentencepiece.model)
    native String nativeTranslate(String dir, String text);
    native String nativeLastError();

    final Context ctx;
    Translator(Context c){ ctx=c; }

    File packsDir(){ File d=new File(ctx.getFilesDir(),"argos"); d.mkdirs(); return d; }
    File packDir(String from,String to){ return new File(packsDir(),from+"_"+to); }
    boolean installed(String from,String to){
        File d=packDir(from,to);
        return new File(d,"model/model.bin").exists() && new File(d,"sentencepiece.model").exists();
    }
    // مدل‌های همراه برنامه را از assets به حافظه داخلی کپی می‌کند (فقط بار اول)
    synchronized void ensureBundled() throws Exception{
        for(String pair:new String[]{"fa_en","en_fa"}){
            String[] p=pair.split("_");
            if(installed(p[0],p[1])) continue;
            File d=packDir(p[0],p[1]); new File(d,"model").mkdirs();
            copyAsset("argos/"+pair+"/sentencepiece.model",new File(d,"sentencepiece.model"));
            copyAsset("argos/"+pair+"/model/model.bin",new File(d,"model/model.bin"));
            copyAsset("argos/"+pair+"/model/shared_vocabulary.txt",new File(d,"model/shared_vocabulary.txt"));
            try{copyAsset("argos/"+pair+"/model/config.json",new File(d,"model/config.json"));}catch(Exception ignored){}
        }
    }
    void copyAsset(String name,File out)throws Exception{
        File tmp=new File(out.getParent(),out.getName()+".tmp");
        try(InputStream in=ctx.getAssets().open(name);OutputStream o=new FileOutputStream(tmp)){
            byte[]buf=new byte[1<<16];int n;while((n=in.read(buf))>0)o.write(buf,0,n);
        }
        if(!tmp.renameTo(out))throw new IOException("copy failed "+name);
    }
    String translatePair(String from,String to,String text)throws Exception{
        if(!installed(from,to))throw new Exception("pack not installed "+from+"_"+to);
        String r=nativeTranslate(packDir(from,to).getAbsolutePath(),text);
        if(r==null)throw new Exception(nativeLastError());
        return r;
    }
    // ترجمه با چرخش از انگلیسی اگر جفت مستقیم نباشد
    String translate(String from,String to,String text)throws Exception{
        if(from.equals(to))return text;
        if(installed(from,to))return translatePair(from,to,text);
        if(installed(from,"en")&&installed("en",to))
            return translatePair("en",to,translatePair(from,"en",text));
        throw new Exception("no pack "+from+"->"+to);
    }
    static boolean isPersian(String t){
        int fa=0,en=0;
        for(char c:t.toCharArray()){
            if(c>='\u0600'&&c<='\u06FF')fa++;
            else if((c>='a'&&c<='z')||(c>='A'&&c<='Z'))en++;
        }
        return fa>=en;
    }
    // فهرست بسته‌های آرگوس از اینترنت (فقط برای دانلود زبان جدید)
    JSONArray fetchIndex()throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(
            "https://raw.githubusercontent.com/argosopentech/argospm-index/main/index.json").openConnection();
        c.setConnectTimeout(15000); c.setReadTimeout(30000);
        StringBuilder sb=new StringBuilder();
        try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){
            String line; while((line=r.readLine())!=null)sb.append(line);
        }
        return new JSONArray(sb.toString());
    }
    interface Progress{ void on(int pct); }
    void downloadPack(JSONObject pkg,Progress prog)throws Exception{
        String from=pkg.getString("from_code"), to=pkg.getString("to_code");
        JSONArray links=pkg.getJSONArray("links");
        String url=null;
        for(int i=0;i<links.length();i++){String l=links.getString(i); if(l.startsWith("https://")){url=l;break;}}
        if(url==null)throw new Exception("no https link");
        File zip=new File(packsDir(),from+"_"+to+".argosmodel");
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        c.setConnectTimeout(15000); c.setReadTimeout(60000);
        long total=c.getContentLengthLong(), done=0;
        try(InputStream in=c.getInputStream();OutputStream o=new FileOutputStream(zip)){
            byte[]buf=new byte[1<<16];int n;
            while((n=in.read(buf))>0){o.write(buf,0,n);done+=n;
                if(prog!=null&&total>0)prog.on((int)(done*100/total));}
        }
        // باز کردن بسته: ساختار translate-xx_yy-*/model/... و sentencepiece.model
        File d=packDir(from,to); new File(d,"model").mkdirs();
        try(ZipInputStream z=new ZipInputStream(new FileInputStream(zip))){
            ZipEntry e;
            while((e=z.getNextEntry())!=null){
                String name=e.getName();
                File out=null;
                if(name.endsWith("sentencepiece.model"))out=new File(d,"sentencepiece.model");
                else if(name.contains("/model/")&&!name.endsWith("/"))
                    out=new File(d,"model/"+new File(name).getName());
                if(out==null)continue;
                try(OutputStream o=new FileOutputStream(out)){
                    byte[]buf=new byte[1<<16];int n;while((n=z.read(buf))>0)o.write(buf,0,n);
                }
            }
        }
        zip.delete();
        if(!installed(from,to))throw new Exception("pack incomplete");
    }
}
