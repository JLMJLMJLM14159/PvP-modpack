package com.breachpoint.config;

import com.breachpoint.core.EconomySettings;
import com.breachpoint.core.MatchSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class BpConfigTest {
    @Test void shopRoundTrips() {
        assertEquals(BpConfig.defaultShop(), BpConfig.parseShop(BpConfig.shopJson(BpConfig.defaultShop())));
    }

    @Test void economyRoundTrips() {
        assertEquals(EconomySettings.defaults(), BpConfig.parseEconomy(BpConfig.economyJson(EconomySettings.defaults())));
    }

    @Test void writesDefaultsAndReadsEdits(@TempDir Path dir) throws Exception {
        BpConfig.load(dir);
        assertTrue(Files.exists(dir.resolve("shop.json")));
        assertEquals(23, BpConfig.shop().size());
        Files.writeString(dir.resolve("match.json"), "{\"buySeconds\":30,\"roundSeconds\":100,\"bombSeconds\":45,\"roundEndSeconds\":5,\"roundsPerHalf\":6,\"roundsToWin\":7}");
        BpConfig.load(dir);
        assertEquals(new MatchSettings(30, 100, 45, 5, 6, 7, 30), BpConfig.match());
    }

    @Test void brokenFileKeepsPrevious(@TempDir Path dir) throws Exception {
        BpConfig.load(dir);
        Files.writeString(dir.resolve("shop.json"), "{ not json");
        BpConfig.load(dir);
        assertEquals(BpConfig.defaultShop(), BpConfig.shop());
    }

    @Test void akIsAttackersOnly() {
        assertEquals("ATTACKERS", BpConfig.shopEntry("ak47").orElseThrow().team().orElseThrow().name());
        assertTrue(BpConfig.entryForGun("tacz:ai_awp").isPresent());
    }

    @Test
    void gunDamageIsAPercentOfTaczDamage() {
        assertEquals(30, MatchSettings.defaults().gunDamagePercent());
        assertEquals(55, BpConfig.parseMatch(com.google.gson.JsonParser.parseString("{\"gunDamagePercent\": 55}")).gunDamagePercent());
        assertThrows(IllegalArgumentException.class, () -> BpConfig.parseMatch(com.google.gson.JsonParser.parseString("{\"gunDamagePercent\": 0}")));
    }

    @Test
    void partialMatchFileKeepsDefaultsForMissingValues() throws Exception {
        MatchSettings m = BpConfig.parseMatch(com.google.gson.JsonParser.parseString("{\"roundsToWin\": 5}"));
        MatchSettings d = MatchSettings.defaults();
        assertEquals(new MatchSettings(d.buySeconds(), d.roundSeconds(), d.bombSeconds(), d.roundEndSeconds(), d.roundsPerHalf(), 5, d.gunDamagePercent()), m);
    }

    @Test
    void zeroOrNegativeMatchValueIsRejected() {
        assertThrows(Exception.class, () -> BpConfig.parseMatch(com.google.gson.JsonParser.parseString("{\"roundsToWin\": 0}")));
    }
}
