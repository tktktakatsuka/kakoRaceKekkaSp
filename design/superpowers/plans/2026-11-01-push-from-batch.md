# 通知をバッチから送る（Expo 化の 1） 作業計画

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 出走決定・発走30分前・結果・重賞・朝のまとめの通知を、PC のバッチ（Java）から FCM で送り、Android の Java 版（398）もそれを受け取る形に切りかえる。iPhone（Expo 版）は同じ仕組みで受け取れる。

**Architecture:** Android の通知の文面と判定のクラス（`EntryNotices` など、純粋な Java＋テスト）をバッチの `push` パッケージに移す。バッチは Firebase Admin で `users/*` を読んで宛先を決め、`pushLog/{日付}/{キー}` に記録して二重に送らない。Android 398 はトークン・言語・設定を Firebase に保存し、データの通知を今の見た目で出し、端末の中の定期の通知（WorkManager）をやめる。

**Tech Stack:** バッチ：Java 21・Maven・firebase-admin 9.1.1・JUnit 5（足す）。Android：Java・Firebase Messaging・WorkManager。

**Spec:** `design/superpowers/specs/2026-11-01-expo-multiplatform-design.md`（「通知（バッチから送る）」「細かい決めごと」）

## Global Constraints

- バッチの作業は、動いている `C:\work\batch-retry`（`results-retry`）を触らず、新しい worktree `C:\work\batch-push`（ブランチ `feature/push`、`results-retry` から）で行う。入れ替え（batch-retry への取り込みと jar の作り直し）は**開催の時間外**に、作者の OK をもらってから。
- 通知の文面・判定は、今の Android の `EntryNotices`・`RaceStartNotices`・`LiveResultNotices`・`GradedRaceNotices`・`RaceDayDigest` と同じ。そのテストもバッチに移して通す。
- 日本語と英語：利用者ごとに、アプリが保存した `lang`（`ja`／`en`）で文面を作る。無ければ `ja`。
- 重賞の通知の設定が無い人はオン（`users/{uid}/settings/gradedRace` が無ければ true）。
- 二重送信の防止：送る前に `pushLog/{yyyyMMdd}/{キー}` を見て、あれば送らない。送ったら書く。キーは `種類|uid|日付|競馬場|R|馬名`（Firebase のキーに使えない文字は除く）。`pushLog` は 7 日より古い日付を消す。
- FCM のメッセージ：`data`（`type, date, course, raceNo, horse, title, body`）＋ Android は `priority=high` でデータだけ（アプリが今の見た目で出す）、APNs（iOS）は `alert`（title/body）付き。
- 使えなくなったトークン（`UNREGISTERED`／`INVALID_ARGUMENT`）は `users/{uid}/fcmTokens/{token}` から消す。
- Android 398 は `versionCode = 398`。397（アプリ名の変更）を含めて出す（397 は Play に上げない）。
- タスク スケジューラの設定を変える（KeibaLive を重ねて動かさない）のは、作者の OK をもらってから。

## Review Focus

- 同じ馬が2人の推し馬：2人それぞれに1回ずつ届き、同じ人には1回だけ。→ Task 3 `eachUserOnce`
- 1人が2台（2つのトークン）：両方に届く。記録は人ごと（2回目の実行で送り直さない）。→ Task 3 `tokensOfUserAllGet`
- 馬名の表記ゆれ（「(外)」）：推し馬と同じ馬と見なす。→ Task 3 `matchesNormalizedName`
- トークンが無い人：何もしない（エラーにしない）。→ Task 3 `noTokenSkipped`
- 英語の人には英語の文面。→ Task 1 の英語のテスト

---

### Task 1: 通知の文面のクラスをバッチに移す

**Files:**
- Create（worktree `C:\work\batch-push\artifact`）: `src/main/java/push/Lang.java`、`push/EntryForm.java`（`courseLabel`/`courseText` など文面で使う分だけ）、`push/WeekendDays.java`（`formatCompact` など）、`push/EntryNotices.java`、`push/RaceStartNotices.java`、`push/LiveResultNotices.java`、`push/GradedRaceNotices.java`、`push/RaceDayDigest.java`
- Create: `src/test/java/push/*Test.java`（Android の `app/src/test/.../notification/*Test.java` と `util/LangTest.java` の該当部分を移す）
- Modify: `pom.xml`（`junit-jupiter` 5.10 と `maven-surefire-plugin` 3.2）

