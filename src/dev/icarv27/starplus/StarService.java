package dev.icarv27.starplus;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.graphics.PixelFormat;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class StarService extends Service implements Bridge.Listener {
    public static final String PREFS = "starplus";
    public static final String KEY_ACTION = "star_action"; // short press: 0 none, 1 fuel, 2 headlight
    public static final String KEY_ACTION_LONG = "star_action_long"; // long press, same codes
    public static final String KEY_ACTION_DOUBLE = "star_action_double"; // double press, same codes
    public static final long DOUBLE_WINDOW_MS = 450;
    public static final long LONG_PRESS_MS = 800;
    public static final String KEY_AUTO_PARK = "auto_fuel_on_park";
    public static final String KEY_FUEL_PROMPT = "fuel_prompt_on_park";
    public static final String KEY_ENABLED = "enabled";
    public static final String KEY_PREV_LAMP = "prev_lamp_mode";
    public static final String KEY_BLOCK_OEM = "block_oem";
    public static final String KEY_BLOCK_MODE = "block_mode"; // 0 off, 1 counteract, 2 code99
    public static final String KEY_POPUP = "show_popup";
    public static final String KEY_REGEN_CUSTOM = "regen_custom_value"; // 20..100
    public static final String KEY_REGEN_LOW = "regen_low_value"; // 0..100, default 20
    public static final String KEY_SHOW_LOG = "show_log";
    public static final String KEY_BUTTON_EXPLORER = "button_explorer";
    public static final String KEY_PANO_ACTION = "pano_action";
    public static final String KEY_PANO_LONG = "pano_action_long";
    public static final String KEY_PANO_DOUBLE = "pano_action_double";
    public static final int FN_PANORAMIC_BTN = 42108;
    public static final String KEY_OEM_SAVED = "oem_saved_code";
    public static final int OEM_BLOCK_CODE = 99;
    public static final String OEM_KEY = "setting_custom_wheel_key";

    // Action codes shared by short/long pickers
    public static final String[] ACTION_NAMES = {
            "Nothing", "Open fuel flap", "Headlight toggle Off / back",
            "Auto Parking (APA)", "Steering wheel heater",
            "Driver seat heater", "Driver seat ventilation",
            "Passenger window lock", "Windshield defrost",
            "Energy recovery Low / Custom", "Camera overlay toggle"};

    public static int oemCode(Context c) {
        return Settings.System.getInt(c.getContentResolver(), OEM_KEY, 4);
    }
    public static boolean canWriteSettings(Context c) {
        return Build.VERSION.SDK_INT < 23 || Settings.System.canWrite(c);
    }
    /** Point OEM star code at an unknown value so OEM executor does nothing. */
    public static boolean applyBlockOem(Context c) {
        if (!canWriteSettings(c)) { log("block OEM: no WRITE_SETTINGS permission"); return false; }
        SharedPreferences sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int cur = oemCode(c);
        if (cur >= 0 && cur <= 5) sp.edit().putInt(KEY_OEM_SAVED, cur).apply();
        boolean ok = false;
        try { ok = Settings.System.putInt(c.getContentResolver(), OEM_KEY, OEM_BLOCK_CODE); }
        catch (Exception e) { log("block OEM failed: " + e); }
        log("block OEM: code " + cur + " -> " + oemCode(c) + " ok=" + ok);
        return ok && oemCode(c) == OEM_BLOCK_CODE;
    }
    public static boolean restoreOem(Context c) {
        if (!canWriteSettings(c)) { log("restore OEM: no WRITE_SETTINGS permission"); return false; }
        SharedPreferences sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int saved = sp.getInt(KEY_OEM_SAVED, 4);
        if (saved < 0 || saved > 5) saved = 4;
        boolean ok = false;
        try { ok = Settings.System.putInt(c.getContentResolver(), OEM_KEY, saved); }
        catch (Exception e) { log("restore OEM failed: " + e); }
        log("restore OEM: code -> " + oemCode(c) + " ok=" + ok);
        return ok;
    }

    public static final List<String> LOG = new ArrayList<>();
    public static StarService instance;

    private Bridge bridge;
    private android.os.HandlerThread workerThread;
    private Handler handler; // worker thread: all vehicle IPC happens here
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Integer lastCustom, lastGear, lastLamp, lastFuelCap;
    private long lastFireMs;
    private long pressStartMs;
    private boolean longFired;
    private boolean pendingShort;
    private boolean secondPress;
    private final Runnable pendingShortFire = new Runnable() {
        @Override public void run() {
            synchronized (StarService.this) {
                if (pendingShort) {
                    pendingShort = false;
                    log("star button SHORT press (confirmed, no double)");
                    fireAction(prefs().getInt(KEY_ACTION, 0), "short press");
                }
            }
        }
    };
    private final Runnable longPressCheck = new Runnable() {
        @Override public void run() {
            synchronized (StarService.this) {
                if (lastCustom != null && lastCustom != 0 && !longFired) {
                    longFired = true;
                    pendingShort = false;
                    handler.removeCallbacks(pendingShortFire);
                    log("star button LONG press (" + LONG_PRESS_MS + "ms)");
                    fireAction(prefs().getInt(KEY_ACTION_LONG, 0), "long press");
                }
            }
        }
    };
    private boolean initialised;
    // OEM star functions, tracked so counteract mode can undo the OEM action
    private static final int[] OEM_FNS = {Bridge.FN_APA_ONOFF, Bridge.FN_STEER_HEAT,
            Bridge.FN_DRIVER_SEAT_HEAT, Bridge.FN_DRIVER_SEAT_VENT,
            Bridge.FN_DISABLE_PASSENGER_WND, Bridge.FN_FRONT_WIND_HEAT};
    private static final int[] OEM_CODE_TO_FN = {Bridge.FN_APA_ONOFF, Bridge.FN_STEER_HEAT,
            Bridge.FN_DRIVER_SEAT_HEAT, Bridge.FN_DRIVER_SEAT_VENT,
            Bridge.FN_DISABLE_PASSENGER_WND, Bridge.FN_FRONT_WIND_HEAT};
    private final java.util.Map<Integer, java.util.List<long[]>> fnHistory =
            new java.util.HashMap<>(); // fn -> list of {timeMs, value}
    private int lastIntendedFn = -1;
    private int lastIntendedValue;
    private long lastIntendedMs;
    private int pollTick;

    private synchronized void trackFn(int fn, Integer value) {
        if (value == null) return;
        java.util.List<long[]> h = fnHistory.get(fn);
        if (h == null) { h = new ArrayList<>(); fnHistory.put(fn, h); }
        long now = System.currentTimeMillis();
        if (!h.isEmpty() && h.get(h.size() - 1)[1] == value) {
            h.get(h.size() - 1)[0] = now;
        } else {
            h.add(new long[]{now, value});
        }
        while (h.size() > 2 && h.get(0)[0] < now - 15000) h.remove(0);
    }

    private synchronized Integer valueBefore(int fn, long timeMs) {
        java.util.List<long[]> h = fnHistory.get(fn);
        if (h == null || h.isEmpty()) return null;
        Integer result = null;
        for (long[] e : h) {
            if (e[0] <= timeMs) result = (int) e[1];
            else break;
        }
        return result != null ? result : (int) h.get(0)[1];
    }

    public int blockMode() {
        int m = prefs().getInt(KEY_BLOCK_MODE, -1);
        if (m < 0) m = prefs().getBoolean(KEY_BLOCK_OEM, false) ? 2 : 0;
        return m;
    }

    private void scheduleCounteract(final long pressMs) {
        if (blockMode() != 1) return;
        int code = oemCode(this);
        if (code < 0 || code > 5) return;
        final int fn = OEM_CODE_TO_FN[code];
        final Integer before = valueBefore(fn, pressMs - 1200);
        log("counteract: OEM code=" + code + " fn=" + fn + " valueBeforePress=" + before);
        for (final long delay : new long[]{800, 2000}) {
            handler.postDelayed(new Runnable() {
                @Override public void run() {
                    if (bridge == null || !bridge.isConnected() || before == null) return;
                    Integer nowVal = bridge.getInt(fn);
                    int target = before;
                    if (lastIntendedFn == fn
                            && System.currentTimeMillis() - lastIntendedMs < 5000) {
                        target = lastIntendedValue;
                    }
                    if (nowVal != null && nowVal != target) {
                        log("counteract: fn=" + fn + " " + nowVal + " -> restoring " + target);
                        if (fn == Bridge.FN_DISABLE_PASSENGER_WND) {
                            bridge.setInt(fn, 1); // toggle-style function
                        } else {
                            bridge.setInt(fn, target);
                        }
                    } else {
                        log("counteract: fn=" + fn + " already " + nowVal + ", nothing to undo");
                    }
                }
            }, delay);
        }
    }

    public static void log(String msg) {
        String line = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + " " + msg;
        synchronized (LOG) {
            LOG.add(line);
            while (LOG.size() > 200) LOG.remove(0);
        }
        android.util.Log.i("StarPlus", msg);
        if (MainActivity.instance != null) MainActivity.instance.refreshLog();
    }

    @Override public void onLog(String msg) { log(msg); }

    @Override public void onCreate() {
        super.onCreate();
        instance = this;
        workerThread = new android.os.HandlerThread("icf-worker");
        workerThread.start();
        handler = new Handler(workerThread.getLooper());
        startForegroundNotification();
        bridge = new Bridge(this, this);
        bridge.start();
        handler.postDelayed(poll, 1500);
        if (blockMode() == 2 && oemCode(this) != OEM_BLOCK_CODE) {
            applyBlockOem(this);
        }
        log("block mode=" + blockMode() + " (0 off, 1 counteract, 2 code99)");
        log("service started, OEM code=" + oemCode(this));
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override public void onDestroy() {
        if (handler != null) handler.removeCallbacksAndMessages(null);
        mainHandler.removeCallbacksAndMessages(null);
        removePopup();
        mainHandler.post(new Runnable() {
            @Override public void run() { removeFuelPrompt(); }
        });
        if (bridge != null) bridge.stop();
        if (workerThread != null) workerThread.quitSafely();
        if (cameraOverlay != null) cameraOverlay.hide();
        instance = null;
        log("service stopped");
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            if (bridge != null && bridge.isConnected()) {
                onValue(Bridge.FN_CUSTOM_BUTTON, bridge.getInt(Bridge.FN_CUSTOM_BUTTON), "poll");
                onValue(Bridge.FN_CURRENT_GEAR, bridge.getInt(Bridge.FN_CURRENT_GEAR), "poll");
                if (pollTick % 2 == 0 && prefs().getBoolean(KEY_BUTTON_EXPLORER, true)) {
                    for (int id : Bridge.EXPLORER_IDS) onValue(id, bridge.getInt(id), "poll");
                }
                if (++pollTick % 3 == 0) {
                    for (int fn : OEM_FNS) trackFn(fn, bridge.getInt(fn));
                    lastLamp = bridge.getInt(Bridge.FN_HEADLAMP);
                    lastFuelCap = bridge.getInt(Bridge.FN_FUEL_CAP_STS);
                }
            }
            handler.postDelayed(this, 200);
        }
    };

    private final java.util.HashMap<Integer, Integer> explorerLast =
            new java.util.HashMap<>();

    @Override public synchronized void onValue(int fn, Integer value, String source) {
        if (value == null) return;
        if (fn == FN_PANORAMIC_BTN) onPanoramicValue(value, source);
        String explorer = Bridge.explorerName(fn);
        if (explorer != null) {
            Integer prev = explorerLast.put(fn, value);
            if (prefs().getBoolean(KEY_BUTTON_EXPLORER, true)
                    && (prev == null || !prev.equals(value))) {
                log("BTN " + fn + " " + explorer + " = " + value + " (" + source + ")");
            }
            return;
        }
        for (int f : OEM_FNS) if (f == fn) trackFn(fn, value);
        if (fn == Bridge.FN_CUSTOM_BUTTON) {
            Integer prev = lastCustom;
            lastCustom = value;
            if (prev != null && prev == 0 && value != 0) {
                pressStartMs = System.currentTimeMillis();
                longFired = false;
                secondPress = pendingShort;
                scheduleCounteract(pressStartMs);
                log("star button down (" + source + ", value=" + value
                        + (secondPress ? ", 2nd press" : "") + ")");
                boolean hasLong = prefs().getInt(KEY_ACTION_LONG, 0) != 0;
                boolean hasDouble = prefs().getInt(KEY_ACTION_DOUBLE, 0) != 0;
                if (!hasLong && !hasDouble) {
                    // Only short action: fire immediately, no delay.
                    longFired = true;
                    fireAction(prefs().getInt(KEY_ACTION, 0), "short press");
                } else if (hasLong) {
                    handler.removeCallbacks(longPressCheck);
                    handler.postDelayed(longPressCheck, LONG_PRESS_MS);
                }
            } else if (prev != null && prev != 0 && value == 0) {
                handler.removeCallbacks(longPressCheck);
                long held = System.currentTimeMillis() - pressStartMs;
                log("star button up (held " + held + "ms)");
                if (!longFired) {
                    if (held >= LONG_PRESS_MS) {
                        longFired = true;
                        pendingShort = false;
                        handler.removeCallbacks(pendingShortFire);
                        log("star button LONG press (on release)");
                        fireAction(prefs().getInt(KEY_ACTION_LONG, 0), "long press");
                    } else if (prefs().getInt(KEY_ACTION_DOUBLE, 0) == 0) {
                        fireAction(prefs().getInt(KEY_ACTION, 0), "short press");
                    } else if (secondPress && pendingShort) {
                        pendingShort = false;
                        handler.removeCallbacks(pendingShortFire);
                        log("star button DOUBLE press");
                        fireAction(prefs().getInt(KEY_ACTION_DOUBLE, 0), "double press");
                    } else {
                        // Wait briefly to see if a second press follows.
                        pendingShort = true;
                        handler.removeCallbacks(pendingShortFire);
                        handler.postDelayed(pendingShortFire, DOUBLE_WINDOW_MS);
                    }
                }
                secondPress = false;
            }
        } else if (fn == Bridge.FN_CURRENT_GEAR) {
            Integer prev = lastGear;
            lastGear = value;
            if (prev != null && !prev.equals(value)) {
                log("gear " + prev + " -> " + value + (value == Bridge.GEAR_PARK ? " (P)" : ""));
                if (prev != Bridge.GEAR_PARK && value == Bridge.GEAR_PARK) {
                    maybeAutoFuel();
                }
            }
        } else if (fn == Bridge.FN_HEADLAMP) {
            lastLamp = value;
        } else if (fn == Bridge.FN_FUEL_CAP_STS) {
            if (lastFuelCap == null || !lastFuelCap.equals(value)) log("fuel cap status=" + value);
            lastFuelCap = value;
        }
        if (!initialised && lastCustom != null && lastGear != null) {
            initialised = true;
            log("initial state: custom=" + lastCustom + " gear=" + lastGear
                    + " lamp=" + lastLamp + " fuelCap=" + lastFuelCap);
        }
    }

    private SharedPreferences prefs() { return getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    private Integer lastPano;
    private long panoPressStartMs;
    private boolean panoLongFired, panoPendingShort, panoSecondPress;
    private final Runnable panoLongCheck = new Runnable() {
        @Override public void run() {
            if (lastPano != null && lastPano != 0 && !panoLongFired) {
                panoLongFired = true;
                panoPendingShort = false;
                handler.removeCallbacks(panoPendingFire);
                log("panoramic button LONG press (" + LONG_PRESS_MS + "ms)");
                fireAction(prefs().getInt(KEY_PANO_LONG, 0), "panoramic long press");
            }
        }
    };
    private final Runnable panoPendingFire = new Runnable() {
        @Override public void run() {
            if (panoPendingShort) {
                panoPendingShort = false;
                log("panoramic button SHORT press (confirmed, no double)");
                fireAction(prefs().getInt(KEY_PANO_ACTION, 0), "panoramic short press");
            }
        }
    };

    private void onPanoramicValue(Integer value, String source) {
        Integer prev = lastPano;
        lastPano = value;
        if (prev == null) return;
        if (prev == 0 && value != 0) {
            panoPressStartMs = System.currentTimeMillis();
            panoLongFired = false;
            panoSecondPress = panoPendingShort;
            log("panoramic button down (" + source + ", value=" + value + ")");
            boolean hasLong = prefs().getInt(KEY_PANO_LONG, 0) != 0;
            boolean hasDouble = prefs().getInt(KEY_PANO_DOUBLE, 0) != 0;
            if (!hasLong && !hasDouble) {
                panoLongFired = true;
                fireAction(prefs().getInt(KEY_PANO_ACTION, 0), "panoramic short press");
            } else if (hasLong) {
                handler.removeCallbacks(panoLongCheck);
                handler.postDelayed(panoLongCheck, LONG_PRESS_MS);
            }
        } else if (prev != 0 && value == 0) {
            handler.removeCallbacks(panoLongCheck);
            long held = System.currentTimeMillis() - panoPressStartMs;
            log("panoramic button up (held " + held + "ms)");
            if (!panoLongFired) {
                if (held >= LONG_PRESS_MS) {
                    panoLongFired = true;
                    panoPendingShort = false;
                    handler.removeCallbacks(panoPendingFire);
                    fireAction(prefs().getInt(KEY_PANO_LONG, 0), "panoramic long press");
                } else if (prefs().getInt(KEY_PANO_DOUBLE, 0) == 0) {
                    fireAction(prefs().getInt(KEY_PANO_ACTION, 0), "panoramic short press");
                } else if (panoSecondPress && panoPendingShort) {
                    panoPendingShort = false;
                    handler.removeCallbacks(panoPendingFire);
                    log("panoramic button DOUBLE press");
                    fireAction(prefs().getInt(KEY_PANO_DOUBLE, 0), "panoramic double press");
                } else {
                    panoPendingShort = true;
                    handler.removeCallbacks(panoPendingFire);
                    handler.postDelayed(panoPendingFire, DOUBLE_WINDOW_MS);
                }
            }
            panoSecondPress = false;
        }
    }

    private CameraOverlay cameraOverlay;
    public void toggleCameraOverlay() {
        if (cameraOverlay == null) cameraOverlay = new CameraOverlay(this);
        cameraOverlay.toggle();
    }
    public void showCameraOverlay() {
        if (cameraOverlay == null) cameraOverlay = new CameraOverlay(this);
        cameraOverlay.show();
    }

    public void fireAction(final int action, final String why) {
        if (handler != null && Looper.myLooper() != handler.getLooper()) {
            handler.post(new Runnable() {
                @Override public void run() { fireAction(action, why); }
            });
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastFireMs < 600 && !"test".equals(why)) return;
        lastFireMs = now;
        log("action (" + why + "): " + (action >= 0 && action < ACTION_NAMES.length
                ? ACTION_NAMES[action] : "code " + action));
        switch (action) {
            case 1: openFuelFlap("star button " + why); break;
            case 2: toggleHeadlight(); break;
            case 3: toggleBool(Bridge.FN_APA_ONOFF, "Auto Parking (APA)"); break;
            case 4: cycleLevel(Bridge.FN_STEER_HEAT, "Steering wheel heater"); break;
            case 5: cycleLevel(Bridge.FN_DRIVER_SEAT_HEAT, "Driver seat heater"); break;
            case 6: cycleLevel(Bridge.FN_DRIVER_SEAT_VENT, "Driver seat ventilation"); break;
            case 7: toggleWindowLock(); break;
            case 8: toggleBool(Bridge.FN_FRONT_WIND_HEAT, "Windshield defrost"); break;
            case 9: toggleEnergyRecovery(); break;
            case 10: toggleCameraOverlay(); break;
            default: log("star " + why + " action = none, doing nothing");
        }
    }

    private void cycleLevel(int fn, String name) {
        if (bridge == null || !bridge.isConnected()) { log(name + ": not connected"); return; }
        Integer cur = bridge.getInt(fn);
        int next;
        if (cur == null || cur == 0) next = 3;
        else if (cur == 3) next = 2;
        else if (cur == 2) next = 1;
        else next = 0;
        log(name + ": " + cur + " -> " + next);
        lastIntendedFn = fn; lastIntendedValue = next; lastIntendedMs = System.currentTimeMillis();
        bridge.setInt(fn, next);
        showPopup(name + (next == 0 ? "  Off" : "  Level " + next));
    }

    private void toggleBool(int fn, String name) {
        if (bridge == null || !bridge.isConnected()) { log(name + ": not connected"); return; }
        Integer cur = bridge.getInt(fn);
        int next = (cur != null && cur != 0) ? 0 : 1;
        log(name + ": " + cur + " -> " + next);
        lastIntendedFn = fn; lastIntendedValue = next; lastIntendedMs = System.currentTimeMillis();
        bridge.setInt(fn, next);
        showPopup(name + (next == 1 ? "  On" : "  Off"));
    }

    private void toggleWindowLock() {
        if (bridge == null || !bridge.isConnected()) { log("window lock: not connected"); return; }
        Integer cur = bridge.getInt(Bridge.FN_DISABLE_PASSENGER_WND);
        log("passenger window lock: state=" + cur + ", sending toggle (1, OEM switch style)");
        lastIntendedFn = Bridge.FN_DISABLE_PASSENGER_WND;
        lastIntendedValue = (cur != null && cur != 0) ? 0 : 1;
        lastIntendedMs = System.currentTimeMillis();
        bridge.setInt(Bridge.FN_DISABLE_PASSENGER_WND, 1);
        showPopup("Passenger window lock toggled");
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                log("passenger window lock: state after=" + bridge.getInt(Bridge.FN_DISABLE_PASSENGER_WND));
            }
        }, 900);
    }

    // OEM: Low=20, Medium=50, High=80, Custom=<stored value> on FN_VCU_RGN_LEV_FB.
    // Custom state stored in Settings.Global settings_energy_recovery_combined
    // as "true,<value>" / "false,<value>".
    private void toggleEnergyRecovery() {
        if (bridge == null || !bridge.isConnected()) { log("energy recovery: not connected"); return; }
        Integer cur = bridge.getInt(Bridge.FN_VCU_RGN_LEV_FB);
        Integer lvl = bridge.getInt(Bridge.FN_ENERGY_RECOVERY_LEVEL);
        int custom = prefs().getInt(KEY_REGEN_CUSTOM, 100);
        if (custom < 20) custom = 20;
        if (custom > 100) custom = 100;
        int low = prefs().getInt(KEY_REGEN_LOW, 20);
        if (low < 0) low = 0;
        if (low > 100) low = 100;
        boolean toCustom = cur == null || cur != custom;
        int target = toCustom ? custom : low;
        log("energy recovery: VCU_RGN=" + cur + " LEVEL=" + lvl + " -> "
                + (toCustom ? "Custom " + custom : "Low " + low));
        try {
            boolean ok = Settings.Global.putString(getContentResolver(),
                    "settings_energy_recovery_combined", toCustom + "," + custom);
            log("energy recovery: saved combined=" + toCustom + "," + custom + " ok=" + ok);
        } catch (Exception e) {
            log("energy recovery: cannot save combined setting: " + e);
        }
        bridge.setInt(Bridge.FN_VCU_RGN_LEV_FB, target);
        showPopup("Energy recovery " + (toCustom ? "Custom " + custom : "Low " + low));
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                log("energy recovery: after VCU_RGN="
                        + bridge.getInt(Bridge.FN_VCU_RGN_LEV_FB)
                        + " LEVEL=" + bridge.getInt(Bridge.FN_ENERGY_RECOVERY_LEVEL));
            }
        }, 1000);
    }

    private View popupView;
    private void removePopup() {
        mainHandler.post(new Runnable() {
            @Override public void run() {
                if (popupView != null) {
                    try {
                        WindowManager wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
                        if (wm != null) wm.removeView(popupView);
                    } catch (Exception ignored) {}
                    popupView = null;
                }
            }
        });
    }
    private void launchPopupActivity(String mode, String msg) {
        try {
            Intent i = new Intent(this, PopupActivity.class);
            i.putExtra("mode", mode);
            i.putExtra("msg", msg);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            startActivity(i);
            log("popup activity launched: " + mode + " " + msg);
        } catch (Exception e) {
            log("popup activity failed: " + e);
        }
        try {
            NotificationManager nm = (NotificationManager)
                    getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(
                        "icf_popup", "ICF popup", NotificationManager.IMPORTANCE_HIGH);
                nm.createNotificationChannel(ch);
            }
            Intent i = new Intent(this, PopupActivity.class);
            i.putExtra("mode", mode);
            i.putExtra("msg", msg);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            android.app.PendingIntent pi = android.app.PendingIntent.getActivity(
                    this, mode.hashCode(), i,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT
                            | android.app.PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(this, "icf_popup")
                    : new Notification.Builder(this);
            Notification n = b.setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle("ICF")
                    .setContentText(msg)
                    .setFullScreenIntent(pi, true)
                    .setAutoCancel(true)
                    .build();
            nm.notify(2002, n);
            mainHandler.postDelayed(() -> {
                try { nm.cancel(2002); } catch (Exception ignored) {}
            }, "fuel".equals(mode) ? 15000 : 3000);
        } catch (Exception e) {
            log("popup notification failed: " + e);
        }
    }

    public void showPopup(final String msg) {
        // Popup setting controls all state confirmations: ON shows the
        // banner only (no duplicate toast), OFF shows neither. The toast
        // in the catch below stays as a fallback if the banner fails.
        if (!prefs().getBoolean(KEY_POPUP, true)) return;
        mainHandler.post(new Runnable() {
            @Override public void run() {
                if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(StarService.this)) {
                    log("popup: overlay not granted, using popup activity");
                    launchPopupActivity("banner", msg);
                    return;
                }
                try {
                    WindowManager wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
                    if (popupView != null) { try { wm.removeView(popupView); } catch (Exception ignored) {} }
                    final View banner = PopupDesign.banner(StarService.this, msg);
                    WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                            WindowManager.LayoutParams.WRAP_CONTENT,
                            WindowManager.LayoutParams.WRAP_CONTENT,
                            Build.VERSION.SDK_INT >= 26
                                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                                    : WindowManager.LayoutParams.TYPE_PHONE,
                            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                    | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                            PixelFormat.TRANSLUCENT);
                    lp.gravity = Gravity.TOP | Gravity.LEFT;
                    lp.x = PopupDesign.dp(StarService.this, 10);
                    lp.y = PopupDesign.dp(StarService.this, 10);
                    wm.addView(banner, lp);
                    popupView = banner;
                    log("popup shown: " + msg);
                    mainHandler.postDelayed(new Runnable() {
                        @Override public void run() {
                            PopupDesign.animateOut(banner,
                                    PopupDesign.isAnimatedDesign(StarService.this), () -> {
                                        try { wm.removeView(banner); } catch (Exception ignored) {}
                                        if (popupView == banner) popupView = null;
                                    });
                        }
                    }, 2600);
                } catch (Exception e) {
                    log("popup failed: " + e);
                    toast(msg);
                }
            }
        });
    }

    private View fuelPromptView;
    private final Runnable fuelPromptTimeout = new Runnable() {
        @Override public void run() { removeFuelPrompt(); }
    };
    private void removeFuelPrompt() { removeFuelPrompt(true); }
    private void removeFuelPrompt(boolean animate) {
        mainHandler.removeCallbacks(fuelPromptTimeout);
        if (fuelPromptView != null) {
            final View box = fuelPromptView;
            fuelPromptView = null;
            Runnable remove = () -> {
                try {
                    WindowManager wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
                    if (wm != null) wm.removeView(box);
                } catch (Exception ignored) {}
            };
            if (animate) {
                PopupDesign.animateOut(box, PopupDesign.isAnimatedDesign(this), remove);
            } else {
                remove.run();
            }
        }
    }
    public void showFuelPrompt() {
        mainHandler.post(new Runnable() {
            @Override public void run() {
                if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(StarService.this)) {
                    log("fuel prompt: overlay not granted, using popup activity");
                    launchPopupActivity("fuel", "Open fuel flap");
                    return;
                }
                try {
                    removeFuelPrompt(false);
                    final WindowManager wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
                    final View box = PopupDesign.fuelPrompt(StarService.this,
                            () -> {
                                removeFuelPrompt();
                                openFuelFlap("prompt button");
                            },
                            () -> removeFuelPrompt());
                    final WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                            WindowManager.LayoutParams.WRAP_CONTENT,
                            WindowManager.LayoutParams.WRAP_CONTENT,
                            Build.VERSION.SDK_INT >= 26
                                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                                    : WindowManager.LayoutParams.TYPE_PHONE,
                            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                            PixelFormat.TRANSLUCENT);
                    lp.gravity = Gravity.CENTER;
                    final float[] down = new float[4];
                    box.setOnTouchListener((v, e) -> {
                        if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                            down[0] = e.getRawX(); down[1] = e.getRawY();
                            down[2] = lp.x; down[3] = lp.y;
                            return true;
                        }
                        if (e.getAction() == android.view.MotionEvent.ACTION_MOVE) {
                            lp.x = (int) (down[2] + e.getRawX() - down[0]);
                            lp.y = (int) (down[3] + e.getRawY() - down[1]);
                            try { wm.updateViewLayout(box, lp); } catch (Exception ignored) {}
                            return true;
                        }
                        return false;
                    });
                    wm.addView(box, lp);
                    fuelPromptView = box;
                    log("fuel prompt shown (15s)");
                    mainHandler.postDelayed(fuelPromptTimeout, 15000);
                } catch (Exception e) {
                    log("fuel prompt failed: " + e);
                    toast("Open fuel flap?");
                }
            }
        });
    }

    private void maybeAutoFuel() {
        boolean prompt = prefs().getBoolean(KEY_FUEL_PROMPT, false);
        if (!prompt && !prefs().getBoolean(KEY_AUTO_PARK, false)) return;
        log("auto fuel on Park: scheduled");
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                Integer gear = bridge == null ? null : bridge.getInt(Bridge.FN_CURRENT_GEAR);
                if (gear != null && gear == Bridge.GEAR_PARK) {
                    if (prefs().getBoolean(KEY_FUEL_PROMPT, false)) showFuelPrompt();
                    else openFuelFlap("auto on Park");
                } else {
                    log("auto fuel on Park: cancelled, gear=" + gear);
                }
            }
        }, 800);
    }

    public void openFuelFlap(String why) {
        if (bridge == null || !bridge.isConnected()) { log("fuel flap (" + why + "): not connected"); return; }
        Integer gear = bridge.getInt(Bridge.FN_CURRENT_GEAR);
        if (gear == null || gear != Bridge.GEAR_PARK) {
            log("fuel flap (" + why + "): refused, gear=" + gear + " (needs P)");
            toast("Fuel flap: put car in P first");
            return;
        }
        log("opening fuel flap (" + why + ")");
        bridge.setInt(Bridge.FN_GASCAP_OPEN_REQ, 1);
        showPopup("Fuel flap opening");
    }

    public void toggleHeadlight() {
        if (bridge == null || !bridge.isConnected()) { log("headlight: not connected"); return; }
        Integer cur = bridge.getInt(Bridge.FN_HEADLAMP);
        if (cur == null) { log("headlight: cannot read current mode"); return; }
        if (cur == 0) {
            int restore = prefs().getInt(KEY_PREV_LAMP, 3);
            if (restore == 0) restore = 3;
            log("headlight Off -> " + lampName(restore));
            bridge.setInt(Bridge.FN_HEADLAMP, restore);
            showPopup("Headlight " + lampName(restore));
        } else {
            prefs().edit().putInt(KEY_PREV_LAMP, cur).apply();
            log("headlight " + lampName(cur) + " -> Off");
            bridge.setInt(Bridge.FN_HEADLAMP, 0);
            showPopup("Headlight Off");
        }
    }

    public Integer cachedValue(int fn) {
        java.util.List<long[]> h = fnHistory.get(fn);
        if (h == null || h.isEmpty()) return null;
        return (int) h.get(h.size() - 1)[1];
    }

    public String stateText() {
        Integer gear = lastGear;
        Integer lamp = lastLamp;
        Integer cap = lastFuelCap;
        Integer custom = lastCustom;
        return "connected=" + (bridge != null && bridge.isConnected())
                + " gear=" + gear + (gear != null && gear == Bridge.GEAR_PARK ? "(P)" : "")
                + " headlamp=" + lamp + "(" + lampName(lamp == null ? -1 : lamp) + ")"
                + " fuelCapSts=" + cap + " customBtn=" + custom;
    }

    public static String lampName(int v) {
        switch (v) {
            case 0: return "Off";
            case 1: return "Position";
            case 2: return "Low beam";
            case 3: return "Auto";
            default: return "?";
        }
    }

    private void toast(final String msg) {
        mainHandler.post(new Runnable() {
            @Override public void run() { Toast.makeText(StarService.this, msg, Toast.LENGTH_SHORT).show(); }
        });
    }

    private void startForegroundNotification() {
        String channelId = "starplus";
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(
                    new NotificationChannel(channelId, "ICF", NotificationManager.IMPORTANCE_LOW));
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, channelId)
                : new Notification.Builder(this);
        android.app.PendingIntent pi = android.app.PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class),
                android.app.PendingIntent.FLAG_UPDATE_CURRENT
                        | (Build.VERSION.SDK_INT >= 23
                                ? android.app.PendingIntent.FLAG_IMMUTABLE : 0));
        Notification n = b.setContentTitle("ICF - iCAUR Custom Feature")
                .setContentIntent(pi)
                .setOngoing(true)
                .setContentText("Listening for star button / Park")
                .setSmallIcon(android.R.drawable.star_on)
                .build();
        startForeground(1, n);
    }
}
