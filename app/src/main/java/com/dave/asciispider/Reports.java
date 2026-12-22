package com.dave.asciispider;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.util.JsonReader;
import android.util.JsonToken;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.util.Arrays;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

final class Reports {
    private static final SpiderStats.Counter[] COUNTERS = SpiderStats.Counter.values();
    private static final Executor FILE_IO = Executors.newSingleThreadExecutor();
    private static final int IMPORT_STATS = 3401;
    private static final int MAX_IMPORT_BYTES = 32 * 1024;
    private static final String MIME_JSON = "application/json";
    private static final String STATS = "stats";
    private static final String DIAGNOSTICS = "diagnostics";

    private Reports() { }

    static String summary(Context c) {
        long[] totals = SpiderStats.counters(c);
        NumberFormat numbers = NumberFormat.getIntegerInstance();
        StringBuilder result = new StringBuilder();
        for (SpiderStats.Counter counter : COUNTERS) {
            if (result.length() > 0) result.append('\n');
            long value = totals[counter.ordinal()];
            result.append(counter.label).append("  ");
            result.append(counter == SpiderStats.Counter.TIME ? duration(numbers, value) : numbers.format(value));
        }
        return result.toString();
    }

    static void reset(Activity a, Runnable refreshed) {
        new AlertDialog.Builder(a)
                .setTitle("Reset lifetime statistics?")
                .setMessage("This clears all lifetime counts and visible time. Your settings and current animation will be kept.")
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Reset stats", (dialog, which) -> {
                    SpiderStats.reset(a);
                    refreshed.run();
                })
                .show();
    }

    static void share(Activity a, boolean diagnostics) {
        Context app = a.getApplicationContext();
        String kind = diagnostics ? DIAGNOSTICS : STATS;
        String title = diagnostics ? "Share diagnostics" : "Share statistics";
        FILE_IO.execute(() -> {
            Uri uri;
            try {
                JSONObject report = report(app, kind);
                // Only this cache subdirectory is eligible for a temporary read grant.
                File directory = new File(app.getCacheDir(), "reports");
                if (!directory.mkdirs() && !directory.isDirectory()) {
                    throw new IOException("Report directory unavailable");
                }
                File file = File.createTempFile("ascii-spider-" + kind + "-", ".json", directory);
                try (FileOutputStream output = new FileOutputStream(file)) {
                    output.write(report.toString(2).getBytes(StandardCharsets.UTF_8));
                }
                uri = FileProvider.getUriForFile(app, app.getPackageName() + ".files", file);
            } catch (IOException | JSONException | PackageManager.NameNotFoundException
                     | IllegalArgumentException | SecurityException error) {
                a.runOnUiThread(() -> message(a, title, "The JSON report could not be created."));
                return;
            }
            a.runOnUiThread(() -> {
                if (!canShow(a)) return;
                Intent send = new Intent(Intent.ACTION_SEND)
                        .setType(MIME_JSON)
                        .putExtra(Intent.EXTRA_STREAM, uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                send.setClipData(ClipData.newRawUri(title, uri));
                try {
                    a.startActivity(Intent.createChooser(send, title));
                } catch (ActivityNotFoundException error) {
                    message(a, title, "Sharing is unavailable on this device.");
                }
            });
        });
    }

    static void chooseImport(Activity a) {
        Intent open = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES,
                        new String[] {MIME_JSON, "text/plain", "application/octet-stream"});
        try {
            a.startActivityForResult(open, IMPORT_STATS);
        } catch (ActivityNotFoundException error) {
            message(a, "Import statistics", "The system file picker is unavailable.");
        }
    }

    static void onResult(Activity a, int requestCode, int resultCode, Intent data, Runnable refreshed) {
        if (requestCode != IMPORT_STATS || resultCode != Activity.RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null || !"content".equals(uri.getScheme())) {
            message(a, "Import statistics", "Choose a statistics export from the system file picker.");
            return;
        }
        Context app = a.getApplicationContext();
        FILE_IO.execute(() -> {
            long[] imported;
            try {
                imported = readStats(app, uri);
            } catch (IOException | IllegalArgumentException | IllegalStateException | SecurityException error) {
                a.runOnUiThread(() -> message(a, "Import statistics",
                        "Choose a readable ASCII Spider statistics export of 32 KB or less."));
                return;
            }
            a.runOnUiThread(() -> confirmImport(a, imported, refreshed));
        });
    }

    private static JSONObject report(Context app, String kind)
            throws JSONException, PackageManager.NameNotFoundException {
        long[] totals = SpiderStats.counters(app);
        JSONObject counters = new JSONObject();
        for (SpiderStats.Counter counter : COUNTERS) counters.put(counter.key, totals[counter.ordinal()]);
        JSONObject result = new JSONObject()
                .put("app", app.getPackageName())
                .put("kind", kind)
                .put("schemaVersion", 1)
                .put("counters", counters);
        if (!DIAGNOSTICS.equals(kind)) return result;

        PackageInfo pkg = app.getPackageManager().getPackageInfo(app.getPackageName(), 0);
        long versionCode = Build.VERSION.SDK_INT >= 28 ? pkg.getLongVersionCode() : pkg.versionCode;
        SpiderStats.Measurements measured = SpiderStats.measurements();
        JSONObject timings = new JSONObject()
                .put("samples", measured.samples())
                .put("p50", measuredValue(measured.p50()))
                .put("p95", measuredValue(measured.p95()))
                .put("simMs", measuredValue(measured.simMs()))
                .put("renderMs", measuredValue(measured.renderMs()))
                .put("redrawFps", measuredValue(measured.redrawFps()));
        return result
                .put("versionName", pkg.versionName)
                .put("versionCode", versionCode)
                .put("device", Build.MODEL)
                .put("android", Build.VERSION.RELEASE)
                .put("engine", "java")
                .put("coverage", "Recent applied draws in this process. Timings in milliseconds, redraw rate across visible surfaces.")
                .put("measurements", timings)
                .put("frames", totals[SpiderStats.Counter.FRAMES.ordinal()])
                .put("resolution", size(measured.resolution()))
                .put("innerScreen", size(measured.innerScreen()))
                .put("coverScreen", size(measured.coverScreen()))
                .put("settings", Prefs.describe(app));
    }

    private static Object measuredValue(double value) {
        return Double.isFinite(value) ? value : JSONObject.NULL;
    }

    private static Object size(SpiderStats.Size size) {
        return size == null ? JSONObject.NULL : new JSONArray().put(size.width()).put(size.height());
    }

    private static long[] readStats(Context app, Uri uri) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (InputStream input = app.getContentResolver().openInputStream(uri)) {
            if (input == null) throw new IOException("Empty input stream");
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (bytes.size() + count > MAX_IMPORT_BYTES) throw new IOException("File too large");
                bytes.write(buffer, 0, count);
            }
        }
        try (JsonReader reader = new JsonReader(new InputStreamReader(new ByteArrayInputStream(bytes.toByteArray()),
                StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)))) {
            String appId = null;
            String kind = null;
            long version = -1;
            long[] counters = null;
            reader.beginObject();
            while (reader.hasNext()) {
                String name = reader.nextName();
                switch (name) {
                    case "app" -> {
                        if (appId != null || reader.peek() != JsonToken.STRING) throw invalid();
                        appId = reader.nextString();
                    }
                    case "kind" -> {
                        if (kind != null || reader.peek() != JsonToken.STRING) throw invalid();
                        kind = reader.nextString();
                    }
                    case "schemaVersion" -> {
                        if (version != -1) throw invalid();
                        version = integer(reader);
                    }
                    case "counters" -> {
                        if (counters != null) throw invalid();
                        counters = readCounters(reader);
                    }
                    default -> throw invalid();
                }
            }
            reader.endObject();
            if (reader.peek() != JsonToken.END_DOCUMENT || version != 1 || counters == null
                    || !app.getPackageName().equals(appId) || !STATS.equals(kind)) throw invalid();
            return counters;
        }
    }

    private static long[] readCounters(JsonReader reader) throws IOException {
        long[] imported = new long[COUNTERS.length];
        Arrays.fill(imported, -1L);
        reader.beginObject();
        while (reader.hasNext()) {
            String key = reader.nextName();
            int index = counterIndex(key);
            if (imported[index] >= 0) throw invalid();
            imported[index] = integer(reader);
        }
        reader.endObject();
        for (long value : imported) {
            if (value < 0) throw invalid();
        }
        return imported;
    }

    private static int counterIndex(String key) throws IOException {
        for (SpiderStats.Counter counter : COUNTERS) {
            if (counter.key.equals(key)) return counter.ordinal();
        }
        throw invalid();
    }

    private static long integer(JsonReader reader) throws IOException {
        if (reader.peek() != JsonToken.NUMBER) throw invalid();
        String value = reader.nextString();
        if (!value.matches("0|[1-9][0-9]{0,18}")) throw invalid();
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException error) {
            throw invalid();
        }
    }

    private static IOException invalid() {
        return new IOException("Invalid statistics report");
    }

    private static void confirmImport(Activity a, long[] imported, Runnable refreshed) {
        if (!canShow(a)) return;
        long[] current = SpiderStats.counters(a);
        NumberFormat numbers = NumberFormat.getIntegerInstance();
        StringBuilder changes = new StringBuilder();
        for (SpiderStats.Counter counter : COUNTERS) {
            int index = counter.ordinal();
            if (imported[index] > current[index]) {
                String units = counter == SpiderStats.Counter.TIME ? " ms" : "";
                changes.append('\n').append(counter.label).append("  ")
                        .append(numbers.format(current[index])).append(units).append(" → ")
                        .append(numbers.format(imported[index])).append(units);
            }
        }
        if (changes.length() == 0) {
            message(a, "Import statistics", "Your current statistics are already at least as high as this export.");
            return;
        }
        new AlertDialog.Builder(a)
                .setTitle("Merge lifetime statistics?")
                .setMessage("Each statistic keeps the higher value.\n" + changes)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Merge stats", (dialog, which) -> {
                    SpiderStats.merge(a, imported);
                    refreshed.run();
                })
                .show();
    }

    private static String duration(NumberFormat numbers, long millis) {
        long seconds = millis / 1000L;
        long hours = seconds / 3600L;
        long minutes = (seconds / 60L) % 60L;
        String prefix = hours > 0 ? numbers.format(hours) + " h " : "";
        if (hours > 0 || minutes > 0) prefix += numbers.format(minutes) + " min ";
        return prefix + numbers.format(seconds % 60L) + " s";
    }

    private static boolean canShow(Activity a) {
        return !a.isFinishing() && !a.isDestroyed();
    }

    private static void message(Activity a, String title, String body) {
        if (!canShow(a)) return;
        new AlertDialog.Builder(a).setTitle(title).setMessage(body)
                .setPositiveButton(android.R.string.ok, null).show();
    }
}
