// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.Map;

final class VoiceTermHistory {
    private static final String RECENT = "recent_term_suggestions";
    private static final String COUNTS = "term_usage";
    private static final int LIMIT = 20;

    static synchronized void suggestion(SharedPreferences prefs, String example) {
        if (example.isEmpty()) return;
        JSONArray previous = recent(prefs);
        JSONArray next = new JSONArray().put(example);
        for (int index = 0; index < previous.length() && next.length() < LIMIT; index++) {
            String entry = previous.optString(index);
            if (!entry.equals(example)) next.put(entry);
        }
        prefs.edit().putString(RECENT, next.toString()).apply();
    }

    static JSONArray recent(SharedPreferences prefs) {
        try {
            return new JSONArray(prefs.getString(RECENT, "[]"));
        } catch (JSONException error) {
            return new JSONArray();
        }
    }

    static JSONObject usage(SharedPreferences prefs) {
        try {
            return new JSONObject(prefs.getString(COUNTS, "{}"));
        } catch (JSONException error) {
            return new JSONObject();
        }
    }

    static synchronized void applied(SharedPreferences prefs, String raw, String rules) {
        Map<String, Integer> matched = DictationEditor.termMatches(raw, rules);
        if (matched.isEmpty()) return;
        JSONObject previous = usage(prefs);
        JSONObject next = new JSONObject();
        long now = System.currentTimeMillis();
        try {
            for (String source : DictationEditor.parseTerms(rules).keySet()) {
                JSONObject entry = previous.optJSONObject(source);
                int count = matched.getOrDefault(source, 0);
                if (count > 0) {
                    long total = (entry == null ? 0 : entry.optLong("hits")) + count;
                    entry = new JSONObject().put("hits", total).put("last", now);
                }
                if (entry != null) next.put(source, entry);
            }
            prefs.edit().putString(COUNTS, next.toString()).apply();
        } catch (JSONException ignored) {
            // JSON fields are finite primitive values.
        }
    }

    static void clearSuggestions(SharedPreferences prefs) { prefs.edit().remove(RECENT).apply(); }
}
