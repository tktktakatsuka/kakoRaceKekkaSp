package com.tktkcompany.kakoRaceKeiba.notification;

import android.content.Context;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.work.WorkManager;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.messaging.FirebaseMessaging;
import com.tktkcompany.kakoRaceKeiba.util.Lang;

import java.util.HashMap;
import java.util.Map;

/**
 * 通知はバッチ（PC）から FCM で送る。そのために、この端末の宛先（FCM のトークン）と言語、
 * 通知の設定を Firebase の users/{uid} に保存する。
 * 前の版の、端末の中で定期的に見に行く通知（WorkManager）はやめる。
 */
public final class PushTokens {

    private static final String TAG = "PushTokens";
    /** 通知をバッチから送る（端末の中の定期の通知は使わない） */
    public static final boolean FROM_BATCH = true;

    private PushTokens() {
    }

    /** users/{uid}/fcmTokens/{token} に入れる中身 */
    static Map<String, Object> tokenValue(boolean ja, long updatedAt) {
        Map<String, Object> v = new HashMap<>();
        v.put("lang", ja ? "ja" : "en");
        v.put("platform", "android");
        v.put("updatedAt", updatedAt);
        return v;
    }

    /** 起動したとき・ログインし直したとき：トークンと設定を保存し、前の版の定期の通知を消す */
    public static void sync(Context context) {
        stopLocalWorkers(context);
        FirebaseMessaging.getInstance().getToken().addOnCompleteListener(task -> {
            if (!task.isSuccessful() || task.getResult() == null) {
                Log.w(TAG, "FCM のトークンを取れませんでした", task.getException());
                return;
            }
            save(task.getResult());
        });
        saveGradedSetting(GradedRaceWorker.isEnabled(context));
    }

    /** 新しいトークンが来たとき（FirebaseMessagingService.onNewToken）にも呼ぶ */
    public static void save(@Nullable String token) {
        DatabaseReference user = userRef();
        if (user == null || token == null || token.isEmpty()) return;
        user.child("fcmTokens").child(token).setValue(tokenValue(Lang.ja(), System.currentTimeMillis()));
    }

    /** 重賞の発走前の通知のオン・オフ（バッチが読む） */
    public static void saveGradedSetting(boolean enabled) {
        DatabaseReference user = userRef();
        if (user != null) user.child("settings").child("gradedRace").setValue(enabled);
    }

    /** 前の版が予約した、端末の中の定期の通知をすべて消す（バッチからの通知と二重にならないように） */
    private static void stopLocalWorkers(Context context) {
        try {
            WorkManager.getInstance(context).cancelAllWork();
        } catch (Exception e) {
            Log.w(TAG, "定期の通知を消せませんでした", e);
        }
    }

    @Nullable
    private static DatabaseReference userRef() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return null;
        return FirebaseDatabase.getInstance().getReference().child("users").child(user.getUid());
    }
}