**Interfaces:**
- Produces: `Lang` は `Locale.getDefault()` を見ずに、**スレッドごとの言語**を持つ：`static void use(String lang)`・`static String t(String ja, String en)`・`static String yen(int)` など Android の `Lang` と同じ名前。各 Notices のメソッド名・引数は Android と同じ（`threeten` は `java.time` に、`@Nullable` は外す）。

- [ ] Step 1: worktree を作る：`cd /c/work/batch-retry && git worktree add -b feature/push ../batch-push results-retry`
- [ ] Step 2: テストを移す（Android のテストのまま。`Locale.setDefault(JAPAN/US)` は `Lang.use("ja"/"en")` に置きかえ）
- [ ] Step 3: 実行して失敗を見る — `cd /c/work/batch-push/artifact && mvn -q test` → コンパイルの失敗（クラスが無い）
- [ ] Step 4: クラスを移す
- [ ] Step 5: 実行して通る — `mvn -q test` → 全部 PASS
- [ ] Step 6: コミット「Android の通知の文面と判定をバッチに移す（テストつき）」

### Task 2: 宛先の情報を読む（Recipients）

**Files:** Create `push/Recipients.java`（Firebase Admin で `users` を1回読み、`User` の一覧にする）、`push/User.java`

**Interfaces:**
- Produces: `final class User { String uid; Set<String> favorites /*normalize 済み*/; Set<String> memoHorses; Map<String,Token> tokens; boolean gradedOn; }`、`Token { String token; String lang; String platform; }`
- Produces: `static List<User> Recipients.load(FirebaseDatabase db)`（同期で待つ。タイムアウト 30 秒）
- Produces: `static String Names.normalize(String)`（Android の `FavoriteHorseNames.normalize` と同じ）

- [ ] Step 1: `users/{uid}/favoriteHorses`（true の名前）・`memos`（キー）・`fcmTokens/{token}`（`lang`,`platform`）・`settings/gradedRace` を読む。トークンの無い人は入れない。
- [ ] Step 2: `--dry-run` で、宛先の人数とトークンの数だけ表示する確認用のコマンド `push-users` を `ExecuteMain` に足して、手元で動かす（今はトークンを保存しているアプリが無いので 0 人のはず）
- [ ] Step 3: コミット

### Task 3: 誰に何を送るかを決める（Planner）

**Files:** Create `push/PushPlan.java`、Test `push/PushPlanTest.java`

**Interfaces:**
- Produces: `record Push(String kind, String uid, String date, String course, int raceNo, String horse, String title, String body)`（kind: `entry`/`start`/`result`/`graded`/`digest`）
- Produces（どれも純粋。Supabase の行は今の `SupabaseRest` が返す形を小さな record にして渡す）:
  - `static List<Push> starts(List<User>, List<Entry> races, OffsetDateTime now)`：発走 0〜30 分前の推し馬
  - `static List<Push> results(List<User>, List<Result> finished)`：結果がそろったレースの推し馬
  - `static List<Push> graded(List<User>, List<Entry> races, OffsetDateTime now)`：重賞の発走 0〜30 分前（gradedOn の人）
  - `static List<Push> digest(List<User>, List<Entry> today, OffsetDateTime now)`：8:30 以降、その日に走る推し馬のまとめ
  - `static List<Push> entries(List<User>, List<Entry> upcoming)`：推し馬・メモした馬の出走予定
  - 文面は Task 1 のクラスで、その人のトークンの `lang` で作る（1人に複数の言語があれば、トークンごとに作る → `Push` に `lang` を足してよい）
