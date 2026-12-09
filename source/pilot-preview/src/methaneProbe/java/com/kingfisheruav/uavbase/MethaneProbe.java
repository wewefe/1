package com.kingfisheruav.uavbase;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.widget.TextView;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicLong;

import dji.open.pilot.base.manager.PluginAPPConfig;
import dji.open.pilot.base.ui.NavigateAction;
import dji.open.pilot.client.manager.ServerState;
import dji.sdk.keyvalue.key.FlightControllerKey;
import dji.sdk.keyvalue.key.KeyTools;
import dji.sdk.keyvalue.key.PayloadKey;
import dji.sdk.keyvalue.value.common.ComponentIndexType;
import dji.v5.common.error.IDJIError;
import dji.v5.common.register.DJISDKInitEvent;
import dji.v5.common.register.InitSettings;
import dji.v5.common.register.SDKLinKMode;
import dji.v5.manager.KeyManager;
import dji.v5.manager.SDKManager;
import dji.v5.manager.aircraft.payload.PayloadCenter;
import dji.v5.manager.aircraft.payload.PayloadIndexType;
import dji.v5.manager.aircraft.payload.listener.PayloadBasicInfoListener;
import dji.v5.manager.aircraft.payload.listener.PayloadDataListener;
import dji.v5.manager.interfaces.IPayloadManager;
import dji.v5.manager.interfaces.SDKManagerCallback;

/** Read-only experiment for the PORT_1 bench fixture. No business services or flight controls. */
public final class MethaneProbe extends Application {
    private final Handler main = new Handler(Looper.getMainLooper());
    private int session;
    private boolean connected, registered, flight;
    private final Object flightHolder = new Object();
    private Port port;

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        com.cySdkyc.clx.Helper.install(this);
    }

    private static void record(String message) {
        Log.i("MethaneProbe", "elapsed_ms=" + SystemClock.elapsedRealtime() + " " + message);
    }

    @Override public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= 28 && !getPackageName().equals(getProcessName())) return;
        InitSettings settings = new InitSettings(SDKLinKMode.REMOTE_PILOT);
        PluginAPPConfig config = new PluginAPPConfig();
        config.setTitle("甲烷接收对照");
        config.setDescription("甲烷负载接收验证");
        config.setHomePageOnClickAction(new NavigateAction(NavigateAction.Value.SELF_DEFINE,
                StatusActivity.class.getName()));
        settings.setPluginAppConfig(config);
        record("process_start");
        SDKManager.getInstance().init(this, settings, new SDKManagerCallback() {
            @Override public void onInitProcess(DJISDKInitEvent event, int progress) {
                if (event == DJISDKInitEvent.INITIALIZE_COMPLETE) {
                    if (SDKManager.getInstance().isRegistered()) main.post(MethaneProbe.this::registered);
                    else SDKManager.getInstance().registerApp();
                }
            }
            @Override public void onRegisterSuccess() { main.post(MethaneProbe.this::registered); }
            @Override public void onRegisterFailure(IDJIError error) { record("register_failure=" + error); }
            @Override public void onProductConnect(int id) { record("product_connected=" + id); }
            @Override public void onProductDisconnect(int id) { record("product_disconnected=" + id); }
            @Override public void onProductChanged(int id) {}
            @Override public void onDatabaseDownloadProgress(long current, long total) {}
            @Override public void onRemoteServerCompatibleError(IDJIError error) { record("incompatible=" + error); }
            @Override public void onRemoteServerStateUpdated(ServerState state) {
                main.post(() -> {
                    boolean online = state == ServerState.CONNECTED;
                    record("pilot=" + state);
                    if (online && !connected) session++;
                    connected = online;
                    reconcile();
                });
            }
        });
    }

    private void registered() {
        if (registered) return;
        registered = true;
        record("registered");
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyConnection),
                flightHolder, true, (old, value) -> main.post(() -> {
                    flight = Boolean.TRUE.equals(value);
                    record("flight=" + flight);
                    reconcile();
                }));
        reconcile();
    }

    private void reconcile() {
        main.removeCallbacks(discover);
        if (registered && connected && flight) {
            if (port == null) discover.run();
        } else if (port != null) {
            port.close();
            port = null;
        }
    }

    private final Runnable discover = new Runnable() {
        @Override public void run() {
            IPayloadManager manager = PayloadCenter.getInstance().getPayloadManager().get(PayloadIndexType.PORT_1);
            if (manager == null) {
                main.postDelayed(this, 500);
                return;
            }
            port = new Port(manager, session);
            port.start();
        }
    };

    private final class Port {
        final IPayloadManager manager;
        final int generation;
        final AtomicLong managerPackets = new AtomicLong(), keyPackets = new AtomicLong();
        volatile boolean closed;
        boolean directKeys;
        String previousInfo;
        final PayloadDataListener data = bytes -> received("manager", managerPackets, bytes);
        final PayloadBasicInfoListener info = this::recordBasicInfo;
        void recordBasicInfo(dji.v5.manager.aircraft.payload.data.PayloadBasicInfo basic) {
            String state = basic.isConnected() + " model=" + basic.getPayloadProductName();
            main.post(() -> {
                if (!closed && !state.equals(previousInfo)) {
                    previousInfo = state;
                    record("session=" + generation + " online=" + state);
                }
            });
        }
        Port(IPayloadManager manager, int generation) { this.manager = manager; this.generation = generation; }
        void start() {
            manager.addPayloadBasicInfoListener(info);
            manager.addPayloadDataListener(data);
            record("session=" + generation + " port=PORT_1 bound=true");
            main.postDelayed(() -> {
                if (closed || managerPackets.get() > 0) return;
                // A separate observation after the manager-only control interval.
                directKeys = true;
                record("session=" + generation + " manager_packets=0 starting_direct_key");
                KeyManager.getInstance().listen(KeyTools.createKey(PayloadKey.KeyDataFromPayload,
                        ComponentIndexType.PORT_1), this, (old, value) -> received("key", keyPackets, value));
            }, 12000);
            main.postDelayed(() -> {
                if (!closed) record("session=" + generation + " at_30s manager_packets=" +
                        managerPackets.get() + " key_packets=" + keyPackets.get());
            }, 30000);
        }
        void received(String path, AtomicLong count, byte[] bytes) {
            if (closed || bytes == null || bytes.length == 0) return;
            long n = count.incrementAndGet();
            if (n == 1 || n == 10 || n % 100 == 0) {
                String chunk = new String(bytes, StandardCharsets.UTF_8);
                record("session=" + generation + " path=" + path + " packets=" + n + " bytes=" + bytes.length +
                        " ch4_field=" + chunk.contains("\"ch4\"") + " cd_field=" + chunk.contains("\"cd\""));
            }
        }
        void close() {
            closed = true;
            manager.removePayloadBasicInfoListener(info);
            manager.removePayloadDataListener(data);
            if (directKeys) KeyManager.getInstance().cancelListen(this);
        }
    }

    public static final class StatusActivity extends Activity {
        @Override public void onCreate(Bundle state) {
            super.onCreate(state);
            if (getIntent().getBooleanExtra("early_payload_access", false)) {
                MethaneProbe app = (MethaneProbe) getApplication();
                record("early_payload_access connected=" + app.connected + " managers=" +
                        PayloadCenter.getInstance().getPayloadManager().size());
            }
            TextView text = new TextView(this);
            text.setText("甲烷负载接收测试，请进入 DJI Pilot 2。");
            setContentView(text);
        }
    }
}
