package local.launcherx.patch;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;

/** Only the verified owner-user Google launcher may ask this app to inject a key. */
public final class KeyActionProvider extends ContentProvider {
    private String keyHost;
    private String verifiedIdentity;

    @Override public boolean onCreate() { return true; }

    private synchronized void request(String operation, int code) throws Exception {
        if (keyHost == null || "prepare".equals(operation)) {
            keyHost = null;
            for (String host : new String[] {XiaomiRemote.PACKAGE, "android"}) {
                try {
                    String reply = HookRequest.call(getContext(), new Intent(KeyInjection.ACTION)
                            .setPackage(host).putExtra("operation", "prepare").putExtra("code", code));
                    if ("OK".equals(reply)) {
                        keyHost = host;
                        break;
                    }
                } catch (Exception ignored) {}
            }
            if (keyHost == null) throw new IllegalStateException(
                    "Select TV service (Xiaomi) or System Framework in LSPosed, then reboot");
        }
        if ("send".equals(operation)) {
            String reply = HookRequest.call(getContext(), new Intent(KeyInjection.ACTION)
                    .setPackage(keyHost).putExtra("operation", "send").putExtra("code", code));
            if (!"OK".equals(reply)) throw new IllegalStateException(reply);
        }
    }

    private synchronized void authorize(int caller) throws Exception {
        PackageInfo info = getContext().getPackageManager().getPackageInfo(Compatibility.TARGET, 0);
        if (caller / 100000 != 0 || caller != info.applicationInfo.uid) {
            throw new SecurityException("Only Google TV may use this key service");
        }
        String identity = identity(info);
        if (!identity.equals(verifiedIdentity)) {
            long started = SystemClock.uptimeMillis();
            SharedPreferences verification = getContext().getSharedPreferences("key_action_verification", 0);
            boolean reused = identity.equals(verification.getString("installation", null));
            if (!reused) {
                // Only a completed verification of this exact launcher/module pair can be reused.
                verification.edit().remove("installation").commit();
                Compatibility.verify(getContext());
            }
            if (!identity.equals(identity(getContext().getPackageManager().getPackageInfo(Compatibility.TARGET, 0)))) {
                throw new SecurityException("Installation changed during key-action verification");
            }
            if (!reused && !verification.edit().putString("installation", identity).commit()) {
                Log.w("LauncherXLocal", "Could not persist key-action caller verification");
            }
            verifiedIdentity = identity;
            Log.i("LauncherXLocal", (reused ? "Reused" : "Verified") + " key-action caller installation; elapsed_ms="
                    + (SystemClock.uptimeMillis() - started));
        }
    }

    private String identity(PackageInfo launcher) throws Exception {
        PackageInfo module = getContext().getPackageManager().getPackageInfo(getContext().getPackageName(), 0);
        return "1:" + InstallationIdentity.read(launcher) + ":" + InstallationIdentity.read(module);
    }

    @Override public Bundle call(String method, String argument, Bundle extras) {
        long started = SystemClock.uptimeMillis();
        int caller = Binder.getCallingUid();
        try {
            authorize(caller);
        } catch (SecurityException error) {
            throw error;
        } catch (Exception error) {
            throw new SecurityException("Unsupported Google TV caller", error);
        }
        if (!"prepare".equals(method) && !"send".equals(method)) {
            throw new IllegalArgumentException("Unknown key service operation");
        }
        int code = KeyActions.parse(argument == null ? "" : argument);
        long authorized = SystemClock.uptimeMillis();
        long identity = Binder.clearCallingIdentity();
        Bundle result = new Bundle();
        try {
            request(method, code);
            result.putBoolean("ok", true);
        } catch (Exception error) {
            result.putString("error", error.getMessage());
        } finally {
            Binder.restoreCallingIdentity(identity);
            Log.i("LauncherXLocal", "Key request: operation=" + method + " code=" + code
                    + " authorization_ms=" + (authorized - started)
                    + " delivery_ms=" + (SystemClock.uptimeMillis() - authorized)
                    + " total_ms=" + (SystemClock.uptimeMillis() - started)
                    + " ok=" + result.getBoolean("ok"));
        }
        return result;
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        throw new UnsupportedOperationException();
    }
    @Override public String getType(Uri uri) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String selection, String[] args) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) {
        throw new UnsupportedOperationException();
    }
}
