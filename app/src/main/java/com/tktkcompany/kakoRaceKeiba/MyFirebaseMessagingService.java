package com.tktkcompany.kakoRaceKeiba;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import com.tktkcompany.kakoRaceKeiba.notification.NotificationHelper;
import com.tktkcompany.kakoRaceKeiba.notification.PushMessage;
import com.tktkcompany.kakoRaceKeiba.notification.PushTokens;

public class MyFirebaseMessagingService extends FirebaseMessagingService {

    @Override
    public void onNewToken(@androidx.annotation.NonNull String token) {
        super.onNewToken(token);
        // 宛先が変わったら保存し直す（ログイン前なら、起動時の PushTokens.sync で保存される）
        PushTokens.save(token);
    }

    @Override
    public void onMessageReceived(RemoteMessage remoteMessage) {
        super.onMessageReceived(remoteMessage);

        // バッチ（PC）から届くデータの通知は、今までの見た目（チャンネル・押したときの画面・シェア）で出す
        PushMessage push = remoteMessage.getData().isEmpty() ? null : PushMessage.from(remoteMessage.getData());
        if (push != null) {
            android.os.Bundle extras = null;
            if (push.opensRace) {
                extras = MainActivity.openRaceExtras(push.date, push.course, push.raceNo, push.raceTitle);
            } else if (push.memoHorse != null) {
                extras = new android.os.Bundle();
                extras.putString(MainActivity.EXTRA_MEMO_HORSE, push.memoHorse);
                extras.putString(MainActivity.EXTRA_MEMO_FROM, push.memoFrom);
            }
            NotificationHelper.show(this, push.channel, push.id, push.title, push.body, extras, push.shareText);
            return;
        }

        // 通知ペイロードがないメッセージ（データのみ）は表示しない
        RemoteMessage.Notification notification = remoteMessage.getNotification();
        if (notification == null) return;

        String title = notification.getTitle() != null ? notification.getTitle() : getString(R.string.app_name);
        String message = notification.getBody() != null ? notification.getBody() : "";

        // 通知IDを毎回変えて、前の通知が上書きされないようにする
        int notificationId = (int) (System.currentTimeMillis() & 0x7FFFFFFF);
        NotificationHelper.show(this, NotificationHelper.DEFAULT_CHANNEL_ID, notificationId, title, message);
    }
}
