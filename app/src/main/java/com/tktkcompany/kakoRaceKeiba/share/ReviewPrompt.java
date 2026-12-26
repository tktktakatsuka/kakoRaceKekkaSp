package com.tktkcompany.kakoRaceKeiba.share;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;

import com.google.android.play.core.review.ReviewManager;
import com.google.android.play.core.review.ReviewManagerFactory;

import org.threeten.bp.LocalDate;

import java.util.concurrent.TimeUnit;

/**
 * Google Play の評価のお願い（アプリの中に出る、公式の小さい画面）。
 * ホームで推し馬の結果を見せたあとに、少し間をおいて出す。本当に出すかどうかは Google Play が決める
 * （出しすぎないよう回数の上限があり、出たかどうか・評価したかどうかはアプリには分からない）。
 * 「気に入っていますか？」などと先に聞いて相手を選ぶのは、Google Play の決まりで禁止なのでしない。
 */
public final class ReviewPrompt {

    /** 入れてから、お願いするまでの日数 */
    private static final long MIN_INSTALLED_MS = TimeUnit.DAYS.toMillis(3);
    /** 前にお願いしてから、次までの日数 */
    private static final long INTERVAL_MS = TimeUnit.DAYS.toMillis(90);
    /** 推し馬の好走が無くても、これだけの日に使っていればお願いする */
    private static final int ENOUGH_DAYS = 5;
    /** 結果を読む間をおいてから出す */
    private static final long SHOW_DELAY_MS = 2500L;

    private static final String TAG = "ReviewPrompt";
    private static final String PREFS = "review_prompt";
    private static final String KEY_ASKED_AT = "asked_at";
    private static final String KEY_DAYS = "days";
    private static final String KEY_LAST_DAY = "last_day";

    private ReviewPrompt() {
    }

    /** お願いしてよい時期か。askedAt は前にお願いした時刻（まだなら 0） */
    static boolean isDue(long now, long installedAt, long askedAt, int daysUsed, boolean goodResult) {
        if (now - installedAt < MIN_INSTALLED_MS) return false;
        if (askedAt > 0 && now - askedAt < INTERVAL_MS) return false;
        return goodResult || daysUsed >= ENOUGH_DAYS;
    }

    /** 3着までなら true */
    public static boolean isGoodResult(@Nullable String rank) {
        return rank != null && rank.trim().matches("[123]");
    }

    /** 使った日数。同じ日は1回だけ数える */
    static int countDay(int days, String lastDay, String today) {
        return today.equals(lastDay) ? days : days + 1;
    }

    /** ホームに推し馬を出し終えたときに呼ぶ。goodResult は、出している結果が3着までか */
    public static void onFavoritesShown(Activity activity, boolean goodResult) {
        SharedPreferences prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String today = LocalDate.now().toString();
        int days = countDay(prefs.getInt(KEY_DAYS, 0), prefs.getString(KEY_LAST_DAY, ""), today);
        prefs.edit().putInt(KEY_DAYS, days).putString(KEY_LAST_DAY, today).apply();

        if (!isDue(System.currentTimeMillis(), installedAt(activity), prefs.getLong(KEY_ASKED_AT, 0), days, goodResult)) return;
        ReviewManager manager = ReviewManagerFactory.create(activity);
        manager.requestReviewFlow().addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                // Google Play が無い端末など。次にホームを開いたとき、もう一度試す
                Log.w(TAG, "評価のお願いの準備に失敗", task.getException());
                return;
            }
            activity.getWindow().getDecorView().postDelayed(() -> {
                // 全画面広告などが上に出ているときや、アプリを離れたあとには出さない
                if (!isResumed(activity) || !isStillDue(prefs)) return;
                prefs.edit().putLong(KEY_ASKED_AT, System.currentTimeMillis()).apply();
                manager.launchReviewFlow(activity, task.getResult())
                        .addOnCompleteListener(done -> Log.d(TAG, "評価のお願いが終わった"));
            }, SHOW_DELAY_MS);
        });
    }

    /** 待っている間に、別の呼び出しがお願いしていないか */
    private static boolean isStillDue(SharedPreferences prefs) {
        long askedAt = prefs.getLong(KEY_ASKED_AT, 0);
        return askedAt == 0 || System.currentTimeMillis() - askedAt >= INTERVAL_MS;
    }

    private static boolean isResumed(Activity activity) {
        if (activity.isFinishing() || activity.isDestroyed()) return false;
        return !(activity instanceof LifecycleOwner)
                || ((LifecycleOwner) activity).getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED);
    }

    private static long installedAt(Context context) {
        try {
            return context.getPackageManager().getPackageInfo(context.getPackageName(), 0).firstInstallTime;
        } catch (PackageManager.NameNotFoundException e) {
            return System.currentTimeMillis();
        }
    }
}
