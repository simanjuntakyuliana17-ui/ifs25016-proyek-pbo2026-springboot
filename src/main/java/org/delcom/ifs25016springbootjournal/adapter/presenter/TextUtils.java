package org.delcom.ifs25016springbootjournal.adapter.presenter;

/** Utilitas teks untuk tampilan. */
public final class TextUtils {

    private TextUtils() {
    }

    /** Merapikan spasi dan memotong di batas kata dengan "…". */
    public static String excerpt(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        String flat = text.replaceAll("\\s+", " ").trim();
        if (flat.length() <= maxLength) {
            return flat;
        }
        int cut = flat.lastIndexOf(' ', maxLength);
        if (cut < maxLength / 2) {
            cut = maxLength;
        }
        return flat.substring(0, cut).trim() + "…";
    }

    /** Jumlah kata (dipisah spasi). */
    public static int wordCount(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        return text.trim().split("\\s+").length;
    }
}
