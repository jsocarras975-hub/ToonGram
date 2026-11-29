package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import java.util.HashSet;
import java.util.Set;

/**
 * ToonGram: persistent settings for fork features (ghost mode, sticker/GIF
 * confirmation, keyword filter, fake PIN). Stored in its own
 * SharedPreferences file so it never collides with upstream config.
 */
public class ToonGramConfig {

    private static final String PREFS_NAME = "toongram_settings";

    private static SharedPreferences prefs;

    private static SharedPreferences getPrefs() {
        if (prefs == null) {
            prefs = ApplicationLoader.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        }
        return prefs;
    }

    // ---- Ghost mode (item 1) ----

    public static boolean isGhostMode() {
        return getPrefs().getBoolean("ghost_mode", false);
    }

    public static void setGhostMode(boolean enabled) {
        getPrefs().edit().putBoolean("ghost_mode", enabled).apply();
    }

    // ---- Sticker / GIF send confirmation (item 2) ----

    public static boolean isStickerConfirm() {
        return getPrefs().getBoolean("sticker_confirm", true);
    }

    public static void setStickerConfirm(boolean enabled) {
        getPrefs().edit().putBoolean("sticker_confirm", enabled).apply();
    }

    // ---- Keyword filter (item 4) ----

    /** Raw comma-separated keyword list as entered by the user. */
    public static String getKeywordsRaw() {
        return getPrefs().getString("filter_keywords", "");
    }

    public static void setKeywordsRaw(String raw) {
        getPrefs().edit().putString("filter_keywords", raw == null ? "" : raw).apply();
        cachedKeywords = null;
    }

    private static Set<String> cachedKeywords;

    /** Parsed, lower-cased keyword set. Empty when the filter is off. */
    public static Set<String> getKeywords() {
        if (cachedKeywords == null) {
            cachedKeywords = new HashSet<>();
            String raw = getKeywordsRaw();
            if (!TextUtils.isEmpty(raw)) {
                for (String part : raw.split(",")) {
                    String word = part.trim().toLowerCase();
                    if (!word.isEmpty()) {
                        cachedKeywords.add(word);
                    }
                }
            }
        }
        return cachedKeywords;
    }

    public static boolean isKeywordFilterEnabled() {
        return !getKeywords().isEmpty();
    }

    /** True when the text contains any filter keyword (case-insensitive). */
    public static boolean matchesKeywordFilter(CharSequence text) {
        if (text == null) {
            return false;
        }
        Set<String> keywords = getKeywords();
        if (keywords.isEmpty()) {
            return false;
        }
        String lower = text.toString().toLowerCase();
        for (String keyword : keywords) {
            if (lower.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    // ---- Anti-delete (item 7) ----

    public static boolean isAntiDelete() {
        return getPrefs().getBoolean("anti_delete", false);
    }

    public static void setAntiDelete(boolean enabled) {
        getPrefs().edit().putBoolean("anti_delete", enabled).apply();
    }

    // ---- Fake PIN (item 8) ----

    /** SHA-256 hex of the fake PIN, or null when no fake PIN is set. */
    public static String getFakePinHash() {
        return getPrefs().getString("fake_pin_hash", null);
    }

    public static void setFakePinHash(String hash) {
        if (hash == null) {
            getPrefs().edit().remove("fake_pin_hash").remove("fake_pin_account").apply();
        } else {
            getPrefs().edit().putString("fake_pin_hash", hash).apply();
        }
    }

    /** Account slot the fake PIN unlocks into. -1 = not chosen yet. */
    public static int getFakePinAccount() {
        return getPrefs().getInt("fake_pin_account", -1);
    }

    public static void setFakePinAccount(int account) {
        getPrefs().edit().putInt("fake_pin_account", account).apply();
    }

    public static boolean hasFakePin() {
        return getFakePinHash() != null && getFakePinAccount() >= 0;
    }

    /**
     * Sets (or replaces) the fake PIN and its target account slot. The PIN is
     * stored as a salted SHA-256 (salt|pin|salt), the same scheme SharedConfig
     * uses for the real passcode - never in plain text.
     */
    public static void setFakePin(String pin, int account) {
        byte[] salt = new byte[16];
        Utilities.random.nextBytes(salt);
        getPrefs().edit()
                .putString("fake_pin_salt", android.util.Base64.encodeToString(salt, android.util.Base64.NO_WRAP))
                .putString("fake_pin_hash", hashPin(salt, pin))
                .putInt("fake_pin_account", account)
                .apply();
    }

    public static void clearFakePin() {
        getPrefs().edit().remove("fake_pin_hash").remove("fake_pin_salt").remove("fake_pin_account").apply();
    }

    public static boolean checkFakePin(String pin) {
        String hash = getFakePinHash();
        String saltBase64 = getPrefs().getString("fake_pin_salt", null);
        if (hash == null || saltBase64 == null || pin == null) {
            return false;
        }
        try {
            byte[] salt = android.util.Base64.decode(saltBase64, android.util.Base64.NO_WRAP);
            return hash.equals(hashPin(salt, pin));
        } catch (Exception e) {
            return false;
        }
    }

    private static String hashPin(byte[] salt, String pin) {
        byte[] pinBytes = pin.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] bytes = new byte[32 + pinBytes.length];
        System.arraycopy(salt, 0, bytes, 0, 16);
        System.arraycopy(pinBytes, 0, bytes, 16, pinBytes.length);
        System.arraycopy(salt, 0, bytes, pinBytes.length + 16, 16);
        return Utilities.bytesToHex(Utilities.computeSHA256(bytes, 0, bytes.length));
    }
}
