#pragma once

#include <jni.h>

#include <string>
#include <vector>

std::string toUtf8(JNIEnv* env, jstring value);

jstring toJString(JNIEnv* env, const std::string& utf8);

jobjectArray toJStrings(JNIEnv* env, const std::vector<std::string>& values);
