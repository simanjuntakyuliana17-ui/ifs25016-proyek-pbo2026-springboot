# RefleksiKu — Journal / Mood Tracker with AI

Jurnal harian reflektif dengan analisis emosi berbasis AI. Proyek akhir PBO 2026
(`ifs25016-proyek-pbo2026-springboot-journal`).

Java 25 · Spring Boot 4.1.2 · Vaadin 25.3.4 · JDBC murni ke PostgreSQL · BCrypt · AI lewat API OpenAI-compatible.

## Fitur

- **Autentikasi**: register, login, logout; role `ADMIN` dan `USER`; rute dijaga (`/login`, `/register` publik; `/users` khusus admin).
- **Jurnal**: tulis, ubah, hapus, lihat. Setiap pengguna hanya bisa mengakses jurnalnya sendiri (semua query memakai `user_id`).
- **AI Mood Detection**: Bahagia, Tenang, Netral, Cemas, Sedih, Marah + **skor 1–5**, keyakinan, kata kunci, faktor pemicu, dan paragraf penjelasan ("Analisis AI: Cemas, skor 2 dari 5"). AI menyimpulkan suasana hati dari konteks walau jurnal tidak menyebut emosi. Hasil **disimpan di DB** (`content_hash`), tidak dianalisis ulang selama teks tidak berubah.
- **AI Reflection**: refleksi spesifik, pertanyaan untuk dipikirkan, satu langkah kecil, dan kalimat penguat. Analisis dan refleksi dihasilkan dalam **satu panggilan** AI. Bukan diagnosis medis.
- **Grafik tren mood** (7/14/30/90 hari), hari terbaik/terberat, pola per hari dalam seminggu.
- **Streak & pengingat menulis** (banner di Beranda + notifikasi browser, jam diatur di Profil).
- **Tag & kategori jurnal** serta filter kategori/tag di halaman Jurnal.
- **Faktor pemicu (triggers)**: pilih sendiri atau terdeteksi AI; statistik pemicu di halaman Tren mood.
- **Year in Pixels**: satu kotak per hari, warna sesuai mood, klik untuk membuka jurnal.
- **Kotak P3K Emosional**: teknik pertolongan pertama per mood, panduan napas, pesan penghiburan AI, dan koleksi pribadi (kata, kenangan, lagu, orang).
- **Ekspor jurnal**: CSV (aman dari formula injection), JSON, Markdown, dengan rentang tanggal.
- **Sidebar** berisi menu bergrup, tombol tulis cepat, kartu streak, dan kalimat penyemangat harian.
- **AI Weekly Summary**: ringkasan Senin–Minggu, sorotan, saran; disimpan per minggu (`source_hash`).
- **Mood Filter**: mood, rentang tanggal, kata kunci, urutan; "muat lebih banyak".
- **Dashboard**: total jurnal, jurnal minggu ini, streak, mood dominan 30 hari, grafik perubahan mood 14 hari, statistik mood, kartu ringkasan mingguan, jurnal terbaru.
- **Tema warna mengikuti mood** terbaru pengguna (6 palet, transisi halus).
- **Profil**: nama, password, foto (upload, hapus, zoom 1.0x ↔ 1.8x).
- **Admin**: daftar pengguna, ubah role, hapus akun (isi jurnal pengguna lain tidak dapat dilihat admin).
- Loading indicator, validasi form, notifikasi, dialog konfirmasi, empty state.

Tanpa `OPENAI_KEY`, aplikasi memakai mesin empatik lokal (`LexiconJournalAiService`): mengenali tema (tugas menumpuk, liburan, kurang tidur, keluarga, dll.), menyimpulkan mood dari konteks, dan mengutip kalimatmu. Hasilnya cukup baik, tetapi **kualitas bahasa terbaik datang dari model AI sungguhan**: isi `OPENAI_KEY` (OpenAI, OpenRouter, Groq, Ollama, dsb.).

