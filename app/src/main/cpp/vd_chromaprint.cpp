#include <jni.h>
#include <cstdint>
#include <cstring>
#include <chromaprint.h>

static ChromaprintContext *context(jlong ptr) {
    return reinterpret_cast<ChromaprintContext *>(static_cast<intptr_t>(ptr));
}
extern "C" JNIEXPORT jlong JNICALL Java_com_videodesk_android_NativeFingerprint_nStart(JNIEnv *, jclass) {
    ChromaprintContext *ctx=chromaprint_new(1);
    if(!ctx)return 0;
    if(!chromaprint_start(ctx,11025,1)){chromaprint_free(ctx);return 0;}
    return static_cast<jlong>(reinterpret_cast<intptr_t>(ctx));
}
extern "C" JNIEXPORT jboolean JNICALL Java_com_videodesk_android_NativeFingerprint_nFeed(JNIEnv *env,jclass,jlong ptr,jshortArray data,jint len){
    if(!ptr||!data||len<1||len>32768||len>env->GetArrayLength(data))return JNI_FALSE;
    jshort *pcm=env->GetShortArrayElements(data,nullptr);if(!pcm)return JNI_FALSE;
    int ok=chromaprint_feed(context(ptr),reinterpret_cast<const int16_t *>(pcm),len);
    env->ReleaseShortArrayElements(data,pcm,JNI_ABORT);return ok?JNI_TRUE:JNI_FALSE;
}
extern "C" JNIEXPORT jintArray JNICALL Java_com_videodesk_android_NativeFingerprint_nFinish(JNIEnv *env,jclass,jlong ptr){
    if(!ptr||!chromaprint_finish(context(ptr)))return nullptr;
    uint32_t *raw=nullptr;int count=0;
    if(!chromaprint_get_raw_fingerprint(context(ptr),&raw,&count)||!raw||count<150||count>100000){if(raw)chromaprint_dealloc(raw);return nullptr;}
    static_assert(sizeof(jint)==sizeof(uint32_t),"fingerprint word size");
    jintArray out=env->NewIntArray(count);
    if(out)env->SetIntArrayRegion(out,0,count,reinterpret_cast<const jint *>(raw));
    chromaprint_dealloc(raw);return out;
}
extern "C" JNIEXPORT void JNICALL Java_com_videodesk_android_NativeFingerprint_nFree(JNIEnv *,jclass,jlong ptr){if(ptr)chromaprint_free(context(ptr));}
