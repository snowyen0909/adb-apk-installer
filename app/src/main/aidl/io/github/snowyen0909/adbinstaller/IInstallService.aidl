package io.github.snowyen0909.adbinstaller;

import android.os.ParcelFileDescriptor;

interface IInstallService {
    // Shizuku 規定的固定編號，用來結束服務
    void destroy() = 16777114;

    String createSession(long totalSize, boolean allowDowngrade, boolean allowTest) = 1;
    String writeSplit(int sessionId, String name, long size, in ParcelFileDescriptor data) = 2;
    String commit(int sessionId) = 3;
    String abandon(int sessionId) = 4;
}
