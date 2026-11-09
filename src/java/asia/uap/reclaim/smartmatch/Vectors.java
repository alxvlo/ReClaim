package asia.uap.reclaim.smartmatch;

import com.google.gson.Gson;

public final class Vectors {
    private static final Gson GSON = new Gson();
    private Vectors() {}

    public static float[] normalise(float[] v) {
        double n = 0; for (float x : v) n += x * x; n = Math.sqrt(n);
        if (n == 0) return v;
        float[] o = new float[v.length]; for (int i = 0; i < v.length; i++) o[i] = (float) (v[i] / n); return o;
    }
    /** Both inputs are unit length, so the dot product IS the cosine similarity. */
    public static double cosine(float[] a, float[] b) {
        if (a.length != b.length) throw new IllegalArgumentException("dimension mismatch: " + a.length + " vs " + b.length);
        double d = 0; for (int i = 0; i < a.length; i++) d += a[i] * b[i]; return d;
    }
    /** For the item_reports.embedding JSON column. */
    public static String toJson(float[] v) { return GSON.toJson(v); }
    public static float[] fromJson(String s) { return GSON.fromJson(s, float[].class); }
}
