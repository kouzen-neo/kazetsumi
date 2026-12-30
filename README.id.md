<div align="center">
  <img src="docs/assets/app_icon.png" width="100" alt="Logo Kazetsumi" />
  <h1>Kazetsumi</h1>

  <p>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache_2.0-blue.svg?style=for-the-badge" alt="License: Apache 2.0"></a>
    <a href="https://github.com/kouzen-neo/kazetsumi/releases"><img src="https://img.shields.io/github/v/release/kouzen-neo/kazetsumi?style=for-the-badge&color=7CC4FF" alt="Latest release"></a>
    <a href="https://developer.android.com"><img src="https://img.shields.io/badge/Android-API%2026%2B-3DDC84.svg?style=for-the-badge&logo=android&logoColor=white" alt="Android 8.0+"></a>
    <a href="https://github.com/mikf/gallery-dl"><img src="https://img.shields.io/badge/gallery--dl-1.32.23-14213D.svg?style=for-the-badge" alt="gallery-dl 1.32.23"></a>
    <a href="https://www.python.org/downloads/android/"><img src="https://img.shields.io/badge/Python-3.14-3776AB.svg?style=for-the-badge&logo=python&logoColor=white" alt="Python 3.14"></a>
    <a href="https://developer.android.com/compose"><img src="https://img.shields.io/badge/Jetpack_Compose-Material_3_Expressive-7CC4FF.svg?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose"></a>
  </p>

  <p>
    <a href="README.md"><img src="https://img.shields.io/badge/EN-6e7681.svg?style=for-the-badge" alt="English"></a>
    <a href="README.id.md"><img src="https://img.shields.io/badge/ID-0078D4.svg?style=for-the-badge" alt="Bahasa Indonesia"></a>
  </p>
</div>

