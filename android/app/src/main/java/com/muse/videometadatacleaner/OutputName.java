package com.muse.videometadatacleaner;

/** Logika penamaan file hasil, dipisah agar mudah dites. */
public final class OutputName {
    private OutputName() {}

    /**
     * "liburan.mp4" -> "liburan-bersih.mp4"
     * "video.mov"   -> "video-bersih.mp4" (hasil remux selalu MP4)
     * null/kosong   -> "video-bersih.mp4"
     */
    public static String cleanName(String displayName) {
        String base = "video";
        if (displayName != null) {
            String name = displayName.trim();
            int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
            if (slash >= 0) name = name.substring(slash + 1);
            int dot = name.lastIndexOf('.');
            if (dot > 0) name = name.substring(0, dot);
            name = name.trim();
            if (!name.isEmpty()) base = name;
        }
        if (base.endsWith("-bersih")) return base + ".mp4";
        return base + "-bersih.mp4";
    }
}
