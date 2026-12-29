#include <jni.h>
#include <stdlib.h>
#include <string.h>
#include "tinyasr.h"
static tinyasr_models *g=NULL;
JNIEXPORT jstring JNICALL Java_ir_ali_voicenote_Asr_nativeInit(JNIEnv*e,jobject thiz,jstring asr,jstring vad){
 if(g) return (*e)->NewStringUTF(e,"ok");
 const char*a=(*e)->GetStringUTFChars(e,asr,NULL);
 const char*v=(*e)->GetStringUTFChars(e,vad,NULL);
 char err[512]={0};
 g=tinyasr_load_file(a,v,err,sizeof err);
 (*e)->ReleaseStringUTFChars(e,asr,a);
 (*e)->ReleaseStringUTFChars(e,vad,v);
 if(!g) return (*e)->NewStringUTF(e,err[0]?err:"load failed");
 tinyasr_set_threads(g,2);
 return (*e)->NewStringUTF(e,"ok");
}
JNIEXPORT jstring JNICALL Java_ir_ali_voicenote_Asr_nativeTranscribe(JNIEnv*e,jobject thiz,jfloatArray audio){
 if(!g) return (*e)->NewStringUTF(e,"ERR:model not loaded");
 jsize n=(*e)->GetArrayLength(e,audio);
 float*buf=(*e)->GetFloatArrayElements(e,audio,NULL);
 char err[512]={0};
 tinyasr_file*f=tinyasr_file_new(g,"fa",0,err,sizeof err);
 if(!f){(*e)->ReleaseFloatArrayElements(e,audio,buf,JNI_ABORT);char m[600];snprintf(m,sizeof m,"ERR:%s",err[0]?err:"file session failed");return (*e)->NewStringUTF(e,m);}
 size_t cap=1<<16,len=0; char*out=malloc(cap); out[0]=0;
 for(jsize i=0;i<n;i+=16000){
   jsize chunk=n-i>16000?16000:n-i;
   tinyasr_file_push(f,buf+i,chunk);
   const char*j; while((j=tinyasr_file_next(f))!=NULL){
     size_t jl=strlen(j);
     if(len+jl+2>cap){cap=(len+jl)*2;out=realloc(out,cap);}
     memcpy(out+len,j,jl); len+=jl; out[len++]='\n'; out[len]=0;
   }
 }
 tinyasr_file_finish(f);
 const char*j; while((j=tinyasr_file_next(f))!=NULL){
   size_t jl=strlen(j);
   if(len+jl+2>cap){cap=(len+jl)*2;out=realloc(out,cap);}
   memcpy(out+len,j,jl); len+=jl; out[len++]='\n'; out[len]=0;
 }
 tinyasr_file_free(f);
 (*e)->ReleaseFloatArrayElements(e,audio,buf,JNI_ABORT);
 jstring r=(*e)->NewStringUTF(e,out);
 free(out);
 return r;
}

static tinyasr_session *live=NULL;
JNIEXPORT jstring JNICALL Java_ir_ali_voicenote_Asr_nativeLiveStart(JNIEnv*e,jobject thiz){
 if(!g) return (*e)->NewStringUTF(e,"model not loaded");
 if(live){tinyasr_session_free(live);live=NULL;}
 char err[512]={0};
 live=tinyasr_session_new(g,"fa",NULL,0,0,err,sizeof err);
 if(!live) return (*e)->NewStringUTF(e,err[0]?err:"live session failed");
 return (*e)->NewStringUTF(e,"ok");
}
JNIEXPORT jstring JNICALL Java_ir_ali_voicenote_Asr_nativeLivePush(JNIEnv*e,jobject thiz,jfloatArray chunk){
 if(!live) return (*e)->NewStringUTF(e,"");
 jsize n=(*e)->GetArrayLength(e,chunk);
 float*buf=(*e)->GetFloatArrayElements(e,chunk,NULL);
 const char*j=tinyasr_session_push(live,buf,n);
 jstring r=(*e)->NewStringUTF(e,j?j:"");
 (*e)->ReleaseFloatArrayElements(e,chunk,buf,JNI_ABORT);
 return r;
}
JNIEXPORT jstring JNICALL Java_ir_ali_voicenote_Asr_nativeLiveFinish(JNIEnv*e,jobject thiz){
 if(!live) return (*e)->NewStringUTF(e,"");
 const char*j=tinyasr_session_finish(live);
 jstring r=(*e)->NewStringUTF(e,j?j:"");
 tinyasr_session_free(live); live=NULL;
 return r;
}
