# Panduan dari HP

## Unggah
1. Di github.com buat repositori baru (centang "Add a README").
2. Add file > Upload files > pilih CaturAI.zip > Commit changes. Jangan diekstrak.
3. Add file > Create new file. Ketik nama: .github/workflows/build-apk.yml
   (huruf kecil, pakai titik di depan). Tempel isi file build-apk.yml, lalu Commit.

## Build
1. Tab Actions > Build APK > Run workflow.
2. Jika merah: buka job "build", buka langkah yang merah, salin baris yang diawali "e:" atau
   bagian "What went wrong", lalu kirim ke Claude.
3. Jika hijau: buka hasil run, bagian Artifacts, unduh catur-ai-debug (berupa zip), ekstrak.

## Pasang
1. Buka app-debug.apk, izinkan "Instal aplikasi tidak dikenal" untuk file manager.
2. Setelah terpasang, matikan lagi izin itu.
3. Build baru memakai kunci debug yang berbeda, jadi hapus aplikasi lama dulu sebelum
   memasang yang baru (model perlu diunggah ulang).

## Tes pertama
1. Main beberapa langkah dengan Evaluasi Bawaan.
2. Pengaturan AI & Model > Unggah Model .onnx > pilih model_catur.onnx.
3. Uji Diagnostik Model > cocokkan 3 skor dengan SEL 9 di Colab (selisih di bawah 0.001).

## Memperbarui kode
Hapus zip lama di repositori, unggah CaturAI.zip yang baru, lalu jalankan workflow lagi.
