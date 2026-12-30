// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.io.File;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Scoped to a single QA editor. Reuses in-memory samples, never opens a microphone. */
final class DraftReviewTask implements AutoCloseable {
    private final Handler main=new Handler(Looper.getMainLooper());
    private final File directory;
    private final String raw;
    private final boolean firstWasSplit;
    private final BooleanSupplier stillCurrent;
    private float[] samples;
    private VoiceCapture token;
    private volatile boolean closed;

    static boolean eligible(String language,int frames,int sampleRate,boolean longManualAuto,
                            boolean sameDraft,boolean privateInput) {
        return longManualAuto && sameDraft && !privateInput && "auto".equals(language) && sampleRate>0
            && frames>40L*sampleRate && frames<=60L*sampleRate;
    }
    DraftReviewTask(File directory,String raw,float[] samples,BooleanSupplier current) {
        this(directory,raw,samples,false,current);
    }
    DraftReviewTask(File directory,String raw,float[] samples,boolean firstWasSplit,BooleanSupplier current) {
        this.firstWasSplit=firstWasSplit;
        this.directory=directory;
        this.raw=raw;
        this.samples=samples;
        this.stillCurrent=current;
    }
    boolean current() {
        return !closed && stillCurrent.getAsBoolean() && !PrivacyControls.INSTANCE.getBlocksHistory();
    }
    boolean available() {
        return !closed && samples!=null && token==null && stillCurrent.getAsBoolean()
            && !PrivacyControls.INSTANCE.getBlocksHistory();
    }
    boolean start(Consumer<AdditiveReview> done) {
        if (!available()) return false;
        float[] audio=samples;
        samples=null;
        VoiceCapture job=new VoiceCapture(VoiceCapture.Source.RECOGNITION);
        token=job;
        job.endedAt=SystemClock.elapsedRealtime();
        try {
            VoiceRuntime.INSTANCE.decode(directory,job,audio,"",!firstWasSplit,"auto",false,new VoiceRuntime.Result() {
                @Override public void decoded(String text,VoicePhraseHints.Suggestion unused,long first) {
                    AdditiveReview review=AdditiveReview.practice(raw,audio.length,VoiceEngine.RATE,
                        ()->!closed && !PrivacyControls.INSTANCE.getBlocksHistory(),text);
                    deliver(review,done);
                }
                @Override public void failed() { deliver(null,done); }
            });
        } catch(RuntimeException | LinkageError unavailable) {
            close();
            return false;
        }
        return true;
    }
    private void deliver(AdditiveReview review,Consumer<AdditiveReview> done) {
        if (!main.post(()->{
            if (closed || !stillCurrent.getAsBoolean() || PrivacyControls.INSTANCE.getBlocksHistory()) {
                if (review!=null) review.close();
                if (!closed) done.accept(null);
                close();
                return;
            }
            done.accept(review);
        }) && review!=null) review.close();
    }
    @Override public void close() {
        closed=true;
        samples=null;
        if (token!=null) token.cancel=true;
        token=null;
    }
}
