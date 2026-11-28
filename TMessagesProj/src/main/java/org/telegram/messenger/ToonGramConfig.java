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
}
