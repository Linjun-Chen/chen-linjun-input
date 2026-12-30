// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified.choice;

import android.content.Context;
import com.osfans.trime.core.CandidateProto;
import com.osfans.trime.core.Rime;
import com.osfans.trime.unified.OnDevicePerformance;
import java.io.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** One local model per process. No queued text, disk cache, microphone, network or editor data.
 * The worker can only return a slot. Rime alone owns selection and is called on its own thread.
 * A late result is discarded before the candidate strip is emitted. */
public final class LocalChoice {
    interface Source { InputStream open(String name) throws IOException; }
    private static final ExecutorService worker=Executors.newSingleThreadExecutor(r -> {
        Thread t=new Thread(r,"LocalSentenceChoice"); t.setDaemon(true); return t;
    });
    private static final AtomicBoolean busy=new AtomicBoolean();
    private static final AtomicBoolean starting=new AtomicBoolean();
    private static volatile ChoiceModel model;
    private static volatile InitialsBeam initials;
    private static volatile boolean failed;
    private static volatile Object editor;
    // Bounded even when the local runtime is busy. Late inferences never repaint a menu.
    private static final int BUDGET_MS=28;

    // A full 9–12 character reading has a larger inference tree. The shorter
    // layouts and initials keep the original limit. Never accept a late result.
    static int inferenceBudget(int syllables) {
        return syllables >= 9 && syllables <= 12 ? BUDGET_MS + 8 : BUDGET_MS;
    }

    private LocalChoice() {}

    static int sentenceEvent(int slot) {
        if (slot < 2 || slot > 7) throw new IllegalArgumentException("Invalid sentence index");
        return (1 << 30) | ((slot + 8) << 4);
    }

    public static void startEditor(Context context,boolean enabled) {
        setActive(enabled);
        if(!enabled || model!=null || failed || !starting.compareAndSet(false,true)) return;
        Context app=context.getApplicationContext();
        worker.execute(() -> {
            try {
                Source assets=name -> app.getAssets().open("choice/"+name);
                Runtime heap=Runtime.getRuntime();
                long spare=heap.maxMemory()-(heap.totalMemory()-heap.freeMemory());
                if(spare >= 64L*1024*1024 && OnDevicePerformance.isFast(app)) {
                    assets=prefetch(assets,ForkJoinPool.commonPool());
                }
                load(assets);
                if (spare >= 64L * 1024 * 1024) {
                    try (InputStream stream = app.getAssets().open(InitialsBeam.ASSET)) {
                        loadInitials(stream);
                    } catch (IOException | RuntimeException | OutOfMemoryError unavailable) {
                        // A low-memory device or an updated table can still score full spellings.
                        initials = null;
                    }
                }
            }
            catch(Exception | LinkageError | OutOfMemoryError unavailable) { failed=true; }
            finally { starting.set(false); }
        });
    }
    static void setActive(boolean enabled) { editor=enabled ? new Object() : null; }
    public static void leaveEditor() { setActive(false); }
    static void load(Source src)throws Exception { model=new ChoiceModel(src); }
    static void loadInitials(InputStream in) throws IOException { initials = new InitialsBeam(in); }

    private static boolean repliesDisabled() {
        return Rime.getRimeOption("_suishen_hide_replies") || Rime.getRimeOption("_suishen_reply_at_end")
            || Rime.getRimeOption("_suishen_no_chat_guess") || Rime.getRimeOption("suishen_addresses")
            || Rime.getRimeOption("_suishen_disable_lexicon");
    }

    // The cold path hands the same validated array to ORT. Ordinary streams are
    // validated identically, without retaining a duplicate 8 MB graph in memory.
    private static final class PreparedGraph extends ByteArrayInputStream {
        PreparedGraph(byte[] graph) { super(graph); }
        byte[] graph() { return buf; }
    }
    static byte[] graphBytes(InputStream stream) throws IOException {
        if (stream instanceof PreparedGraph && stream.available() == ChoiceModel.GRAPH_BYTES) {
            return ((PreparedGraph) stream).graph();
        }
        byte[] bytes = new byte[ChoiceModel.GRAPH_BYTES];
        new DataInputStream(stream).readFully(bytes);
        if (stream.read() != -1) throw new IOException("Unexpected model size");
        return bytes;
    }

