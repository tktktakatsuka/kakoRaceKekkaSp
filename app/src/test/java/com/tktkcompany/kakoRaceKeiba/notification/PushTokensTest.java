package com.tktkcompany.kakoRaceKeiba.notification;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Map;

public class PushTokensTest {

    @Test
    public void tokenValueHasLangAndPlatform() {
        Map<String, Object> v = PushTokens.tokenValue(true, 1234L);
        assertEquals("ja", v.get("lang"));
        assertEquals("android", v.get("platform"));
        assertEquals(1234L, v.get("updatedAt"));
        assertEquals("en", PushTokens.tokenValue(false, 0L).get("lang"));
    }
}
