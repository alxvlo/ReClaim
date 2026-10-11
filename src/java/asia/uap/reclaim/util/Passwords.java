package asia.uap.reclaim.util;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** PBKDF2-HMAC-SHA256, stored as "iterations:base64salt:base64hash". JDK only. */
public final class Passwords {

    private static final int ITER = 210_000, SALT_BYTES = 16, KEY_BITS = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    private Passwords() {}

    public static String hash(String password) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        Base64.Encoder b64 = Base64.getEncoder();
        return ITER + ":" + b64.encodeToString(salt) + ":" + b64.encodeToString(derive(password, salt, ITER));
    }

    public static boolean verify(String password, String stored) {
        try {
            String[] parts = stored.split(":");
            int iterations = Integer.parseInt(parts[0]);
            // The hash can arrive in a client cookie, so its cost factor is not trusted: a forged huge one would pin a thread.
            if (iterations < 1 || iterations > ITER) return false;
            Base64.Decoder b64 = Base64.getDecoder();
            byte[] expected = b64.decode(parts[2]);
            byte[] actual = derive(password, b64.decode(parts[1]), iterations);
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
            return false; // malformed stored hash
        }
    }

    private static byte[] derive(String password, byte[] salt, int iterations) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
