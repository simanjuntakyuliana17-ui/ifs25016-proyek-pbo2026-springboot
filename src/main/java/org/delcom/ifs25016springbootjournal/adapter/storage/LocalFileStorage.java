package org.delcom.ifs25016springbootjournal.adapter.storage;

import org.delcom.ifs25016springbootjournal.domain.exception.DomainException;
import org.delcom.ifs25016springbootjournal.domain.exception.ValidationException;
import org.delcom.ifs25016springbootjournal.domain.port.IFileStorage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Menyimpan gambar di folder lokal. Memeriksa ekstensi, ukuran, dan tanda tangan (magic bytes) file. */
public class LocalFileStorage implements IFileStorage {

    private static final String PREFIX = "/uploads/";
    private static final Set<String> EXTENSIONS = Set.of("png", "jpg", "jpeg", "gif", "webp");

    private final Path root;
    private final long maxBytes;

    public LocalFileStorage(Path root, long maxBytes) {
        this.root = root.toAbsolutePath().normalize();
        this.maxBytes = maxBytes;
    }

    @Override
    public String storeImage(byte[] data, String originalName, String subDir) {
        if (data == null || data.length == 0) {
            throw new ValidationException("File kosong.");
        }
        if (data.length > maxBytes) {
            throw new ValidationException("Ukuran gambar maksimal " + Math.max(1, maxBytes / 1024 / 1024) + " MB.");
        }
        String ext = extension(originalName);
        if (!EXTENSIONS.contains(ext)) {
            throw new ValidationException("Format gambar harus PNG, JPG, GIF, atau WebP.");
        }
        if (!hasImageSignature(data)) {
            throw new ValidationException("Isi file bukan gambar yang valid.");
        }
        String dirName = subDir == null ? "" : subDir.replaceAll("[^a-zA-Z0-9_-]", "");
        if (dirName.isEmpty()) {
            dirName = "misc";
        }
        String fileName = UUID.randomUUID() + "." + (ext.equals("jpeg") ? "jpg" : ext);
        try {
            Path dir = root.resolve(dirName);
            Files.createDirectories(dir);
            Files.write(dir.resolve(fileName), data);
        } catch (IOException e) {
            throw new DomainException("Gagal menyimpan file. Coba lagi.", e);
        }
        return PREFIX + dirName + "/" + fileName;
    }

    @Override
    public void delete(String publicPath) {
        if (publicPath == null || !publicPath.startsWith(PREFIX)) {
            return;
        }
        Path target;
        try {
            target = root.resolve(publicPath.substring(PREFIX.length())).normalize();
        } catch (InvalidPathException e) {
            return; // nama file tidak sah menurut sistem operasi: tidak ada yang dihapus
        }
        if (!target.startsWith(root)) {
            return; // cegah path traversal
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException ignored) {
            // file yatim tidak menggagalkan operasi utama
        }
    }

    private static String extension(String name) {
        if (name == null) {
            return "";
        }
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static boolean hasImageSignature(byte[] d) {
        if (d.length < 12) {
            return false;
        }
        boolean png = (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G';
        boolean jpg = (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF;
        boolean gif = d[0] == 'G' && d[1] == 'I' && d[2] == 'F' && d[3] == '8';
        boolean webp = d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
                && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P';
        return png || jpg || gif || webp;
    }
}