Kazetsumi adalah aplikasi Android untuk mengunduh manga, dibangun di atas
[gallery-dl](https://github.com/mikf/gallery-dl). Jelajahi situs manga secara native, buka situs
lain di browser bawaan, unduh chapter di latar belakang, lalu baca tanpa internet.

<p align="center">
  <img src="docs/screenshots/library.webp" width="24%" alt="Library">
  <img src="docs/screenshots/browse.webp" width="24%" alt="Browse">
  <img src="docs/screenshots/downloads.webp" width="24%" alt="Downloads">
  <img src="docs/screenshots/browser.webp" width="24%" alt="Browser">
  <br>
  <sub>Library · Browse · Downloads · Browser</sub>
</p>

---

## Fitur

- **Browse native**: daftar populer, terbaru, pencarian, serta filter status dan genre.
  Sumbernya berupa source pack bertanda tangan yang bisa diperbarui tanpa versi aplikasi baru.
- **Browser bawaan untuk situs lain**: tombol Download muncul di setiap halaman yang didukung
  gallery-dl. Ada tab, saran alamat untuk situs yang didukung, halaman awal berisi situs manga
  populer, dan pemblokir iklan dengan daftar filter AdGuard (diunduh saat aplikasi berjalan).
- **Unduhan di latar belakang**: antrean dengan notifikasi, tombol coba ulang (Retry) per item,
  dan pilihan jumlah unduhan paralel (1–3) yang melanjutkan unduhan setelah terputus. Bisa disimpan
  sebagai kumpulan gambar, satu file PDF (kualitas Original / Balanced / Compact), atau satu file
  CBZ per chapter (agar halaman tidak memenuhi galeri) di `Download/Kazetsumi` (atau folder milik
  aplikasi).
- **Library dan pembaca**: manga yang diunduh dan di-bookmark dalam grid sampul dengan pencarian,
  pengurutan, filter, kategori (Reading, Completed, dan buatan sendiri), pull-to-refresh dan cek chapter
  baru otomatis di latar belakang, tanggal rilis chapter, penanda sudah/belum dibaca, pembaca
  dengan mode Webtoon, Paged RTL (manga), dan Paged LTR lengkap dengan zoom, brightness,
  keep-screen-on, lanjut halaman terakhir, serta navigasi chapter sebelumnya/berikutnya untuk
  gambar lokal, PDF, CBZ, dan chapter online.
- **Satu halaman per manga**: semua chapter beserta status unduhannya, baik dibuka dari Browse,
  Library, maupun Updates. Ketuk chapter untuk membaca (online atau hasil unduhan), tekan lama untuk
  memilih.
- **Updates**: chapter baru dari manga yang di-bookmark, terbaru di atas, siap dibaca atau diunduh.
- **Simpan sebagai PDF atau CBZ**: satu chapter, beberapa berkas, atau beberapa chapter dalam satu
  berkas, ke lokasi mana pun yang dipilih di file manager.
- **Lanjut baca dengan cepat**: tombol Continue reading, tandai chapter sebelumnya sudah dibaca,
  unduh chapter belum dibaca berikutnya, unduh otomatis chapter baru (opsional), ganti halaman
  dengan tombol volume, mode baca yang diingat per manga, dan penanda In library di Browse.
- **Backup dan restore**: Library, progres baca, dan pengaturan dalam satu file JSON.
- **Tambahan Library dan pembaca**: tampilan list, urutan chapter dan
  sembunyikan yang sudah dibaca, geser untuk aksi, info halaman/jam/baterai, warna latar dan
  pemangkas tepi halaman, tekan lama halaman untuk bagikan, simpan, atau jadikan sampul, hapus
  setelah dibaca, ukuran penyimpanan, dan statistik.
- **Tambahan Downloads dan Browse**: Pause/Resume semua dan Start now, riwayat pencarian, Recently
  viewed, cari di semua source, dan shortcut di ikon aplikasi.
- **Bagikan halaman**: mengirim halaman chapter ke aplikasi lain, atau langsung ke
  [Kazeko](https://kazeko.kouzen.my.id) untuk diterjemahkan kalau sudah terpasang.
- **Situs yang diblokir**: DNS-over-HTTPS untuk unduhan, dan sebagai cadangan untuk halaman yang
  gagal dimuat.
- **Update engine**: More > Download engine memasang gallery-dl terbaru dari PyPI, memeriksa
  SHA-256-nya, dan kembali ke versi lama kalau gagal berjalan.
- **Tampilan**: Material 3 Expressive, warna monokrom atau mengikuti wallpaper, terang, gelap,
  dan hitam pekat.

## Unduh

Ambil APK dari [Releases](https://github.com/kouzen-neo/kazetsumi/releases): `arm64-v8a` untuk
kebanyakan HP. Lalu pasang sumber Browse di aplikasi: More > Sources > Check for updates.
Perubahan tiap versi: [CHANGELOG.md](CHANGELOG.md).

---

## Cara kerja

gallery-dl ditulis dengan Python. Aplikasi membawa CPython resmi untuk Android dari python.org
dan menjalankan gallery-dl sebagai **proses terpisah**: `libkzpy.so` adalah launcher kecil yang
dibangun dengan NDK, dan `kazetsumi_engine` adalah pembungkus yang melaporkan progres sebagai
baris JSON.

```
app (Kotlin, Compose)  --ProcessBuilder-->  libkzpy.so -m kazetsumi_engine <command> <url>
                       <--JSON lines-------   gallery-dl (unchanged)
```

Detail: [`docs/architecture.md`](docs/architecture.md). Aturan UI: [`docs/design.md`](docs/design.md).

### Source pack

Build release tidak membawa sumber Browse. Sumbernya datang dari repositori
[`kazetsumi-sources`](https://github.com/Notko-dump/kazetsumi-sources) (submodule git di sini)
sebagai paket `.kzs` bertanda tangan. Aplikasi mengunduh paket terbaru dari rilis repositori itu
(More, Sources), memeriksa tanda tangan ECDSA-nya, menolak paket untuk `SOURCE_API_VERSION` lain,
lalu memuatnya dengan `DexClassLoader`. Untuk menambah situs, lihat README `kazetsumi-sources`.

---

## Build

Butuh JDK 21, Python 3.14, dan Android SDK (platform 37, build-tools 37.0.0, NDK 26.3). Perintah
lengkapnya ada di [README bahasa Inggris](README.md#build). `nix develop` (Nix flake) atau `Dockerfile` sudah
menyediakan semuanya. Untuk berkontribusi, lihat [CONTRIBUTING.md](CONTRIBUTING.md).

---

## Dukungan

<a href="https://ko-fi.com/kouzenakashi"><img src="https://ko-fi.com/img/githubbutton_sm.svg" height="36" alt="Dukung di Ko-fi"></a>
<a href="https://github.com/kouzen-neo/kouzen-neo/blob/main/images/qris.png"><img src="https://raw.githubusercontent.com/kouzen-neo/kouzen-neo/main/images/qris-button.png" height="36" alt="Dukung dengan QRIS"></a>

## Lisensi

- gallery-dl: GPL-2.0-only, oleh Mike Fährmann. Disertakan tanpa diubah sebagai program terpisah.
- `engine/` (pembungkus dan launcher): GPL-2.0-only, karena mengimpor gallery-dl.
- CPython: PSF License. requests, urllib3, idna, certifi, charset-normalizer: lisensi permisif
  masing-masing.
- Font Google Sans Flex dan ikon aplikasi (dari JetBrains Mono): SIL Open Font License 1.1.
- Aplikasi Android: Apache License 2.0, lihat [LICENSE](LICENSE).
