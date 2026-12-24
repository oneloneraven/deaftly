#pragma once

#include <jni.h>

#include <exception>
#include <memory>
#include <mutex>
#include <set>

// The engines Kotlin holds a handle to, so a stale or made-up handle is refused instead of being read as a pointer.
template <typename Engine>
class LiveEngines {
public:
    jlong add(std::unique_ptr<Engine> engine) {
        std::lock_guard<std::mutex> guard(lock_);
        engines_.insert(engine.get());
        return reinterpret_cast<jlong>(engine.release());
    }

    Engine* find(jlong handle) {
        auto* engine = reinterpret_cast<Engine*>(handle);
        std::lock_guard<std::mutex> guard(lock_);
        return engines_.count(engine) ? engine : nullptr;
    }

    std::unique_ptr<Engine> remove(jlong handle) {
        auto* engine = reinterpret_cast<Engine*>(handle);
        std::lock_guard<std::mutex> guard(lock_);
        return std::unique_ptr<Engine>(engines_.erase(engine) ? engine : nullptr);
    }

private:
    std::mutex lock_;
    std::set<Engine*> engines_;
};

inline void throwIllegalState(JNIEnv* env, const char* message) {
    if (env->ExceptionCheck()) return;
    jclass type = env->FindClass("java/lang/IllegalStateException");
    if (type != nullptr) env->ThrowNew(type, message);
}

// A C++ exception that reaches Java ends the app, so every entry point turns one into a Java exception.
template <typename Result, typename Body>
Result guarded(JNIEnv* env, Result fallback, Body body) {
    try {
        return body();
    } catch (const std::exception& e) {
        throwIllegalState(env, e.what());
    } catch (...) {
        throwIllegalState(env, "Native code failed");
    }
    return fallback;
}