    // Read the packaged graph while ORT starts and the spelling table is parsed.
    // Only the cold loader owns this temporary buffer. No input text crosses threads.
    static Source prefetch(Source src, Executor executor) {
        final String graph="lm_step.ort";
        FutureTask<byte[]> read=new FutureTask<>(() -> {
            try(InputStream in=src.open(graph)) { return graphBytes(in); }
        });
        try { executor.execute(read); }
        catch(RejectedExecutionException | OutOfMemoryError unavailable) { return src; }
        return name -> {
            if(!graph.equals(name)) return src.open(name);
            // If the pool is busy, claim the pending task on this loader, never on a key event.
            read.run();
            try { return new PreparedGraph(read.get()); }
            catch(ExecutionException unavailable) { return src.open(name); }
            catch(InterruptedException stopped) {
                Thread.currentThread().interrupt();
                throw new InterruptedIOException("Model preparation interrupted");
            }
        };
    }

    // Positive values denote an applied rank. Zero means no change, negative values mean
    // a guarded fallback. No diagnostic is written, and no future may mutate the menu.
    public static int afterKey(String schema,int key,int modifiers) {
        final Object token=editor;
        final ChoiceModel current=model;
        if(token==null || current==null || failed || modifiers!=0 ||
            !((key>='a' && key<='z') || key==0xff08) ||
            !(MandarinChoices.FULL.equals(schema) || MandarinChoices.FLY.equals(schema))) return -2;
        if (busy.get()) return -1;
        try {
            String raw=Rime.getRimeRawInput();
            boolean shorthand = InitialsChoice.valid(schema, raw);
            final InitialsBeam decoder = initials;
            if (shorthand && (decoder == null || repliesDisabled())) return -3;
            if((!shorthand && !MandarinChoices.valid(schema,raw)) || Rime.getRimeOption("ascii_mode")
                || Rime.getRimeOption("traditionalization") || Rime.getRimeOption("_suishen_private")
                || Rime.getRimeOption("_suishen_disable_sentence_alternatives")) return -3;
            // Prepare the ordinal before requesting any candidates. Fetching even the
            // first one can finalize upstream filters and make the third slot immutable.
            final MandarinChoices.Menu m;
            final int limit;
            if (shorthand) {
                m = null;
                limit = InitialsBeam.SHORTLIST;
            } else {
                CandidateProto[] choices=Rime.getRimeCandidates(0,7);
                if (choices.length < 2) return -3;
                String[] page=new String[choices.length];
                for(int i=0;i<choices.length;i++) page[i]=choices[i].getRankingText();
                m=current.prepare(schema,raw,page);
                if (m == null) return -3;
                limit = page.length;
            }
            if (token != editor) return -3;
            if(!busy.compareAndSet(false,true)) return -1;
            Future<Integer> task;
            try {
                task=worker.submit(() -> {
                    try {
                        if (token != editor) return 0;
                        if (!shorthand) return current.score(m);
                        try {
                            InitialsChoice options = InitialsChoice.propose(decoder, raw);
                            return token == editor && options != null ? current.hint(options) : 0;
                        } catch (Exception | LinkageError | OutOfMemoryError unavailable) {
                            initials = null;
                            return 0;
                        }
                    }
                    finally { busy.set(false); }
                });
            } catch(RuntimeException rejected) {
                busy.set(false);
                return -1;
            }
            int slot;
            try { slot=task.get(inferenceBudget(m == null ? 0 : m.reading.length),TimeUnit.MILLISECONDS); }
            catch(TimeoutException expired) { return -1; }
            catch(InterruptedException stopped) { Thread.currentThread().interrupt(); return -1; }
            catch(ExecutionException e) { failed=true; return -4; }
            if (slot <= (shorthand ? 0 : 1) || slot > limit || token != editor)
                return 0;
            if (!raw.equals(Rime.getRimeRawInput()) || Rime.getRimeCaretPos()!=raw.length()) return -3;
            // A single edge triggers the matching schema filter. It moves the real objects
            // only if the editor is still on the original unselected first sentence.
            if (shorthand) {
                if (repliesDisabled()) return -3;
                // Rime options force a full recomposition. Use its private Lua processor instead:
                // VoidSymbol release, Mod2..Mod4 bits carry only the rank. No key reaches Android
                // or the editor, including on an older deployment that ignores this event.
                boolean accepted = Rime.processRimeKey(InitialsChoice.VOID, InitialsChoice.event(slot));
                return accepted ? 0 : -3;
            }
            // A private release carries the ordinal only. The Lua filter checks the
            // native page before requesting a single refresh. Unsupported schemas
            // simply keep their existing candidates.
            return Rime.processRimeKey(InitialsChoice.VOID, sentenceEvent(slot)) ? slot : -3;
        } catch(RuntimeException | LinkageError | OutOfMemoryError unavailable) { return -4; }
    }
}
