package com.interactivemap.app;

import android.content.Context;
import java.io.File;

final class Games {
    static final String[] IDS = {"totk", "botw", "lttp", "loz", "cyberpunk", "tunic", "hollow_knight", "silksong", "subnautica", "subnautica_bz", "phantom_hourglass", "skyrim", "zelda_la", "zelda_eow", "zelda_ww", "zelda_albw", "zelda_taol", "big_walk", "mk_world", "dredge", "luigis_mansion", "gta_sa", "gta_vc", "gta_3", "pkm_rby", "gta_1", "gta_2", "gta_4", "gta_cw", "gta_5", "gta_6", "pragmata", "subnautica_2", "luigis_mansion_3", "luigis_mansion_2", "sable", "wow_forever", "wow"};
    static final String[] NAMES = {
        "The Legend of Zelda: Tears of the Kingdom", "The Legend of Zelda: Breath of the Wild", "The Legend of Zelda: A Link to the Past", "The Legend of Zelda", "Cyberpunk 2077", "TUNIC", "Hollow Knight", "Hollow Knight: Silksong", "Subnautica", "Subnautica: Below Zero", "The Legend of Zelda: Phantom Hourglass", "Skyrim", "The Legend of Zelda: Link's Awakening", "The Legend of Zelda: Echoes of Wisdom", "The Legend of Zelda: The Wind Waker", "The Legend of Zelda: A Link Between Worlds", "Zelda II: The Adventure of Link", "Big Walk", "Mario Kart World", "DREDGE", "Luigi's Mansion", "Grand Theft Auto: San Andreas", "Grand Theft Auto: Vice City", "Grand Theft Auto III", "Pokémon Red, Blue & Yellow", "Grand Theft Auto", "Grand Theft Auto 2", "Grand Theft Auto IV", "GTA: Chinatown Wars", "Grand Theft Auto V", "Grand Theft Auto VI", "Pragmata", "Subnautica 2", "Luigi's Mansion 3", "Luigi's Mansion 2", "Sable", "World of Warcraft Forever", "World of Warcraft"};

    // A real map db is a SQLite file; a failed download is often a small HTML page.
    static boolean isDatabase(File f) {
        if (!f.isFile() || f.length() < 100) return false;
        byte[] h = new byte[15];
        try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
            if (in.read(h) != 15) return false;
        } catch (java.io.IOException e) {
            return false;
        }
        return new String(h, java.nio.charset.StandardCharsets.US_ASCII).equals("SQLite format 3");
    }

    // each packed db carries its game in the SQLite header (application_id, offset 68); 0 = older db without a stamp
    static int appId(String game) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(game)) return 0x4D415000 + i + 1;
        return 0;
    }

    // null when the first bytes of a file look like the database of this game, else the reason it was rejected
    static String verifyHeader(byte[] h, int n, String game) {
        if (n < 100 || !new String(h, 0, 15, java.nio.charset.StandardCharsets.US_ASCII).equals("SQLite format 3"))
            return "this is not a map database";
        int id = ((h[68] & 255) << 24) | ((h[69] & 255) << 16) | ((h[70] & 255) << 8) | (h[71] & 255);
        if (id == 0 || id == appId(game)) return null;
        int i = id - 0x4D415000 - 1;
        String other = i >= 0 && i < IDS.length ? NAMES[i] : "another application";
        return "wrong database: this file is for " + other + ", not " + NAMES[java.util.Arrays.asList(IDS).indexOf(game)];
    }

    static String verifyFile(File f, String game) {
        byte[] h = new byte[100];
        int n = 0;
        try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
            int r;
            while (n < 100 && (r = in.read(h, n, 100 - n)) > 0) n += r;
        } catch (java.io.IOException e) {
            return "could not read the file";
        }
        return verifyHeader(h, n, game);
    }

    static File dbFile(Context c, String game) {
        return new File(c.getExternalFilesDir(null), game + ".db");
    }

    private static String norm(String s) {
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "").toLowerCase().replaceAll("[^a-z0-9]", "");
    }

    // Case, spaces and punctuation are ignored; also matches the id, the initials
    // (totk, alttp) and queries whose words each start a word of the name.
    static boolean matches(int i, String query) {
        String q = norm(query);
        if (q.isEmpty()) return true;
        String name = NAMES[i];
        if (norm(name).contains(q) || IDS[i].contains(q)) return true;
        StringBuilder all = new StringBuilder(), noArticle = new StringBuilder();
        for (String w : name.split("[^A-Za-z0-9]+")) {
            if (w.isEmpty()) continue;
            all.append(Character.toLowerCase(w.charAt(0)));
            if (!w.equalsIgnoreCase("a")) noArticle.append(Character.toLowerCase(w.charAt(0)));
        }
        if (all.toString().contains(q) || noArticle.toString().contains(q)
            || ("a" + noArticle).contains(q)) return true;
        for (String t : query.trim().toLowerCase().split("\\s+")) {
            boolean ok = false;
            for (String w : name.toLowerCase().split("[^a-z0-9]+")) if (w.startsWith(norm(t))) ok = true;
            if (!ok) return false;
        }
        return true;
    }

    private Games() {}
}
