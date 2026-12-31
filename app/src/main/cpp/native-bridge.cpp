#include <jni.h>
#include <string>

extern "C" {
    int rust_is_ad_url(const char* url);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_kizzubrowser_AdBlockEngine_isAdUrlNative(
        JNIEnv* env,
        jclass /* clazz */,
        jstring url) {
    const char* nativeUrl = env->GetStringUTFChars(url, nullptr);
    if (nativeUrl == nullptr) {
        return JNI_FALSE;
    }
    int blocked = rust_is_ad_url(nativeUrl);
    env->ReleaseStringUTFChars(url, nativeUrl);
    return blocked == 1 ? JNI_TRUE : JNI_FALSE;
}
