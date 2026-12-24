#include <jni.h>
#include <MNN/Interpreter.hpp>
#include <MNN/MNNForwardType.h>
#include <MNN/Tensor.hpp>
#include <android/log.h>
#include <mutex>

namespace {
constexpr int kInCount = 1 * 3 * 224 * 224;
constexpr int kOutCount = 4;
struct OriHolder { MNN::Interpreter* net; MNN::Session* session; std::mutex mtx; };
}

extern "C" {
JNIEXPORT jlong JNICALL
Java_com_tzangzen_meishiire_util_DocOrientation_nativeLoad(JNIEnv* env, jclass, jstring path) {
    if (!path) return 0;
    const char* cPath = env->GetStringUTFChars(path, nullptr);
    if (!cPath) return 0;
    auto* net = MNN::Interpreter::createFromFile(cPath);
    env->ReleaseStringUTFChars(path, cPath);
    if (!net) { __android_log_print(ANDROID_LOG_ERROR, "OriJni", "createFromFile failed"); return 0; }
    MNN::ScheduleConfig cfg;
    cfg.type = MNN_FORWARD_CPU;
    cfg.numThread = 1;
    MNN::BackendConfig bc;
    bc.precision = MNN::BackendConfig::Precision_Low;
    cfg.backendConfig = &bc;
    MNN::Session* session = net->createSession(cfg);
    auto* in = session ? net->getSessionInput(session, nullptr) : nullptr;
    auto* out = session ? net->getSessionOutput(session, nullptr) : nullptr;
    if (!session || !in || !out) {
        if (session) net->releaseSession(session);
        MNN::Interpreter::destroy(net);
        return 0;
    }
    if (in->elementSize() != kInCount) { net->resizeTensor(in, {1, 3, 224, 224}); net->resizeSession(session); }
    return reinterpret_cast<jlong>(new OriHolder{net, session, {}});
}

JNIEXPORT jfloatArray JNICALL
Java_com_tzangzen_meishiire_util_DocOrientation_nativeRun(JNIEnv* env, jclass, jlong handle, jfloatArray input) {
    if (!handle || !input || env->GetArrayLength(input) != kInCount) return env->NewFloatArray(0);
    auto* h = reinterpret_cast<OriHolder*>(handle);
    std::lock_guard<std::mutex> lock(h->mtx);
    MNN::Tensor* in = h->net ? h->net->getSessionInput(h->session, nullptr) : nullptr;
    if (!in) return env->NewFloatArray(0);
    MNN::Tensor hostIn(in, MNN::Tensor::CAFFE);
    if (hostIn.elementSize() != kInCount) return env->NewFloatArray(0);
    env->GetFloatArrayRegion(input, 0, kInCount, hostIn.host<float>());
    in->copyFromHostTensor(&hostIn);
    if (h->net->runSession(h->session) != MNN::NO_ERROR) return env->NewFloatArray(0);
    MNN::Tensor* out = h->net->getSessionOutput(h->session, nullptr);
    if (!out || out->elementSize() < kOutCount) return env->NewFloatArray(0);
    MNN::Tensor hostOut(out, MNN::Tensor::CAFFE);
    out->copyToHostTensor(&hostOut);
    jfloatArray res = env->NewFloatArray(kOutCount);
    if (res) env->SetFloatArrayRegion(res, 0, kOutCount, hostOut.host<float>());
    return res;
}

JNIEXPORT void JNICALL
Java_com_tzangzen_meishiire_util_DocOrientation_nativeRelease(JNIEnv*, jclass, jlong handle) {
    if (!handle) return;
    auto* h = reinterpret_cast<OriHolder*>(handle);
    {
        std::lock_guard<std::mutex> lock(h->mtx);
        if (h->net && h->session) h->net->releaseSession(h->session);
        if (h->net) MNN::Interpreter::destroy(h->net);
        h->session = nullptr;
        h->net = nullptr;
    }
    delete h;
}
}
