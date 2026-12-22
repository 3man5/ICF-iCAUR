package dev.icarv27.starplus;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;
import android.util.Log;

public class Bridge {
    public static final int FN_HEADLAMP = 40993;
    public static final int FN_CURRENT_GEAR = 41302;
    public static final int FN_CUSTOM_BUTTON = 41408;
    public static final int FN_GASCAP_OPEN_REQ = 41460;
    public static final int FN_FUEL_CAP_STS = 42023;
    // OEM star-button functions
    public static final int FN_APA_ONOFF = 42128;
    public static final int FN_STEER_HEAT = 41419;
    public static final int FN_DRIVER_SEAT_HEAT = 41055;
    public static final int FN_DRIVER_SEAT_VENT = 41410;
    public static final int FN_DISABLE_PASSENGER_WND = 40969;
    public static final int FN_FRONT_WIND_HEAT = 41616;
    public static final int FN_VCU_RGN_LEV_FB = 41001;
    public static final int FN_ENERGY_RECOVERY_LEVEL = 41003;
    public static final int GEAR_PARK = 4;
    // Button Explorer diagnostic: other vehicle button signals
    public static final int[] EXPLORER_IDS = {
            41378, 41379, 41391, 41392, 41393,
            41833, 41840, 41841, 41842, 41843, 41844, 41845, 41846, 41847, 41848,
            42106, 42107, 42108, 42109, 42273};
    public static final String[] EXPLORER_NAMES = {
            "L_WHEEL_TOGGLE_LEFT", "R_WHEEL_TOGGLE_RIGHT", "SWITCH_STS",
            "L_WHEEL_PRESS", "R_WHEEL_PRESS",
            "L_SCROLL_UP", "L_SCROLL_DOWN", "L_TOGGLE_LEFT", "L_TOGGLE_RIGHT",
            "L_PRESS2", "R_SCROLL_UP", "R_SCROLL_DOWN", "R_TOGGLE_LEFT",
            "R_TOGGLE_RIGHT", "R_PRESS2",
            "WHEEL_PRESS", "VOICE_BTN", "PANORAMIC_540_BTN",
            "CLUSTER_PAGE_BTN", "HW_KEY_SWC"};
    public static String explorerName(int fn) {
        for (int i = 0; i < EXPLORER_IDS.length; i++)
            if (EXPLORER_IDS[i] == fn) return EXPLORER_NAMES[i];
        return null;
    }

    public interface Listener {
        void onValue(int functionId, Integer value, String source);
        void onLog(String msg);
    }

    private final Context ctx;
    private final Listener listener;
    private volatile IBinder vehicle;
    private volatile boolean bound;
    private final IBinder.DeathRecipient deathRecipient = new IBinder.DeathRecipient() {
        @Override public void binderDied() {
            vehicle = null;
            listener.onLog("vehicle_service binder died, waiting for reconnect");
        }
    };
    private final int[] watchIds = buildWatchIds();
    private static int[] buildWatchIds() {
        int[] base = {FN_CUSTOM_BUTTON, FN_CURRENT_GEAR, FN_HEADLAMP, FN_FUEL_CAP_STS,
                FN_APA_ONOFF, FN_STEER_HEAT, FN_DRIVER_SEAT_HEAT, FN_DRIVER_SEAT_VENT,
                FN_DISABLE_PASSENGER_WND, FN_FRONT_WIND_HEAT, FN_VCU_RGN_LEV_FB,
                FN_ENERGY_RECOVERY_LEVEL};
        int[] all = new int[base.length + EXPLORER_IDS.length];
        System.arraycopy(base, 0, all, 0, base.length);
        System.arraycopy(EXPLORER_IDS, 0, all, base.length, EXPLORER_IDS.length);
        return all;
    }