- [ ] Step 1: 失敗するテスト：`eachUserOnce`、`tokensOfUserAllGet`、`matchesNormalizedName`、`noTokenSkipped`、`startWindowIs0to30`、`gradedOffSkipped`、`digestOnlyAfter830`、`englishUserGetsEnglish`
- [ ] Step 2: 失敗を見る → Step 3: 実装 → Step 4: 通る → Step 5: コミット

### Task 4: 送る（Sender）と記録（pushLog）

**Files:** Create `push/Sender.java`、`push/PushLog.java`、Test `push/PushLogTest.java`（キーの作り方だけ）

**Interfaces:**
- Produces: `static String PushLog.key(Push p)`（Firebase のキーに使えない `.$#[]/` を除く）、`boolean PushLog.sent(Push)`・`void PushLog.mark(Push)`・`void PushLog.prune(LocalDate today)`
- Produces: `int Sender.send(List<Push>, List<User>, boolean dryRun)`：未送信だけ、その人の全トークンに FCM（`MulticastMessage`）。dryRun なら表示だけ。無効なトークンを消す。

- [ ] Step 1: `PushLogTest` を書いて失敗を見る → 実装 → 通す
- [ ] Step 2: Sender を書く。`--dry-run` では Firebase に書かない
- [ ] Step 3: コミット

### Task 5: live と entries につなぐ

**Files:** Modify `RaceLiveJob.java`（ループのあとで `starts`・`results`・`graded`・`digest` を作って送る）、`RaceEntriesMain.java`（登録のあとで `entries`）、`ExecuteMain.java`（`push-users` の説明）

- [ ] Step 1: つなぐ。通知の失敗で取り込み（Supabase への書き込み）を止めない（try/catch でログだけ）
- [ ] Step 2: `mvn -q test` → PASS、`mvn -q package -DskipTests` → jar ができる
- [ ] Step 3: 今日のデータで `java -jar ... live --dry-run --at=<時刻>` を動かし、送る予定の一覧を目で確かめる（宛先 0 人なら 0 件でよい）
- [ ] Step 4: コミット

### Task 6: Android 398：トークンと設定を保存し、データの通知を出し、定期の通知をやめる

**Files（kakoRaceKekkaSp、ブランチ `feature/398-push`）:**
- Create: `app/src/main/java/.../notification/PushTokens.java`（`users/{uid}/fcmTokens/{token}` に `{lang, platform:"android", updatedAt}`、`settings/gradedRace`）
- Modify: `MainActivity.java`（起動時に保存。ログインし直して uid が変わったときも）、`GradedRaceWorker.setEnabled` を呼ぶ所（Firebase にも書く）
- Modify: `MyFirebaseMessagingService.java`（`onNewToken` で保存、`onMessageReceived` で `data` から今の `NotificationHelper` の見た目で出す。種類ごとに今と同じチャンネル・押したときの画面・勝利のシェアのボタン）
- Modify: `FavoriteResultWorker.schedule` などの呼び出しをやめ、起動時に `WorkManager.cancelUniqueWork`（今の予約を消す）
- Modify: `app/build.gradle`（versionCode 398）
- Test: `PushTokensTest`（保存する中身の組み立て）、`PushMessageTest`（data から title・body・行き先を作る）

- [ ] Step 1: 失敗するテスト → Step 2: 失敗を見る → Step 3: 実装 → Step 4: 通る
- [ ] Step 5: 実機（Pixel 3a）で：起動 → Firebase にトークンが入る（Firebase コンソールか Admin で確認）→ バッチの `push-test <uid>`（確認用に Task 4 で足してよい）で通知が届き、押すとその画面が開く
- [ ] Step 6: コミット

### Task 7: 入れ替え（作者の OK をもらってから）

- [ ] Step 1: 開催の時間外に、`batch-retry` に `feature/push` を取り込み、jar を作り直す（作者の OK）
- [ ] Step 2: KeibaLive を「前の回が動いていたら新しく始めない」にする（作者の OK）
- [ ] Step 3: 398 の AAB を作り、作者にアップロードしてもらい、審査に送る
- [ ] Step 4: 次の開催日に、バッチのログで送った件数を見る。Pixel 3a に届くかを見る