**Upgrade dari versi sebelumnya**: kolom baru ditambahkan otomatis saat start lewat `ALTER TABLE ... ADD COLUMN IF NOT EXISTS`. Jurnal lama bisa dianalisis ulang lewat tombol "Analisis ulang" untuk mendapat skor, pemicu, dan refleksi baru.

## Menjalankan

1. Pasang JDK 25, Maven 3.9+, PostgreSQL.
2. Buat database:
   ```sql
   CREATE DATABASE proyek_pbo2026_journal;
   ```
3. Salin `.env.example` menjadi `.env`, lalu isi `DB_*`, `OPENAI_*` (opsional), dan ganti `ROOT_PASSWORD`.
4. Jalankan:
   ```bash
   mvn spring-boot:run
   ```
   atau di IntelliJ IDEA: buka folder proyek sebagai Maven project, jalankan `App`.
5. Buka http://localhost:8080. Akun pemilik web: `ROOT_USERNAME` / `ROOT_PASSWORD` (bawaan `admin` / `admin`, **ganti sebelum deploy publik**).

Tabel dibuat otomatis dari `src/main/resources/db/schema.sql` saat start. Isi `APP_SEED_DEMO=true` untuk akun `demo` / `demo12345` berisi 7 jurnal contoh.

Maven Wrapper belum disertakan (tidak bisa dibuat tanpa akses internet). Buat dengan `mvn wrapper:wrapper`.

Build produksi (frontend Vaadin dibundel): `mvn clean verify -Pproduction`.

## Konfigurasi AI (`.env`)

| Variabel | Contoh |
|---|---|
| `OPENAI_ENDPOINT` | `https://api.openai.com/v1` (atau endpoint kompatibel lain) |
| `OPENAI_KEY` | kunci API; kosong = analisis lokal |
| `OPENAI_MODEL` | `gpt-4o-mini` |
| `OPENAI_TIMEOUT` | detik |

Prompt meminta JSON saja; parser menoleransi pagar markdown. Teks jurnal dikirim ke layanan AI yang Anda atur saat dianalisis (UI memberi tahu pengguna).

## Arsitektur

```
domain/      entity, exception, model, repository (IRepository<T,ID> generik), port
usecase/     Auth, Journal, WeeklySummary, Dashboard, Profile, Admin
adapter/     ai, presenter, repository/{jdbc,inmemory}, storage
framework/   auth (AuthSession, RouteGuard, BCrypt), view (Vaadin), startup
config/      AppConfig (composition root), WebConfig
```

Dependency Rule: `domain ← usecase ← adapter/framework`. `domain` tidak mengimpor Spring/Vaadin/JDBC.

## Pengujian

```bash
mvn clean verify
```

Unit test mencakup entity, use case (repository in-memory), adapter AI (parser, prompt, fallback), presenter, storage, `DotEnv`, dan repository JDBC di H2 (`MODE=PostgreSQL`). JaCoCo mewajibkan 100% (INSTRUCTION, BRANCH, LINE, METHOD, CLASS) untuk kode di luar `framework/view|auth|startup`, `config`, dan `App`. Laporan: `target/site/jacoco/index.html`. Untuk eksperimen: `-Djacoco.minimum=0.8`.

CI/CD: `Jenkinsfile` (8 stage), `sonar-project.properties`, Trivy. Variabel Delcom (`URL_REDEPLOY`, `URL_PROGRESS`, `DEPLOY_TOKEN`, `WEBSITE_ID`, `ARTIFACT_URL`) diisi dari Detail Website; format panggilan deploy di stage 8 perlu disesuaikan dengan dokumentasi Delcom.

## Keterbatasan yang diketahui

- Tidak ada UI test (Karibu) dan tidak ada throttle login; session id tidak dirotasi saat login.
- Hasil analisis mood tersimpan langsung (bukan preview-lalu-simpan seperti contoh Generate AI di dokumen tugas).
- `uploads/` bersifat sementara di Delcom; data utama ada di PostgreSQL.