    private final Binder callback = new Binder() {
        @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
            if (code == 1598968902) {
                if (reply != null) reply.writeString("com.landmark.adapter.lib.vehicle.IVehicleCallback");
                return true;
            }
            if (code < 1 || code > 3) {
                try { return super.onTransact(code, data, reply, flags); }
                catch (Exception e) { return false; }
            }
            try {
                data.enforceInterface("com.landmark.adapter.lib.vehicle.IVehicleCallback");
                if (data.readInt() != 0) {
                    int fn = data.readInt();
                    data.readInt(); // area
                    data.readInt(); // status
                    String cls = data.readString();
                    Object v = null;
                    if (cls != null) {
                        if ("java.lang.String".equals(cls)) {
                            byte[] b = data.createByteArray();
                            v = b == null ? null : new String(b, "UTF-8");
                        } else if ("[B".equals(cls)) {
                            v = data.createByteArray();
                        } else {
                            v = data.readValue(getClass().getClassLoader());
                        }
                    }
                    Integer iv = (v instanceof Number) ? Integer.valueOf(((Number) v).intValue()) : null;
                    listener.onValue(fn, iv, "cb" + code);
                }
            } catch (Throwable t) {
                listener.onLog("callback parse error: " + t);
            }
            if (code != 2 && reply != null) reply.writeNoException();
            return true;
        }
    };

    private final ServiceConnection conn = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder service) {
            listener.onLog("adapter service connected");
            try {
                vehicle = getManager(service, "vehicle_service");
                if (vehicle != null) {
                    try { vehicle.linkToDeath(deathRecipient, 0); } catch (Throwable ignored) {}
                }
                listener.onLog("vehicle_service binder: " + (vehicle != null));
                if (vehicle != null) {
                    for (int id : watchIds) {
                        try { registerCallback(id); listener.onLog("registered callback " + id); }
                        catch (Throwable t) { listener.onLog("register " + id + " failed: " + t); }
                    }
                    for (int id : watchIds) {
                        Integer v = getInt(id);
                        listener.onValue(id, v, "initial");
                    }
                }
            } catch (Throwable t) {
                listener.onLog("connect error: " + t);
            }
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            vehicle = null;
            listener.onLog("adapter service disconnected");
        }
    };

    public Bridge(Context ctx, Listener listener) {
        this.ctx = ctx.getApplicationContext();
        this.listener = listener;
    }

    public void start() {
        if (bound) return;
        Intent i = new Intent();
        i.setComponent(new ComponentName("com.landmark.adapter.service",
                "com.landmark.adapter.service.AdapterApiService"));
        try {
            bound = ctx.bindService(i, conn, Context.BIND_AUTO_CREATE);
            listener.onLog("bindService returned " + bound);
        } catch (Throwable t) {
            listener.onLog("bind error: " + t);
        }
    }

    public void stop() {
        IBinder v = vehicle;
        if (v != null) {
            try { v.unlinkToDeath(deathRecipient, 0); } catch (Throwable ignored) {}
        }
        if (bound) {
            try { ctx.unbindService(conn); } catch (Throwable ignored) {}
            bound = false;
        }
        vehicle = null;
    }

    public boolean isConnected() { return vehicle != null; }

    private IBinder getManager(IBinder adapter, String name) throws Exception {
        Parcel data = Parcel.obtain(), reply = Parcel.obtain();
        try {
            data.writeInterfaceToken("com.landmark.adapter.lib.IAdapterApi");
            data.writeString(name);
            if (!adapter.transact(1, data, reply, 0)) throw new IllegalStateException("getManager transact false");
            reply.readException();
            return reply.readStrongBinder();
        } finally { data.recycle(); reply.recycle(); }
    }

    private void registerCallback(int id) throws Exception {
        Parcel data = Parcel.obtain(), reply = Parcel.obtain();
        try {
            data.writeInterfaceToken("com.landmark.adapter.lib.vehicle.IVehicle");
            data.writeInt(id);
            data.writeStrongBinder(callback);
            if (!vehicle.transact(5, data, reply, 0)) throw new IllegalStateException("register transact false");
            reply.readException();
        } finally { data.recycle(); reply.recycle(); }
    }

    public Integer getInt(int id) {
        IBinder v = vehicle;
        if (v == null) return null;
        Parcel data = Parcel.obtain(), reply = Parcel.obtain();
        try {
            data.writeInterfaceToken("com.landmark.adapter.lib.vehicle.IVehicle");
            data.writeInt(id);
            if (!v.transact(3, data, reply, 0)) return null;
            reply.readException();
            if (reply.readInt() == 0) return null;
            reply.readInt(); // functionId
            reply.readInt(); // area
            reply.readInt(); // status
            String cls = reply.readString();
            if (cls == null) return null;
            Object val;
            if ("java.lang.String".equals(cls)) {
                byte[] b = reply.createByteArray();
                val = b == null ? null : new String(b, "UTF-8");
            } else if ("[B".equals(cls)) {
                val = reply.createByteArray();
            } else {
                val = reply.readValue(getClass().getClassLoader());
            }
            return (val instanceof Number) ? Integer.valueOf(((Number) val).intValue()) : null;
        } catch (Throwable t) {
            Log.w("StarPlus", "getInt " + id, t);
            return null;
        } finally { data.recycle(); reply.recycle(); }
    }

    public boolean setInt(int id, int value) {
        IBinder v = vehicle;
        if (v == null) { listener.onLog("set " + id + "=" + value + " failed: not connected"); return false; }
        Parcel data = Parcel.obtain(), reply = Parcel.obtain();
        try {
            data.writeInterfaceToken("com.landmark.adapter.lib.vehicle.IVehicle");
            data.writeInt(1); // typed object present
            data.writeInt(id);
            data.writeInt(0); // area
            data.writeInt(0); // status
            Integer boxed = Integer.valueOf(value);
            data.writeString(boxed.getClass().getName());
            data.writeValue(boxed);
            if (!v.transact(7, data, reply, 0)) throw new IllegalStateException("set transact false");
            reply.readException();
            listener.onLog("set " + id + "=" + value + " OK");
            return true;
        } catch (Throwable t) {
            listener.onLog("set " + id + "=" + value + " error: " + t);
            return false;
        } finally { data.recycle(); reply.recycle(); }
    }
}
