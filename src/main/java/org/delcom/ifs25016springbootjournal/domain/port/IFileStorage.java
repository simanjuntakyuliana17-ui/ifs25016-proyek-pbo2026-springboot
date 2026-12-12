package org.delcom.ifs25016springbootjournal.domain.port;

/** Port penyimpanan file unggahan (foto profil). */
public interface IFileStorage {

    /**
     * Menyimpan gambar dan mengembalikan path publik (mis. "/uploads/profile/abc.png").
     *
     * @throws org.delcom.ifs25016springbootjournal.domain.exception.ValidationException bila bukan gambar
     *                                                                                    yang valid atau terlalu besar
     */
    String storeImage(byte[] data, String originalName, String subDir);

    /** Menghapus file berdasarkan path publik. Path di luar folder upload diabaikan. */
    void delete(String publicPath);
}
