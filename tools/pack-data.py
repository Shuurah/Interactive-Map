#!/usr/bin/env python3
"""Pack a site's tiles/ and assets/media/ into one SQLite file the app reads (files(path, data))."""
import os, sqlite3, sys

site, out = sys.argv[1], sys.argv[2]
if os.path.exists(out):
    os.remove(out)
db = sqlite3.connect(out)
db.execute("PRAGMA journal_mode=OFF")
# stamp the game into the header so the app can refuse a db of another game
IDS = ["totk", "botw", "lttp", "loz", "cyberpunk", "tunic", "hollow_knight", "silksong", "subnautica", "subnautica_bz", "phantom_hourglass", "skyrim", "zelda_la", "zelda_eow", "zelda_ww", "zelda_albw", "zelda_taol", "big_walk", "mk_world", "dredge", "luigis_mansion", "gta_sa", "gta_vc", "gta_3", "pkm_rby", "gta_1", "gta_2", "gta_4", "gta_cw", "gta_5", "gta_6", "pragmata", "subnautica_2", "luigis_mansion_3", "luigis_mansion_2", "sable", "wow_forever", "wow", "pokopia", "slime_rancher_2", "elden_ring_nightreign", "pokemon_legend_z_a", "clair_obscur_exp_33", "donkey_kong_bananza", "satisfactory", "palworld", "hogwarts_legacy", "slime_rancher", "zelda_oot_remake", "phantom_blade_zero", "ff_resonance", "castelvania_belmonts_curses", "pkm_legend_arceus", "pkm_scarlet_violet", "pkm_fire_red_leaf_green", "kingdom_heart_3", "control_resonant", "silent_hill_townfall", "the_blood_of_dawnwalker", "mortal_shell_2", "onimusha_way_of_the_sword", "croc_legend_of_gobbos", "beast_of_reincarnation", "assassins_creed_black_flag_resynced", "007_first_light", "metal_gear_solid_peace_walker", "forza_horizon_6", "mina_the_hollower", "metal_gear_solid_5", "the_adventures_of_elliot", "goat_simulator_3", "crimson_desert"]
game = os.path.basename(out)[:-3]
if game in IDS:
    db.execute(f"PRAGMA application_id={0x4D415000 + IDS.index(game) + 1}")
db.execute("PRAGMA synchronous=OFF")
db.execute("CREATE TABLE files (path TEXT PRIMARY KEY, data BLOB) WITHOUT ROWID")
n = 0
for sub in ("tiles", os.path.join("assets", "media"), "data"):
    for root, _, names in os.walk(os.path.join(site, sub)):
        for name in names:
            full = os.path.join(root, name)
            rel = os.path.relpath(full, site).replace(os.sep, "/")
            with open(full, "rb") as f:
                db.execute("INSERT INTO files VALUES (?,?)", (rel, f.read()))
            n += 1
            if n % 50000 == 0:
                db.commit()
                print(n, "files", flush=True)
db.commit()
db.execute("VACUUM")
db.close()
print(f"{n} files -> {out} ({os.path.getsize(out) / 1e6:.0f} MB)")
