# Video Bersih — Penghapus Metadata Video

APK Android satu klik untuk menghapus metadata video (judul, komentar,
lokasi, waktu, encoder, chapter) tanpa render ulang. Isi gambar dan suara
tidak diubah.

- Ketuk **PILIH VIDEO**, pilih video, hasil otomatis tersimpan ke
  `Download/VideoBersih` dengan nama `nama-bersih.mp4`.
- Remux lokal memakai MediaExtractor + MediaMuxer. Tanpa internet, tanpa
  login, tanpa iklan, tanpa izin storage luas.
- Format yang didukung terutama MP4/MOV yang bisa diremux Android
  (mis. H.264/H.265 + AAC). Codec yang tidak didukung diberi pesan jelas.
- Package `com.muse.videometadatacleaner`, minSdk 24, targetSdk 36.
