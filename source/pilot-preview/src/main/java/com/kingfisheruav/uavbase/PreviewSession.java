package com.kingfisheruav.uavbase;

import android.os.Handler;
import android.os.Looper;

import java.util.List;
import java.util.Map;

import dji.open.pilot.base.manager.PluginAPPConfig;
import dji.open.pilot.base.ui.NavigateAction;
import dji.open.pilot.client.manager.ServerState;
import dji.sdk.keyvalue.value.common.ComponentIndexType;
import dji.v5.common.error.IDJIError;
import dji.v5.common.register.DJISDKInitEvent;
import dji.v5.common.register.InitSettings;
import dji.v5.common.register.SDKLinKMode;
import dji.v5.manager.SDKManager;
import dji.v5.manager.datacenter.MediaDataCenter;
import dji.v5.manager.interfaces.ICameraStreamManager;
import dji.v5.manager.interfaces.SDKManagerCallback;

final class PreviewSession {
    private final PreviewApplication app;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ICameraStreamManager.AvailableCameraUpdatedListener cameraStatus =
            new ICameraStreamManager.AvailableCameraUpdatedListener() {
                @Override public void onAvailableCameraUpdated(List<ComponentIndexType> cameras) {
                    List<ComponentIndexType> snapshot = new java.util.ArrayList<>(cameras);
                    main.post(() -> {
                        available.clear();
                        available.addAll(snapshot);
                        app.record("available=" + snapshot);
                        if (visiblePreview != null) visiblePreview.bindIfReady();
                    });
                }
                @Override public void onCameraStreamEnableUpdate(Map<ComponentIndexType, Boolean> states) {
                    Map<ComponentIndexType, Boolean> snapshot = new java.util.HashMap<>(states);
                    main.post(() -> {
                        enabled.clear();
                        for (Map.Entry<ComponentIndexType, Boolean> entry : snapshot.entrySet()) {
                            if (Boolean.TRUE.equals(entry.getValue())) enabled.add(entry.getKey());
                        }
                        app.record("enabled=" + enabled);
                        if (visiblePreview != null) visiblePreview.bindIfReady();
                    });
                }
            };
    private final java.util.Set<ComponentIndexType> available = new java.util.LinkedHashSet<>();
    private final java.util.Set<ComponentIndexType> enabled = new java.util.LinkedHashSet<>();
    List<ComponentIndexType> sources() {
        java.util.Set<ComponentIndexType> result = new java.util.LinkedHashSet<>(available);
        result.addAll(enabled);
        return new java.util.ArrayList<>(result);
    }
    ICameraStreamManager streams;
    MainActivity visiblePreview;

    PreviewSession(PreviewApplication app) { this.app = app; }

    void start() {
        app.record("start mode=REMOTE_PILOT dynamic dual preview");
        InitSettings settings = new InitSettings(SDKLinKMode.REMOTE_PILOT);
        PluginAPPConfig plugin = new PluginAPPConfig();
        plugin.setTitle("主云台对照预览");
        plugin.setDescription("主云台视频预览验证");
        plugin.setHomePageOnClickAction(new NavigateAction(NavigateAction.Value.SELF_DEFINE,
                MainActivity.class.getName()));
        settings.setPluginAppConfig(plugin);
        SDKManager.getInstance().init(app, settings, new SDKManagerCallback() {
            @Override public void onInitProcess(DJISDKInitEvent event, int progress) {
                if (event == DJISDKInitEvent.INITIALIZE_COMPLETE) {
                    if (SDKManager.getInstance().isRegistered()) ready();
                    else SDKManager.getInstance().registerApp();
                }
            }
            @Override public void onRegisterSuccess() { ready(); }
            @Override public void onRegisterFailure(IDJIError error) { app.record("register_failure=" + error); }
            @Override public void onProductConnect(int id) { app.record("product_connected=" + id); }
            @Override public void onProductDisconnect(int id) { app.record("product_disconnected=" + id); }
            @Override public void onProductChanged(int id) { app.record("product_changed=" + id); }
            @Override public void onDatabaseDownloadProgress(long current, long total) { }
            @Override public void onRemoteServerStateUpdated(ServerState state) { app.record("pilot=" + state); }
            @Override public void onRemoteServerCompatibleError(IDJIError error) { app.record("pilot_error=" + error); }
        });
    }

    private void ready() {
        main.post(() -> {
            if (streams != null) return;
            streams = MediaDataCenter.getInstance().getCameraStreamManager();
            app.record("registered");
            streams.addAvailableCameraUpdatedListener(cameraStatus);
            if (visiblePreview != null) visiblePreview.bindIfReady();
        });
    }
}
