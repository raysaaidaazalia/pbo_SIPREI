# Upload Foto Produk ke Supabase

Dokumen ini menjelaskan konfigurasi dan alur upload foto dari form CRUD produk ke Supabase Storage.

## Alur upload

1. Form CRUD produk memilih file JPG/PNG dari komputer.
2. `FotoStorage.upload()` mengirim file ke bucket Storage melalui REST API Supabase.
3. Upload yang berhasil menghasilkan referensi seperti `supabase://foto-produk/<nama-file>`.
4. `Produk.save()` menyimpan referensi tersebut ke `public.produk.gambar_produk`.

Database tidak menyimpan isi file gambar; file berada di Storage dan tabel produk menyimpan nama bucket serta objeknya.

## Konfigurasi lokal

Aplikasi membaca konfigurasi dari file `supabase.properties`, bukan dari environment variable. File tersebut tidak dimasukkan Git.

1. membuat file  `supabase.properties`.
2. Isi `supabase.key` dengan Supabase publishable key (atau legacy anon key).
3. Pastikan nilai URL dan bucket sesuai dengan project Supabase dan bucket Storage:

```properties
supabase.url=https://<project-ref>.supabase.co
supabase.bucket=foto-produk
supabase.key=<publishable-key-atau-legacy-anon-key>
```

Jangan gunakan `service_role` atau secret key di aplikasi desktop. Aplikasi mencari file dari direktori kerja saat ini, direktori induknya (maksimal enam tingkat), dan subfolder `proyek-pbo`.

Jalankan aplikasi dari folder proyek Maven (`proyek-pbo`) atau pastikan file konfigurasi ada pada salah satu lokasi yang dicari.

## Policy Storage saat ini

Bucket yang digunakan adalah `foto-produk`. Policy yang dibuat melalui Supabase Dashboard mengizinkan operasi **INSERT** untuk role `anon`, dengan kondisi:

```sql
bucket_id = 'foto-produk'
```

Policy tersebut diperlukan karena aplikasi desktop mengunggah tanpa sesi login Supabase. Bucket public mengatur akses baca; izin upload tetap dikontrol oleh policy.

Policy `anon` berarti pengguna yang memiliki akses ke aplikasi dapat mengunggah ke bucket. Untuk penggunaan produksi, gunakan backend tepercaya atau Supabase Auth dengan policy yang membatasi admin. Hapus policy `anon` untuk operasi DELETE/UPDATE jika aplikasi tidak membutuhkannya.

## Batasan dan diagnostik

- Foto dibatasi maksimal 2 MB.
- Form memilih JPG/PNG; objek disimpan dengan ekstensi `.jpg` atau `.png`.
- Key dengan awalan `sb_publishable_` dikirim melalui header `apikey`; legacy anon JWT juga dikirim sebagai Bearer token.
- Secret/service-role key ditolak oleh uploader.
- Jika Storage menolak upload, aplikasi menampilkan status HTTP dan detail pesan dari Supabase. Error `new row violates row-level security policy` berarti policy tidak cocok dengan bucket, operasi, atau role yang digunakan.

## Perubahan kode

`FotoStorage.java` diubah untuk:

- Membaca URL, nama bucket, dan key dari `supabase.properties`.
- Menemukan file konfigurasi meskipun working directory berbeda dari folder proyek.
- Menggunakan format header yang sesuai untuk publishable key baru.
- Menolak secret/service-role key.
- Menampilkan detail respons error dari Supabase, bukan hanya kode HTTP.

File `.gitignore` mengecualikan `supabase.properties`; `supabase.properties.example` menyediakan format konfigurasi. Policy Storage dibuat di Supabase Dashboard dan bukan otomatis dibuat oleh kode Java.

## Validasi

Dari root repository, kompilasi proyek dapat dijalankan dengan:

```powershell
mvn -f .\proyek-pbo\pom.xml -q -DskipTests compile
```


JLabel addressError = errorLabel();

private static String validateAddress(String value) {
    String address = value.trim();

    if (address.isEmpty()) {
        return "Alamat wajib diisi.";
    }

    return address.length() <= 255
            ? ""
            : "Alamat maksimal 255 karakter.";
}


JTextField address = new JTextField(INPUT_COLUMNS);

validateText(address, addressError, Register::validateAddress);


addField(form, "Alamat", address, addressError);


private static String validateAddress(String value) {
    String address = value.trim();

    if (address.isEmpty()) {
        return "Alamat wajib diisi.";
    }

    if (address.length() < 10) {
        return "Alamat minimal 10 karakter.";
    }

    if (address.length() > 255) {
        return "Alamat maksimal 255 karakter.";
    }

    return "";
}


& showValidation(addressError, validateAddress(address.getText()))






add method


private static String validateAddress(String value) {
    String address = value.trim();

    if (address.isEmpty()) {
        return "Alamat wajib diisi.";
    }

    if (address.length() < 10) {
        return "Alamat minimal 10 karakter.";
    }

    if (address.length() > 255) {
        return "Alamat maksimal 255 karakter.";
    }

    return "";
}



email modiv


private static String validateEmail(String value) {
    String email = value.trim();

    if (email.isEmpty()) {
        return "";
    }

    if (!email.contains("@")) {
        return "Email harus mengandung simbol @.";
    }

    if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
        return "Format email tidak valid.";
    }

    if (email.length() > 150) {
        return "Email maksimal 150 karakter.";
    }

    return "";
}


showValidation(emailError,
        email.getText().trim().isEmpty()
                ? "Email wajib diisi."
                : validateEmail(email.getText()))


validate password(angka)
private static String validatePassword(char[] value, String label, boolean required) {
    try {
        if (value.length == 0) {
            return required ? label + " wajib diisi." : "";
        }
        if (value.length < 8) {
            return label + " minimal 8 karakter.";
        }
        if (value.length > 128) {
            return label + " maksimal 128 karakter.";
        }
        return "";
    } finally {
        Arrays.fill(value, '\0');
    }
}


delete validasi

del
if (value.length < 8) {
    return label + " minimal 8 karakter.";
}


private static String validatePassword(char[] value, String label, boolean required) {
    try {
        if (value.length == 0) {
            return required ? label + " wajib diisi." : "";
        }

        if (value.length > 128) {
            return label + " maksimal 128 karakter.";
        }

        boolean hasNumber = false;

        for (char character : value) {
            if (Character.isDigit(character)) {
                hasNumber = true;
                break;
            }
        }

        if (!hasNumber) {
            return label + " harus mengandung minimal satu angka.";
        }

        return "";
    } finally {
        Arrays.fill(value, '\0');
    }
}