// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;
import com.osfans.trime.R;
import java.util.UUID;

/** Keeps a user-started microphone session foreground when the input window closes. */
public final class LongDictationService extends Service {
    private static final String CHANNEL = "long_dictation";
    private static final String TOKEN = "session";
    private static final int CAPTURE_NOTICE = 2860;
    private static final int DRAFT_NOTICE = 2861;
    private static Session active;

    enum Status { STARTING, LISTENING, PAUSING, PAUSED, DECODING }

    interface Controls {
        void ready();
        void interrupted();
        void pause();
        void resume();
        void finish();
        void cancel();
    }

    static final class Session {
        final String id = UUID.randomUUID().toString();
        final Controls controls;
        Status status = Status.STARTING;
        LongDictationService host;

        Session(Controls controls) { this.controls = controls; }

        void show(Status next) {
            if (status == next) return;
            status = next;
            if (host != null) host.refresh();
        }
    }

    private Session session;

    static void start(Context context, Session next) {
        if (active != null) throw new IllegalStateException("Dictation is already active");
        active = next;
        try {
            context.startForegroundService(new Intent(context, LongDictationService.class).putExtra(TOKEN, next.id));
        } catch (RuntimeException denied) {
            active = null;
            throw denied;
        }
    }

    static void stop(Context context, Session current) {
        if (current == null || current != active) return;
        active = null;
        LongDictationService host = current.host;
        current.host = null;
        if (host != null) host.stopForeground(STOP_FOREGROUND_REMOVE);
        context.stopService(new Intent(context, LongDictationService.class));
    }

    static void draftNotice(Context context, boolean show, boolean hasDraft) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return;
        if (show) {
            manager.createNotificationChannel(channel(context));
            manager.notify(DRAFT_NOTICE, builder(context)
                .setContentTitle(hasDraft ? t(context, "听写原稿已就绪", "Dictation draft ready")
                    : t(context, "长段听写已结束", "Long dictation ended"))
                .setContentText(t(context, "回到开始听写的应用，打开键盘查看。", "Open the keyboard in the original app to view it."))
                .build());
        } else {
            manager.cancel(DRAFT_NOTICE);
        }
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        Session next = active;
        if (next == null || intent == null || !next.id.equals(intent.getStringExtra(TOKEN))) {
            if (next == null) stopSelf(startId);
            return START_NOT_STICKY;
        }
        String action = intent.getAction();
        if (action != null) {
            if (next.host == this) {
                switch (action) {
                    case "pause": next.controls.pause(); break;
                    case "resume": next.controls.resume(); break;
                    case "finish": next.controls.finish(); break;
                    case "cancel": next.controls.cancel(); break;
                }
            }
            return START_NOT_STICKY;
        }
        if (next.host == this) return START_NOT_STICKY;
        try {
            getSystemService(NotificationManager.class).createNotificationChannel(channel(this));
            Notification notice = notification(next);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                startForeground(CAPTURE_NOTICE, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
            } else {
                startForeground(CAPTURE_NOTICE, notice);
            }
        } catch (RuntimeException denied) {
            Log.w(VoiceRuntime.TAG, "Long dictation service could not start: " + denied.getClass().getSimpleName());
            active = null;
            stopSelf(startId);
            next.controls.interrupted();
            return START_NOT_STICKY;
        }
        session = next;
        next.host = this;
        next.controls.ready();
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        super.onDestroy();
        if (session != null && session.host == this) {
            session.host = null;
            if (session == active) {
                active = null;
                session.controls.interrupted();
            }
        }
    }

    private void refresh() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.notify(CAPTURE_NOTICE, notification(session));
    }

    private static NotificationChannel channel(Context context) {
        NotificationChannel channel = new NotificationChannel(CHANNEL,
            t(context, "长段听写", "Long dictation"), NotificationManager.IMPORTANCE_LOW);
        channel.setSound(null, null);
        channel.enableVibration(false);
        channel.setShowBadge(false);
        channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        return channel;
    }

    private static Notification.Builder builder(Context context) {
        Notification.Builder builder = new Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.unified_voice_mic).setOnlyAlertOnce(true).setShowWhen(false)
            .setVisibility(Notification.VISIBILITY_PRIVATE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }
        return builder;
    }

    private Notification notification(Session current) {
        String message;
        switch (current.status) {
            case LISTENING: message = t(this, "正在听", "Listening"); break;
            case PAUSING: message = t(this, "正在暂停…", "Pausing…"); break;
            case PAUSED: message = t(this, "已暂停", "Paused"); break;
            case DECODING: message = t(this, "正在本地识别…", "Transcribing on your phone…"); break;
            default: message = t(this, "正在打开麦克风…", "Starting the microphone…");
        }
        Notification.Builder notice = builder(this).setOngoing(true)
            .setContentTitle(t(this, "长段听写", "Long dictation")).setContentText(message);
        if (current.status == Status.LISTENING) action(notice, current, "pause", t(this, "暂停", "Pause"));
        if (current.status == Status.PAUSED) action(notice, current, "resume", t(this, "继续", "Resume"));
        if (current.status != Status.DECODING) action(notice, current, "finish", t(this, "完成识别", "Transcribe"));
        action(notice, current, "cancel", t(this, "取消", "Cancel"));
        return notice.build();
    }

    private void action(Notification.Builder builder, Session current, String action, String label) {
        Intent intent = new Intent(this, LongDictationService.class)
            .setAction(action).setData(Uri.fromParts("dictation", current.id, null)).putExtra(TOKEN, current.id);
        PendingIntent pending = PendingIntent.getService(this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        builder.addAction(new Notification.Action.Builder(null, label, pending).build());
    }

    private static String t(Context context, String chinese, String english) {
        return UiLanguage.text(context, chinese, english);
    }
}
