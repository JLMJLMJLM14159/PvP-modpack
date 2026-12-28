package com.breachpoint.config;

import com.breachpoint.Breachpoint;
import com.breachpoint.core.*;
import com.google.gson.*;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * config/breachpoint/economy.json, shop.json and match.json. Missing files are written with the defaults;
 * a broken file is logged and the previous values (or the defaults) stay in use.
 */
public final class BpConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static EconomySettings economy = EconomySettings.defaults();
    private static MatchSettings match = MatchSettings.defaults();
    private static List<ShopEntry> shop = defaultShop();

    private BpConfig() {}

    public static EconomySettings economy() { return economy; }
    public static MatchSettings match() { return match; }
    public static List<ShopEntry> shop() { return shop; }

    public static Optional<ShopEntry> shopEntry(String id) { return shop.stream().filter(e -> e.id().equals(id)).findFirst(); }

    /** The shop entry selling a TaCZ gun, used to give kill rewards by weapon category. */
    public static Optional<ShopEntry> entryForGun(String gunId) {
        return shop.stream().filter(e -> e.isGun() && e.itemId().equals(gunId)).findFirst();
    }

    public static void load() { load(FMLPaths.CONFIGDIR.get().resolve("breachpoint")); }

    public static void load(Path dir) {
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            Breachpoint.LOGGER.error("Could not create {}", dir, e);
        }
        economy = read(dir.resolve("economy.json"), economyJson(EconomySettings.defaults()), BpConfig::parseEconomy, economy);
        if (economy.equals(EconomySettings.previousDefaults())) {
            economy = upgradeEconomy(economy);
            try { Files.writeString(dir.resolve("economy.json"), GSON.toJson(economyJson(economy))); }
            catch (Exception ex) { Breachpoint.LOGGER.warn("Could not update economy.json", ex); }
        }
        match = read(dir.resolve("match.json"), GSON.toJsonTree(MatchSettings.defaults()), BpConfig::parseMatch, match);
        shop = read(dir.resolve("shop.json"), shopJson(defaultShop()), BpConfig::parseShop, shop);
    }

    /** match.json: missing values keep their defaults; every value must be at least 1. */
    public static MatchSettings parseMatch(JsonElement j) {
        JsonObject o = j.getAsJsonObject();
        MatchSettings d = MatchSettings.defaults();
        return new MatchSettings(positive(o, "buySeconds", d.buySeconds()), positive(o, "roundSeconds", d.roundSeconds()),
                positive(o, "bombSeconds", d.bombSeconds()), positive(o, "roundEndSeconds", d.roundEndSeconds()),
                positive(o, "roundsPerHalf", d.roundsPerHalf()), positive(o, "roundsToWin", d.roundsToWin()),
                positive(o, "gunDamagePercent", d.gunDamagePercent()), positive(o, "killTarget", d.killTarget()),
                positive(o, "deathmatchMinutes", d.deathmatchMinutes()));
    }

    private static int positive(JsonObject o, String key, int fallback) {
        if (!o.has(key)) return fallback;
        int v = o.get(key).getAsInt();
        if (v < 1) throw new IllegalArgumentException(key + " must be at least 1, was " + v);
        return v;
    }

    private interface Parser<T> { T parse(JsonElement e) throws Exception; }

    private static <T> T read(Path file, JsonElement defaults, Parser<T> parser, T previous) {
        try {
            if (!Files.exists(file)) Files.writeString(file, GSON.toJson(defaults));
            return parser.parse(JsonParser.parseString(Files.readString(file)));
        } catch (Exception e) {
            Breachpoint.LOGGER.error("Could not read {}; keeping the previous values: {}", file, e.toString());
            return previous;
        }
    }

    // ---- economy ----

    static JsonElement economyJson(EconomySettings s) {
        JsonObject o = GSON.toJsonTree(s).getAsJsonObject();
        JsonObject kill = new JsonObject();
        for (WeaponCategory c : WeaponCategory.values()) kill.addProperty(c.name().toLowerCase(Locale.ROOT), s.killReward(c));
        o.add("killReward", kill);
        return o;
    }

    /** A file still holding the old defaults gets the new ones; a file someone changed is kept. */
    static EconomySettings upgradeEconomy(EconomySettings s) {
        return s.equals(EconomySettings.previousDefaults()) ? EconomySettings.defaults() : s;
    }

    static EconomySettings parseEconomy(JsonElement e) {
        JsonObject o = e.getAsJsonObject();
        EconomySettings d = EconomySettings.defaults();
        Map<WeaponCategory, Integer> kill = new EnumMap<>(d.killReward());
        if (o.has("killReward")) {
            for (Map.Entry<String, JsonElement> k : o.getAsJsonObject("killReward").entrySet()) {
                kill.put(WeaponCategory.valueOf(k.getKey().toUpperCase(Locale.ROOT)), k.getValue().getAsInt());
            }
        }
        return new EconomySettings(i(o, "start", d.start()), i(o, "cap", d.cap()), i(o, "winElimination", d.winElimination()),
                i(o, "winBomb", d.winBomb()), i(o, "lossBase", d.lossBase()), i(o, "lossStep", d.lossStep()), i(o, "lossMax", d.lossMax()),
                i(o, "plantTeamBonus", d.plantTeamBonus()), i(o, "plantPlanterBonus", d.plantPlanterBonus()), Map.copyOf(kill),
                i(o, "teamKillPenalty", d.teamKillPenalty()));
    }

    private static int i(JsonObject o, String k, int d) { return o.has(k) ? o.get(k).getAsInt() : d; }

    // ---- shop ----

    static JsonElement shopJson(List<ShopEntry> entries) {
        JsonArray a = new JsonArray();
        for (ShopEntry e : entries) {
            JsonObject o = new JsonObject();
            o.addProperty("id", e.id());
            o.addProperty("name", e.name());
            o.addProperty("category", e.category().name().toLowerCase(Locale.ROOT));
            o.addProperty("price", e.price());
            e.team().ifPresent(t -> o.addProperty("team", t.name().toLowerCase(Locale.ROOT)));
            o.addProperty("kind", e.itemKind());
            if (!e.itemId().isEmpty()) o.addProperty("item", e.itemId());
            if (e.isGun()) {
                o.addProperty("spare_magazines", e.spareMagazines());
                o.addProperty("kill_category", e.killCategory().name().toLowerCase(Locale.ROOT));
            }
            if ("grenade".equals(e.itemKind())) o.addProperty("limit", e.carryLimit());
            a.add(o);
        }
        JsonObject root = new JsonObject();
        root.add("entries", a);
        return root;
    }

    public static String shopJsonString(List<ShopEntry> entries) { return new Gson().toJson(shopJson(entries)); }

    public static List<ShopEntry> parseShopString(String json) { return parseShop(JsonParser.parseString(json)); }

    static List<ShopEntry> parseShop(JsonElement root) {
        List<ShopEntry> out = new ArrayList<>();
        for (JsonElement el : root.getAsJsonObject().getAsJsonArray("entries")) {
            JsonObject o = el.getAsJsonObject();
            String kind = o.get("kind").getAsString();
            ShopCategory cat = ShopCategory.valueOf(o.get("category").getAsString().toUpperCase(Locale.ROOT));
            out.add(new ShopEntry(o.get("id").getAsString(), o.get("name").getAsString(), cat, o.get("price").getAsInt(),
                    o.has("team") ? Optional.of(Side.valueOf(o.get("team").getAsString().toUpperCase(Locale.ROOT))) : Optional.empty(),
                    kind, o.has("item") ? o.get("item").getAsString() : "",
                    o.has("spare_magazines") ? o.get("spare_magazines").getAsInt() : "gun".equals(kind) ? 2 : 0,
                    o.has("kill_category") ? WeaponCategory.valueOf(o.get("kill_category").getAsString().toUpperCase(Locale.ROOT))
                            : "grenade".equals(kind) ? WeaponCategory.GRENADE : WeaponCategory.OTHER,
                    o.has("limit") ? o.get("limit").getAsInt() : 1));
        }
        return List.copyOf(out);
    }

    // ---- defaults ----

    private static ShopEntry gun(String id, String name, ShopCategory c, int price, Side team, WeaponCategory k) {
        return new ShopEntry(id, name, c, price, Optional.ofNullable(team), "gun", "tacz:" + id, 2, k, 1);
    }

    private static ShopEntry other(String id, String name, ShopCategory c, int price, Side team, String kind, String item, int limit) {
        return new ShopEntry(id, name, c, price, Optional.ofNullable(team), kind, item, 0,
                "grenade".equals(kind) ? WeaponCategory.GRENADE : WeaponCategory.OTHER, limit);
    }

    public static List<ShopEntry> defaultShop() {
        ShopCategory P = ShopCategory.PISTOLS, S = ShopCategory.SMGS, SH = ShopCategory.SHOTGUNS, R = ShopCategory.RIFLES,
                SN = ShopCategory.SNIPERS, H = ShopCategory.HEAVY, G = ShopCategory.GEAR, N = ShopCategory.GRENADES;
        return List.of(
                gun("glock_17", "Glock 17", P, 200, null, WeaponCategory.PISTOL),
                gun("p320", "P320", P, 200, null, WeaponCategory.PISTOL),
                gun("cz75", "CZ 75", P, 500, null, WeaponCategory.PISTOL),
                gun("deagle", "Desert Eagle", P, 700, null, WeaponCategory.PISTOL),
                gun("ump45", "UMP-45", S, 1200, null, WeaponCategory.SMG),
                gun("hk_mp5a5", "MP5A5", S, 1500, null, WeaponCategory.SMG),
                gun("vector45", "Vector .45", S, 1700, null, WeaponCategory.SMG),
                gun("p90", "P90", S, 2350, null, WeaponCategory.SMG),
                gun("m870", "M870", SH, 1050, null, WeaponCategory.SHOTGUN),
                gun("m1014", "M1014", SH, 2000, null, WeaponCategory.SHOTGUN),
                gun("sks_tactical", "SKS Tactical", R, 1800, null, WeaponCategory.RIFLE),
                gun("ak47", "AK-47", R, 2700, Side.ATTACKERS, WeaponCategory.RIFLE),
                gun("m4a1", "M4A1", R, 2900, Side.DEFENDERS, WeaponCategory.RIFLE),
                gun("aug", "AUG", R, 3000, null, WeaponCategory.RIFLE),
                gun("m700", "M700", SN, 1700, null, WeaponCategory.SNIPER),
                gun("ai_awp", "AWP", SN, 4750, null, WeaponCategory.SNIPER),
                gun("m249", "M249", H, 5200, null, WeaponCategory.HEAVY),
                other("vest", "Kevlar Vest", G, 650, null, "armor_vest", "", 1),
                other("vest_helmet", "Kevlar + Helmet", G, 1000, null, "armor_helmet", "", 1),
                other("defuse_kit", "Defuse Kit", G, 400, Side.DEFENDERS, "defuse_kit", "", 1),
                other("frag", "Frag Grenade", N, 300, null, "grenade", "frag", 1),
                other("smoke", "Smoke Grenade", N, 300, null, "grenade", "smoke", 1),
                other("flash", "Flashbang", N, 200, null, "grenade", "flash", 2));
    }
}
