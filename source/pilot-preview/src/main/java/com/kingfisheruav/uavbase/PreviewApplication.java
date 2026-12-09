package com.kingfisheruav.uavbase;

import android.app.Application;
import android.content.Context;
import android.os.Build;
import android.os.SystemClock;
import android.util.Log;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class PreviewApplication extends Application {
    private final SimpleDateFormat clock = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ROOT);
    PreviewSession session;

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        com.cySdkyc.clx.Helper.install(this);
    }

    @Override public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= 28 && !getPackageName().equals(Application.getProcessName())) return;
        session = new PreviewSession(this);
        session.start();
    }

    synchronized void record(String event) {
        Log.i("PilotPreview", event);
        try (FileWriter out = new FileWriter(new File(getFilesDir(), "minimal-preview.log"), true)) {
            out.write(clock.format(new Date()) + " elapsed_ms=" + SystemClock.elapsedRealtime() + " " + event + "\n");
        } catch (IOException e) {
            Log.w("PilotPreview", "Cannot write diagnostic log", e);
        }
    }
}
