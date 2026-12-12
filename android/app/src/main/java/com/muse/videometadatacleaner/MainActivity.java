package com.muse.videometadatacleaner;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Video Bersih — penghapus metadata video satu klik.
 *
 * Alur: ketuk PILIH VIDEO -> pilih video -> otomatis dibersihkan dan
 * disimpan ke Downloads/VideoBersih. Tanpa menu lain.
 *
 * Cara kerja: remux MediaExtractor + MediaMuxer. Track video/audio disalin
 * apa adanya (tanpa render ulang, kualitas tetap), sedangkan metadata
 * container (judul, komentar, lokasi, waktu, encoder, chapter) tidak ikut
 * ditulis ke file baru. Semua proses lokal di HP: tanpa internet, tanpa
 * login, tanpa iklan.
 */
public class MainActivity extends Activity {

    private static final int REQ_PICK_VIDEO = 1001;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private Button pickButton;
    private ProgressBar progressBar;
    private TextView statusView;
    private TextView resultView;
    private volatile boolean busy = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        int pad = dp(20);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.setBackgroundColor(0xFF101418);

        TextView title = new TextView(this);
        title.setText("Video Bersih");
        title.setTextSize(28);
        title.setTextColor(0xFFFFFFFF);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Penghapus metadata video satu klik");
        subtitle.setTextSize(15);
        subtitle.setTextColor(0xFFB0BEC5);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, dp(4), 0, dp(16));
        root.addView(subtitle);

        TextView info = new TextView(this);
        info.setText("Ketuk tombol di bawah, pilih video, selesai. Video langsung "
                + "dibersihkan dan disimpan ke folder Download/VideoBersih.\n\n"
                + "Yang dihapus: judul, komentar, lokasi, waktu, encoder, dan "
                + "metadata umum lainnya.\n"
                + "Isi gambar dan suara tidak diubah dan tidak render ulang, "
                + "jadi kualitas tetap sama.\n\n"
                + "Semua proses di HP ini saja. Tanpa internet, tanpa login, "
                + "tanpa iklan. Format yang didukung terutama MP4/MOV yang "
                + "bisa diremux Android.");
        info.setTextSize(15);
        info.setTextColor(0xFFECEFF1);
        info.setLineSpacing(0, 1.25f);
        root.addView(info);

        pickButton = new Button(this);
        pickButton.setText("PILIH VIDEO");
        pickButton.setTextSize(20);
        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(72));
        btnParams.topMargin = dp(24);
        pickButton.setLayoutParams(btnParams);
        pickButton.setOnClickListener(v -> pickVideo());
        root.addView(pickButton);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgress(0);
        LinearLayout.LayoutParams pbParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(10));
        pbParams.topMargin = dp(20);
        progressBar.setLayoutParams(pbParams);
        root.addView(progressBar);

        statusView = new TextView(this);
        statusView.setText("Siap. Belum ada video dipilih.");
        statusView.setTextSize(15);
        statusView.setTextColor(0xFFB0BEC5);
        statusView.setPadding(0, dp(12), 0, 0);
        root.addView(statusView);

        resultView = new TextView(this);
        resultView.setTextSize(15);
        resultView.setTextColor(0xFFA5D6A7);
        resultView.setPadding(0, dp(12), 0, 0);
        resultView.setLineSpacing(0, 1.25f);
        root.addView(resultView);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void pickVideo() {
        if (busy) return;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("video/*");
        try {
            startActivityForResult(intent, REQ_PICK_VIDEO);
        } catch (Exception e) {
            setStatus("Tidak ada aplikasi pemilih file di HP ini.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PICK_VIDEO) return;
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            setStatus("Pemilihan video dibatalkan.");
            return;
        }
        Uri uri = data.getData();
        busy = true;
        pickButton.setEnabled(false);
        resultView.setText("");
        setProgress(0);
        setStatus("Membersihkan metadata…");
        executor.execute(() -> {
            try {
                String message = cleanVideo(uri);
                mainHandler.post(() -> {
                    setProgress(100);
                    setStatus("Selesai.");
                    resultView.setText(message);
                    finishJob();
                });
            } catch (CleanException e) {
                mainHandler.post(() -> {
                    setProgress(0);
                    setStatus("Gagal: " + e.getMessage());
                    resultView.setText("");
                    finishJob();
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    setProgress(0);
                    setStatus("Gagal: " + safeMessage(e));
                    resultView.setText("");
                    finishJob();
                });
            }
        });
    }

    private void finishJob() {
        busy = false;
        pickButton.setEnabled(true);
    }

    private void setStatus(String text) {
        statusView.setText(text);
    }

    private void setProgress(int percent) {
        progressBar.setProgress(Math.max(0, Math.min(100, percent)));
    }

    private void postProgress(int percent, String status) {
        mainHandler.post(() -> {
            setProgress(percent);
            if (status != null) setStatus(status);
        });
    }

    private static String safeMessage(Exception e) {
        String m = e.getMessage();
        return (m == null || m.trim().isEmpty()) ? e.getClass().getSimpleName() : m;
    }

    private static final class CleanException extends Exception {
        CleanException(String message) { super(message); }
    }

    /** Membersihkan satu video. Mengembalikan pesan hasil untuk ditampilkan. */
    private String cleanVideo(Uri inputUri) throws Exception {
        String displayName = queryDisplayName(inputUri);
        long inputSize = querySize(inputUri);
        String outputName = OutputName.cleanName(displayName);

        // Perlu ruang untuk file sementara + salinan akhir di Downloads.
        if (inputSize > 0) {
            long free = freeBytes();
            if (free > 0 && free < inputSize * 2 + 10L * 1024 * 1024) {
                throw new CleanException("Ruang penyimpanan tidak cukup. "
                        + "Video ini " + formatSize(inputSize) + ", sisa ruang "
                        + formatSize(free) + ". Hapus file besar dulu, lalu coba lagi.");
            }
        }

        File temp = new File(getCacheDir(), "video-bersih-" + System.currentTimeMillis() + ".mp4");
        List<String> notes = new ArrayList<>();
        try {
            remux(inputUri, temp, notes);
            if (!temp.isFile() || temp.length() == 0) {
                throw new CleanException("Hasil kosong. Format video ini mungkin tidak didukung.");
            }
            postProgress(92, "Menyimpan ke Download/VideoBersih…");
            Uri saved = saveToDownloads(temp, outputName);
            StringBuilder sb = new StringBuilder();
            sb.append("Berhasil dibersihkan.\n");
            sb.append("File: ").append(outputName).append("\n");
            sb.append("Lokasi: Download/VideoBersih\n");
            sb.append("Ukuran hasil: ").append(formatSize(temp.length()));
            if (inputSize > 0) sb.append(" (asal ").append(formatSize(inputSize)).append(")");
            sb.append("\nMetadata umum sudah dihapus, isi video tidak diubah.");
            for (String note : notes) sb.append("\nCatatan: ").append(note);
            if (saved == null) sb.append("\nCatatan: lokasi persis tidak dilaporkan sistem.");
            return sb.toString();
        } finally {
            // File sementara selalu dibersihkan, berhasil atau gagal.
            if (temp.exists() && !temp.delete()) temp.deleteOnExit();
        }
    }

    /**
     * Remux tanpa render ulang. Hanya track video/audio yang disalin;
     * metadata container tidak pernah ditulis ke muxer.
     */
    private void remux(Uri inputUri, File tempOut, List<String> notes) throws Exception {
        MediaExtractor extractor = new MediaExtractor();
        MediaMuxer muxer = null;
        boolean muxerStarted = false;
        try {
            try {
                extractor.setDataSource(this, inputUri, null);
            } catch (IOException | RuntimeException e) {
                throw new CleanException("Video tidak bisa dibaca. File mungkin rusak "
                        + "atau formatnya tidak didukung Android.");
            }

            int trackCount = extractor.getTrackCount();
            if (trackCount == 0) {
                throw new CleanException("Tidak ada track video/audio di file ini.");
            }

            muxer = new MediaMuxer(tempOut.getAbsolutePath(),
                    MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);

            // Petakan track extractor -> track muxer.
            int[] muxerTrack = new int[trackCount];
            long durationUs = 0;
            int videoTracks = 0;
            int skippedTracks = 0;
            int maxInputSize = 1024 * 1024;
            int rotation = 0;

            for (int i = 0; i < trackCount; i++) {
                muxerTrack[i] = -1;
                MediaFormat format = extractor.getTrackFormat(i);
                String mime = format.getString(MediaFormat.KEY_MIME);
                if (mime == null) { skippedTracks++; continue; }
                boolean isVideo = mime.startsWith("video/");
                boolean isAudio = mime.startsWith("audio/");
                if (!isVideo && !isAudio) { skippedTracks++; continue; }

                if (format.containsKey(MediaFormat.KEY_DURATION)) {
                    durationUs = Math.max(durationUs, format.getLong(MediaFormat.KEY_DURATION));
                }
                if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                    maxInputSize = Math.max(maxInputSize,
                            format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE));
                }
                if (isVideo && format.containsKey("rotation-degrees")) {
                    try { rotation = format.getInteger("rotation-degrees"); }
                    catch (Exception ignored) { rotation = 0; }
                }

                // Buang kunci metadata dari format track sebelum ditulis.
                stripFormatMetadata(format);

                try {
                    muxerTrack[i] = muxer.addTrack(format);
                    extractor.selectTrack(i);
                    if (isVideo) videoTracks++;
                } catch (RuntimeException e) {
                    if (isVideo) {
                        throw new CleanException("Codec video " + mime + " tidak bisa "
                                + "diremux Android di HP ini. Coba video MP4 H.264/H.265 biasa.");
                    }
                    skippedTracks++;
                    notes.add("Track audio " + mime + " tidak didukung muxer Android, "
                            + "jadi tidak ikut disalin.");
                }
            }

            if (videoTracks == 0) {
                throw new CleanException("Tidak ada track video yang didukung di file ini.");
            }
            if (skippedTracks > 0) {
                notes.add(skippedTracks + " track non-video/audio (mis. subtitle) tidak disalin.");
            }
            if (rotation == 90 || rotation == 180 || rotation == 270) {
                try { muxer.setOrientationHint(rotation); } catch (Exception ignored) {}
            }

            muxer.start();
            muxerStarted = true;

            ByteBuffer buffer = ByteBuffer.allocate(maxInputSize);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            long lastPercent = -1;
            long samples = 0;

            while (true) {
                int trackIndex = extractor.getSampleTrackIndex();
                if (trackIndex < 0) break;
                if (muxerTrack[trackIndex] < 0) {
                    extractor.advance();
                    continue;
                }
                int sampleSize = extractor.getSampleSize() > Integer.MAX_VALUE
                        ? Integer.MAX_VALUE : (int) extractor.getSampleSize();
                if (sampleSize > buffer.capacity()) {
                    buffer = ByteBuffer.allocate(sampleSize);
                }
                buffer.clear();
                int read = extractor.readSampleData(buffer, 0);
                if (read < 0) break;
                long pts = extractor.getSampleTime();
                int flags = extractor.getSampleFlags();
                if ((flags & MediaExtractor.SAMPLE_FLAG_ENCRYPTED) != 0) {
                    throw new CleanException("Video ini terenkripsi/DRM, tidak bisa dibersihkan.");
                }
                info.offset = 0;
                info.size = read;
                info.presentationTimeUs = Math.max(0, pts);
                info.flags = (flags & MediaExtractor.SAMPLE_FLAG_SYNC) != 0
                        ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0;
                muxer.writeSampleData(muxerTrack[trackIndex], buffer, info);
                samples++;
                extractor.advance();

                if (durationUs > 0 && pts > 0) {
                    long percent = Math.min(90, pts * 90 / durationUs);
                    if (percent != lastPercent) {
                        lastPercent = percent;
                        postProgress((int) percent, "Membersihkan metadata… " + percent + "%");
                    }
                }
            }

            if (samples == 0) {
                throw new CleanException("Tidak ada isi video yang bisa disalin. "
                        + "Format ini mungkin tidak didukung.");
            }
        } finally {
            if (muxer != null) {
                if (muxerStarted) {
                    try { muxer.stop(); } catch (RuntimeException ignored) {}
                }
                try { muxer.release(); } catch (Exception ignored) {}
            }
            extractor.release();
        }
    }

    /** Hapus kunci metadata yang mungkin menempel di format track. */
    private static void stripFormatMetadata(MediaFormat format) {
        String[] keys = {
                MediaFormat.KEY_TITLE,
                "comment", "description", "encoder", "location",
                "creation-time", "date", "artist", "album", "composer",
                "genre", "copyright", "make", "model", "software",
        };
        for (String key : keys) {
            try {
                if (format.containsKey(key)) format.setString(key, null);
            } catch (Exception ignored) {
                // Kunci tidak bisa diubah di sebagian perangkat; abaikan.
            }
        }
    }

    /** Salin file sementara ke Downloads/VideoBersih lewat MediaStore. */
    private Uri saveToDownloads(File temp, String outputName) throws Exception {
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, outputName);
        values.put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.MediaColumns.RELATIVE_PATH,
                    Environment.DIRECTORY_DOWNLOADS + "/VideoBersih");
            values.put(MediaStore.MediaColumns.IS_PENDING, 1);
        }
        Uri collection = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                ? MediaStore.Downloads.EXTERNAL_CONTENT_URI
                : MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        Uri item = getContentResolver().insert(collection, values);
        if (item == null) {
            throw new CleanException("Tidak bisa membuat file di folder Download.");
        }
        boolean ok = false;
        try (FileInputStream in = new FileInputStream(temp);
             OutputStream out = getContentResolver().openOutputStream(item)) {
            if (out == null) throw new IOException("Output stream kosong");
            byte[] chunk = new byte[64 * 1024];
            int n;
            while ((n = in.read(chunk)) > 0) out.write(chunk, 0, n);
            out.flush();
            ok = true;
        } catch (IOException e) {
            throw new CleanException("Gagal menyimpan hasil ke Download: " + safeMessage(e));
        } finally {
            if (!ok) {
                try { getContentResolver().delete(item, null, null); }
                catch (Exception ignored) {}
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues done = new ContentValues();
            done.put(MediaStore.MediaColumns.IS_PENDING, 0);
            try { getContentResolver().update(item, done, null, null); }
            catch (Exception ignored) {}
        }
        return item;
    }

    private String queryDisplayName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) return c.getString(idx);
            }
        } catch (Exception ignored) {}
        return null;
    }

    private long querySize(Uri uri) {
        try (Cursor c = getContentResolver().query(uri,
                new String[]{OpenableColumns.SIZE}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.SIZE);
                if (idx >= 0 && !c.isNull(idx)) return c.getLong(idx);
            }
        } catch (Exception ignored) {}
        return -1;
    }

    private long freeBytes() {
        try {
            StatFs stat = new StatFs(getCacheDir().getAbsolutePath());
            return stat.getAvailableBytes();
        } catch (Exception e) {
            return -1;
        }
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb);
        return String.format(Locale.US, "%.2f GB", mb / 1024.0);
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
