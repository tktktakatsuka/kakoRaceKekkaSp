package com.tktkcompany.kakoRaceKeiba.notification;

import androidx.annotation.Nullable;

import com.tktkcompany.kakoRaceKeiba.share.WinShare;
import com.tktkcompany.kakoRaceKeiba.util.WeekendDays;

import java.util.Map;

/**
 * バッチ（PC）から FCM で届いた通知のデータを、出し方（チャンネル・ID・押したときの画面・シェア）に変える。
 * データの形はバッチの push.Sender（type, date, course, raceNo, horse, raceTitle, winHorse, title, body）。
 * Android に依存しない（テストできるように）。
 */
public final class PushMessage {

    public final String channel;
    public final int id;
    public final String title;
    public final String body;
    /** 押したらそのレースの出走表を開く（発走前・重賞） */
    public final boolean opensRace;
    public final String date;
    public final String course;
    public final int raceNo;
    public final String raceTitle;
    /** 結果：押したらメモを書く画面を開く馬と、その場面 */
    @Nullable public final String memoHorse;
    @Nullable public final String memoFrom;
    /** 結果で推し馬が1着なら、「🎉 シェア」の文 */
    @Nullable public final String shareText;

    private PushMessage(String channel, int id, String title, String body, boolean opensRace, String date, String course,
                        int raceNo, String raceTitle, @Nullable String memoHorse, @Nullable String memoFrom,
                        @Nullable String shareText) {
        this.channel = channel;
        this.id = id;
        this.title = title;
        this.body = body;
        this.opensRace = opensRace;
        this.date = date;
        this.course = course;
        this.raceNo = raceNo;
        this.raceTitle = raceTitle;
        this.memoHorse = memoHorse;
        this.memoFrom = memoFrom;
        this.shareText = shareText;
    }

    /** 知らない種類や、文が空なら null（出さない） */
    @Nullable
    public static PushMessage from(Map<String, String> data) {
        String type = s(data.get("type"));
        String title = s(data.get("title"));
        String body = s(data.get("body"));
        if (title.isEmpty()) return null;
        String date = s(data.get("date"));
        String course = s(data.get("course"));
        int raceNo;
        try {
            raceNo = Integer.parseInt(s(data.get("raceNo")));
        } catch (NumberFormatException e) {
            raceNo = 0;
        }
        String raceTitle = s(data.get("raceTitle"));
        // 同じレースの同じ種類は同じ ID（Android 版の端末の中の通知と同じ考え方）
        int id = (type + date + course + raceNo + ("entry".equals(type) ? s(data.get("horse")) : "")).hashCode();
        switch (type) {
            case "start":
                return new PushMessage(NotificationHelper.RACE_START_CHANNEL_ID, id, title, body, true, date, course, raceNo, raceTitle, null, null, null);
            case "graded":
                return new PushMessage(NotificationHelper.GRADED_RACE_CHANNEL_ID, id, title, body, true, date, course, raceNo, raceTitle, null, null, null);
            case "result": {
                String horse = s(data.get("horse"));
                String win = s(data.get("winHorse"));
                String from = (WeekendDays.formatShort(date) + " " + course + raceNo + "R " + raceTitle).replaceAll("\\s+", " ").trim();
                String share = win.isEmpty() ? null : WinShare.text(win, date, course, raceNo, raceTitle);
                return new PushMessage(NotificationHelper.LIVE_RESULT_CHANNEL_ID, id, title, body, false, date, course, raceNo, raceTitle,
                        horse.isEmpty() ? null : horse, horse.isEmpty() ? null : from, share);
            }
            case "entry":
            case "digest":
                return new PushMessage(NotificationHelper.ENTRY_CHANNEL_ID, id, title, body, false, date, course, raceNo, raceTitle, null, null, null);
            default:
                return null;
        }
    }

    private static String s(@Nullable String v) {
        return v != null ? v : "";
    }
}
