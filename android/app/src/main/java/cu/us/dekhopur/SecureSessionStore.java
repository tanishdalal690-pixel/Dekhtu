package cu.us.dekhopur;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

final class SecureSessionStore implements DekhopurApi.Store {
    private static final String ALIAS = "dekhopur.session.v1";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private final SharedPreferences storage;

    SecureSessionStore(Context context) {
        storage = context.getSharedPreferences("dekhopur_session", Context.MODE_PRIVATE);
    }

    @Override public String read() {
        String encoded = storage.getString("session", "");
        if (encoded.isEmpty()) return "";
        try {
            byte[] bytes = Base64.decode(encoded, Base64.NO_WRAP);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, bytes, 0, 12));
            return new String(cipher.doFinal(bytes, 12, bytes.length - 12), StandardCharsets.UTF_8);
        } catch (Exception invalid) {
            storage.edit().remove("session").apply();
            return "";
        }
    }

    @Override public void write(String value) {
        if (value.isEmpty()) {
            storage.edit().remove("session").apply();
            return;
        }
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key());
            byte[] iv = cipher.getIV();
            byte[] ciphertext = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
            byte[] bytes = Arrays.copyOf(iv, iv.length + ciphertext.length);
            System.arraycopy(ciphertext, 0, bytes, iv.length, ciphertext.length);
            storage.edit().putString("session", Base64.encodeToString(bytes, Base64.NO_WRAP)).apply();
        } catch (Exception unavailable) {
            storage.edit().remove("session").apply();
        }
    }

    private SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        SecretKey existing = (SecretKey) store.getKey(ALIAS, null);
        if (existing != null) return existing;
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build());
        return generator.generateKey();
    }
}
