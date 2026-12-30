// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.util.concurrent.atomic.AtomicReference;

/**
 * One ticket per optional second reading. Keeps no references to text, audio, editor,
 * or callbacks. A skipped or detached check cannot finish a newer check, even for
 * the very same draft. UI changes are consumed on the main thread only.
 */
final class DraftCheck {
    static final class Ticket {
        private Ticket() {}
    }
    private final AtomicReference<Ticket> pending = new AtomicReference<>();

    Ticket begin() {
        Ticket ticket = new Ticket();
        pending.set(ticket);
        return ticket;
    }

    boolean current(Ticket ticket) {
        return ticket != null && pending.get() == ticket;
    }

    boolean checking() { return pending.get() != null; }

    boolean finish(Ticket ticket) {
        return ticket != null && pending.compareAndSet(ticket, null);
    }

    boolean cancel() { return pending.getAndSet(null) != null; }
}
