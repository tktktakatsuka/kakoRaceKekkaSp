package com.tktkcompany.kakoRaceKeiba.notification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

public class PushMessageTest {

    private static Map<String, String> data(String type) {
        Map<String, String> d = new HashMap<>();
        d.put("type", type);
        d.put("date", "20261101");
        d.put("course", "東京");
        d.put("raceNo", "11");
        d.put("horse", "サクラ");
        d.put("raceTitle", "天皇賞(秋)(GI)");
        d.put("title", "まもなく発走");
        d.put("body", "本文");
        return d;
    }

    @Test
    public void startOpensRaceOnRaceStartChannel() {
        PushMessage m = PushMessage.from(data("start"));
        assertEquals(NotificationHelper.RACE_START_CHANNEL_ID, m.channel);
        assertEquals("まもなく発走", m.title);
        assertEquals("本文", m.body);
        assertTrue(m.opensRace);
        assertEquals(11, m.raceNo);
        assertNull(m.shareText);
    }

    @Test
    public void channelsByType() {
        assertEquals(NotificationHelper.GRADED_RACE_CHANNEL_ID, PushMessage.from(data("graded")).channel);
        assertEquals(NotificationHelper.LIVE_RESULT_CHANNEL_ID, PushMessage.from(data("result")).channel);
        assertEquals(NotificationHelper.ENTRY_CHANNEL_ID, PushMessage.from(data("entry")).channel);
        assertEquals(NotificationHelper.ENTRY_CHANNEL_ID, PushMessage.from(data("digest")).channel);
    }

    @Test
    public void winningResultHasShareTextAndMemo() {
        Map<String, String> d = data("result");
        d.put("winHorse", "サクラ");
        PushMessage m = PushMessage.from(d);
        assertNotNull(m.shareText);
        assertTrue(m.shareText.contains("サクラ"));
        assertEquals("サクラ", m.memoHorse);
    }

    @Test
    public void sameRaceSameIdSoItReplaces() {
        // 同じレースの同じ種類の通知は、同じ ID（来るたびに増えない）
        assertEquals(PushMessage.from(data("start")).id, PushMessage.from(data("start")).id);
        assertTrue(PushMessage.from(data("start")).id != PushMessage.from(data("result")).id);
    }

    @Test
    public void unknownOrEmptyIsIgnored() {
        assertNull(PushMessage.from(new HashMap<>()));
        Map<String, String> d = data("start");
        d.put("title", "");
        assertNull(PushMessage.from(d));
    }
}
