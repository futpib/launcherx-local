package local.launcherx.patch;

import android.content.pm.PackageInfo;
import android.system.ErrnoException;
import android.system.Os;
import android.system.StructStat;
import java.util.Arrays;

/** Identify the complete installed APK set without parsing its executable code. */
final class InstallationIdentity {
    static String read(PackageInfo info) throws ErrnoException {
        StringBuilder identity = new StringBuilder();
        append(identity, info.packageName);
        identity.append(info.applicationInfo.uid).append(':').append(info.getLongVersionCode())
                .append(':').append(info.lastUpdateTime).append(':');
        file(identity, info.applicationInfo.sourceDir);
        String[] splits = info.applicationInfo.splitSourceDirs;
        if (splits != null) {
            splits = splits.clone();
            Arrays.sort(splits);
            for (String split : splits) file(identity, split);
        }
        return identity.toString();
    }

    private static void append(StringBuilder identity, String value) {
        identity.append(value.length()).append(':').append(value).append(':');
    }

    private static void file(StringBuilder identity, String path) throws ErrnoException {
        StructStat file = Os.stat(path);
        append(identity, path);
        identity.append(file.st_dev).append(':').append(file.st_ino).append(':')
                .append(file.st_size).append(':').append(file.st_mtime).append(':').append(file.st_ctime).append(':');
    }
}
