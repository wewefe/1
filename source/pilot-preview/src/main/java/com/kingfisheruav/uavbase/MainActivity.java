package com.kingfisheruav.uavbase;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.SurfaceTexture;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import dji.sdk.keyvalue.value.common.ComponentIndexType;
import dji.v5.manager.interfaces.ICameraStreamManager;

public final class MainActivity extends Activity {
    private PreviewApplication app;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Pane payload, fpv;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        app = (PreviewApplication) getApplication();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        android.widget.LinearLayout row = new android.widget.LinearLayout(this);
        payload = new Pane();
        fpv = new Pane();
        for (Pane pane : new Pane[]{payload, fpv}) {
            row.addView(pane.root, new android.widget.LinearLayout.LayoutParams(0, -1, 1f));
        }
        setContentView(row);
    }

    @Override protected void onResume() {
        super.onResume();
        app.session.visiblePreview = this;
        bindIfReady();
    }

    @Override protected void onPause() {
        app.session.visiblePreview = null;
        payload.bind(null);
        fpv.bind(null);
        super.onPause();
    }

    void bindIfReady() {
        if (app.session.visiblePreview != this || app.session.streams == null) return;
        java.util.List<ComponentIndexType> sources = app.session.sources();
        ComponentIndexType camera = null;
        for (ComponentIndexType index : sources) {
            if (index != ComponentIndexType.FPV && index != ComponentIndexType.UNKNOWN
                    && index != ComponentIndexType.VISION_ASSIST) {
                camera = index;
                if (index == ComponentIndexType.PORT_1) break;
            }
        }
        payload.bind(camera);
        fpv.bind(sources.contains(ComponentIndexType.FPV) ? ComponentIndexType.FPV : null);
    }

    private final class Pane implements TextureView.SurfaceTextureListener, Runnable {
        final FrameLayout root = new FrameLayout(MainActivity.this);
        final TextureView image = new TextureView(MainActivity.this);
        final TextView status = new TextView(MainActivity.this);
        final java.util.concurrent.atomic.AtomicInteger packets = new java.util.concurrent.atomic.AtomicInteger();
        final ICameraStreamManager.ReceiveStreamListener receiver = (data, offset, size, info) -> packets.incrementAndGet();
        private Surface surface;
        private ComponentIndexType bound;
        private int frames;

        Pane() {
            image.setSurfaceTextureListener(this);
            root.addView(image);
            status.setTextColor(Color.WHITE);
            status.setBackgroundColor(0xb0000000);
            root.addView(status, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START));
        }

        void bind(ComponentIndexType index) {
            if (bound == index) return;
            if (bound != null) {
                main.removeCallbacks(this);
                app.session.streams.removeReceiveStreamListener(receiver);
                app.session.streams.removeCameraStreamSurface(surface);
                bound = null;
            }
            if (index == null || surface == null || !surface.isValid()) return;
            bound = index;
            packets.set(0);
            frames = 0;
            app.session.streams.addReceiveStreamListener(index, receiver);
            app.session.streams.putCameraStreamSurface(index, surface, image.getWidth(), image.getHeight(),
                    ICameraStreamManager.ScaleType.CENTER_INSIDE);
            main.postDelayed(this, 5000);
        }

        @Override public void run() {
            if (bound == null) return;
            String sample = "camera=" + bound + " packets=" + packets.getAndSet(0) + " frames=" + frames;
            app.record(sample);
            status.setText(sample);
            frames = 0;
            main.postDelayed(this, 5000);
        }
        @Override public void onSurfaceTextureAvailable(SurfaceTexture texture, int w, int h) {
            surface = new Surface(texture);
            bindIfReady();
        }
        @Override public void onSurfaceTextureSizeChanged(SurfaceTexture texture, int w, int h) {
            bind(null);
            bindIfReady();
        }
        @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture texture) {
            bind(null);
            surface.release();
            surface = null;
            return true;
        }
        @Override public void onSurfaceTextureUpdated(SurfaceTexture texture) {
            if (bound != null) frames++;
        }
    }
}
