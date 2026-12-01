// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Applies the shared formatter without opening a microphone or editing another application. */
public final class DictationPreview {
    public static void main(String[] args) throws IOException {
        String raw = new String(System.in.readAllBytes(), StandardCharsets.UTF_8);
        String formatted = DictationEditor.draft(raw, null, "", true).formatted;
        System.out.write(formatted.getBytes(StandardCharsets.UTF_8));
    }
}
