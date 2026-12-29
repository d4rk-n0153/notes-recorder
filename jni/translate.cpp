#include <jni.h>
#include <string>
#include <vector>
#include <mutex>
#include <map>
#include <memory>
#include "ctranslate2/translator.h"
#include "sentencepiece_processor.h"

static std::string g_error;
static std::mutex g_mu;
struct Engine {
    std::unique_ptr<ctranslate2::Translator> tr;
    sentencepiece::SentencePieceProcessor sp;
};
static std::map<std::string, std::shared_ptr<Engine>> g_engines;

static std::string jstr(JNIEnv* env, jstring s){
    const char* c = env->GetStringUTFChars(s, nullptr);
    std::string r = c ? c : "";
    if(c) env->ReleaseStringUTFChars(s, c);
    return r;
}

extern "C" JNIEXPORT jstring JNICALL
Java_ir_ali_voicenote_Translator_nativeTranslate(JNIEnv* env, jobject, jstring jdir, jstring jtext){
    std::lock_guard<std::mutex> lock(g_mu);
    try{
        std::string dir = jstr(env, jdir);
        std::string text = jstr(env, jtext);
        auto it = g_engines.find(dir);
        std::shared_ptr<Engine> e;
        if(it == g_engines.end()){
            e = std::make_shared<Engine>();
            auto status = e->sp.Load(dir + "/sentencepiece.model");
            if(!status.ok()){ g_error = "sentencepiece: " + status.ToString(); return nullptr; }
            ctranslate2::ReplicaPoolConfig opts;
            opts.num_threads_per_replica = 2;
            e->tr = std::make_unique<ctranslate2::Translator>(dir + "/model", ctranslate2::Device::CPU, ctranslate2::ComputeType::DEFAULT, std::vector<int>{0}, false, opts);
            g_engines[dir] = e;
        } else e = it->second;
        std::vector<std::string> tokens;
        auto status = e->sp.Encode(text, &tokens);
        if(!status.ok()){ g_error = "encode: " + status.ToString(); return nullptr; }
        ctranslate2::TranslationOptions topts;
        topts.beam_size = 4;
        topts.max_decoding_length = 256;
        auto results = e->tr->translate_batch({tokens}, topts);
        if(results.empty() || results[0].hypotheses.empty()){ g_error = "empty result"; return nullptr; }
        std::string out;
        status = e->sp.Decode(results[0].hypotheses[0], &out);
        if(!status.ok()){ g_error = "decode: " + status.ToString(); return nullptr; }
        return env->NewStringUTF(out.c_str());
    }catch(const std::exception& ex){
        g_error = ex.what();
        return nullptr;
    }
}

extern "C" JNIEXPORT jstring JNICALL
Java_ir_ali_voicenote_Translator_nativeLastError(JNIEnv* env, jobject){
    return env->NewStringUTF(g_error.c_str());
}
