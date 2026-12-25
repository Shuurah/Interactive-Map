package com.interactivemap.app;

import android.content.Context;
import java.io.File;

final class Games {
    static final String[] IDS = {"totk", "botw", "lttp", "loz", "cyberpunk", "tunic", "hollow_knight", "silksong", "subnautica", "subnautica_bz", "phantom_hourglass", "skyrim", "zelda_la", "zelda_eow", "zelda_ww", "zelda_albw", "zelda_taol", "big_walk", "mk_world", "dredge", "luigis_mansion", "gta_sa", "gta_vc", "gta_3", "pkm_rby", "gta_1", "gta_2", "gta_4", "gta_cw", "gta_5", "gta_6", "pragmata", "subnautica_2", "luigis_mansion_3", "luigis_mansion_2", "sable", "wow_forever", "wow", "pokopia", "slime_rancher_2", "elden_ring_nightreign", "pokemon_legend_z_a", "clair_obscur_exp_33", "donkey_kong_bananza", "satisfactory", "palworld", "hogwarts_legacy", "slime_rancher", "zelda_oot_remake", "phantom_blade_zero", "ff_resonance", "castelvania_belmonts_curses", "pkm_legend_arceus", "pkm_scarlet_violet", "pkm_fire_red_leaf_green", "kingdom_heart_3", "control_resonant", "silent_hill_townfall", "the_blood_of_dawnwalker", "mortal_shell_2", "onimusha_way_of_the_sword", "croc_legend_of_gobbos", "beast_of_reincarnation", "assassins_creed_black_flag_resynced", "007_first_light", "metal_gear_solid_peace_walker", "forza_horizon_6", "mina_the_hollower", "metal_gear_solid_5", "the_adventures_of_elliot", "goat_simulator_3", "crimson_desert"};
    static final String[] NAMES = {
        "The Legend of Zelda: Tears of the Kingdom", "The Legend of Zelda: Breath of the Wild", "The Legend of Zelda: A Link to the Past", "The Legend of Zelda", "Cyberpunk 2077", "TUNIC", "Hollow Knight", "Hollow Knight: Silksong", "Subnautica", "Subnautica: Below Zero", "The Legend of Zelda: Phantom Hourglass", "Skyrim", "The Legend of Zelda: Link's Awakening", "The Legend of Zelda: Echoes of Wisdom", "The Legend of Zelda: The Wind Waker", "The Legend of Zelda: A Link Between Worlds", "Zelda II: The Adventure of Link", "Big Walk", "Mario Kart World", "DREDGE", "Luigi's Mansion", "Grand Theft Auto: San Andreas", "Grand Theft Auto: Vice City", "Grand Theft Auto III", "Pokémon Red, Blue & Yellow", "Grand Theft Auto", "Grand Theft Auto 2", "Grand Theft Auto IV", "GTA: Chinatown Wars", "Grand Theft Auto V", "Grand Theft Auto VI", "Pragmata", "Subnautica 2", "Luigi's Mansion 3", "Luigi's Mansion 2", "Sable", "World of Warcraft Forever", "World of Warcraft", "Pokémon Pokopia", "Slime Rancher 2", "Elden Ring Nightreign", "Pokémon Legends: Z-A", "Clair Obscur: Expedition 33", "Donkey Kong Bananza", "Satisfactory", "Palworld", "Hogwarts Legacy", "Slime Rancher", "Zelda: Ocarina of Time (Switch 2 Remake)", "Phantom Blade Zero", "Final Fantasy Resonance", "Castlevania: Belmont's Curse", "Pokémon Legends: Arceus", "Pokémon Scarlet & Violet", "Pokémon FireRed/LeafGreen", "Kingdom Hearts III", "CONTROL Resonant", "SILENT HILL: Townfall", "The Blood of Dawnwalker", "Mortal Shell II", "Onimusha: Way of the Sword", "Croc: The Legend of the Gobbos", "Beast of Reincarnation", "Assassin's Creed Black Flag Resynced", "007 First Light", "Metal Gear Solid: Peace Walker", "Forza Horizon 6", "Mina the Hollower", "Metal Gear Solid V: The Phantom Pain", "The Adventures of Elliot", "Goat Simulator 3", "Crimson Desert"};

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
        File dir = c.getExternalFilesDir(null);
        // ENOTDIR: the folder path may exist as a plain file; remove it and recreate the folder
        if (dir != null && !dir.isDirectory()) {
            if (dir.exists()) dir.delete();
            dir.mkdirs();
        }
        if (dir == null || !dir.isDirectory()) dir = c.getFilesDir();
        return new File(dir, game + ".db");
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
