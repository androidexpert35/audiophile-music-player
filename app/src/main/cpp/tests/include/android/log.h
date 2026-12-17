#pragma once

enum {
    ANDROID_LOG_DEBUG = 3,
    ANDROID_LOG_INFO = 4,
    ANDROID_LOG_ERROR = 6,
};

// Host tests use the real ring implementation without depending on Android logging.
inline int __android_log_print(int, const char *, const char *, ...) noexcept {
    return 0;
}
