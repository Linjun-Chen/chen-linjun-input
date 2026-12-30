// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

/** Identity available from the IME binding. Never persist field ids, names or editor text. */
final class DictationTarget {
    private final String app;
    private final int uid;
    private final int field;
    private final String name;

    DictationTarget(String app, int uid, int field, String name) {
        this.app = app;
        this.uid = uid;
        this.field = field;
        this.name = name;
    }

    boolean sameApp(String candidate, int boundUid) {
        return app != null && !app.isEmpty() && app.equals(candidate) && (uid < 0 || uid == boundUid);
    }

    boolean matches(String candidate, int boundUid, int id, String fieldName) {
        if (!sameApp(candidate, boundUid)) return false;
        if (field > 0 && field != id) return false;
        if (name != null && !name.isEmpty() && !name.equals(fieldName)) return false;
        // Web views sometimes expose no id at all. Returning to the IME can
        // display the preview but never commits a draft on focus or resume.
        return true;
    }
}
