package ir.ali.voicenote;
import android.content.Context;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.common.model.*;
import com.google.mlkit.nl.translate.*;
import java.util.*;

// ترجمه با ML Kit گوگل: مدل هر زبان (~۳۰ مگ) بار اول دانلود و بعد آفلاین است.
public class Translator {
    final Context ctx;
    Translator(Context c){ ctx=c; }
    static boolean isPersian(String t){
        int fa=0,en=0;
        for(char ch:t.toCharArray()){
            if(ch>='\u0600'&&ch<='\u06FF')fa++;
            else if((ch>='a'&&ch<='z')||(ch>='A'&&ch<='Z'))en++;
        }
        return fa>=en;
    }
    // دانلود مدل زبان اگر نباشد (اینترنت فقط بار اول)
    void ensureModel(String lang)throws Exception{
        String tag=TranslateLanguage.fromLanguageTag(lang);
        if(tag==null)throw new Exception("unsupported language "+lang);
        com.google.mlkit.nl.translate.Translator tr=Translation.getClient(
            new TranslatorOptions.Builder().setSourceLanguage(tag)
                .setTargetLanguage(TranslateLanguage.ENGLISH).build());
        try{ Tasks.await(tr.downloadModelIfNeeded(
            new DownloadConditions.Builder().build())); }
        finally{ tr.close(); }
    }
    boolean downloaded(String lang){
        try{
            Set<TranslateRemoteModel> models=Tasks.await(RemoteModelManager.getInstance()
                .getDownloadedModels(TranslateRemoteModel.class));
            for(TranslateRemoteModel m:models) if(m.getLanguage().equals(lang))return true;
        }catch(Throwable ignored){}
        return false;
    }
    String translate(String from,String to,String text)throws Exception{
        if(from.equals(to))return text;
        String f=TranslateLanguage.fromLanguageTag(from), t=TranslateLanguage.fromLanguageTag(to);
        if(f==null||t==null)throw new Exception("unsupported language");
        com.google.mlkit.nl.translate.Translator tr=Translation.getClient(
            new TranslatorOptions.Builder().setSourceLanguage(f).setTargetLanguage(t).build());
        try{
            Tasks.await(tr.downloadModelIfNeeded(new DownloadConditions.Builder().build()));
            return Tasks.await(tr.translate(text));
        }finally{ tr.close(); }
    }
    static List<String> allLanguages(){ return TranslateLanguage.getAllLanguages(); }
}
