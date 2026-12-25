#!/bin/bash
# Copy the light part of each site (UI + json data) into the app's assets
set -e
cd "$(dirname "$0")/.."
sync_one() {
  src=$1; dst=app/src/main/assets/$2
  # pin data lives in the .db instead of the APK
  dbdata=1
  rm -rf "$dst"; mkdir -p "$dst/data" "$dst/assets"
  cp "$src/site/index.html" "$dst/"
  cp -r "$src/site/vendor" "$dst/"
  mkdir -p "$dst/assets/fonts"; [ -d "$src/site/assets/fonts" ] && cp "$src"/site/assets/fonts/* "$dst/assets/fonts/" || true
  cp "$src/site/assets/logo.png" "$src/site/assets/markers.png" "$dst/assets/"
  cp "$src"/site/assets/divider.* "$src"/site/assets/sidebar-bg.jpg "$dst/assets/" 2>/dev/null || true
  cp "$src"/site/assets/*.webp "$dst/assets/" 2>/dev/null || true
  [ -d "$src/site/assets/icons" ] && cp -r "$src/site/assets/icons" "$dst/assets/"
  [ -d "$src/site/assets/glyphs" ] && cp -r "$src/site/assets/glyphs" "$dst/assets/"
  [ $dbdata = 1 ] && return 0
  for f in game categories locations marker-positions regions; do [ -f "$src/site/data/$f.json" ] && cp "$src/site/data/$f.json" "$dst/data/" || true; done
  for d in "$src"/site/data/*/; do
    if [ -d "$d" ]; then mkdir -p "$dst/data/$(basename "$d")"; cp "$d"*.json "$dst/data/$(basename "$d")/"; fi
  done
}
sync_one /home/20017755/interactive_map/totk totk
sync_one /home/20017755/interactive_map/botw botw
sync_one /home/20017755/interactive_map/lttp lttp
sync_one /home/20017755/interactive_map/loz loz
sync_one /home/20017755/interactive_map/cyberpunk cyberpunk
sync_one /home/20017755/interactive_map/tunic tunic
sync_one /home/20017755/interactive_map/hollow_knight hollow_knight
sync_one /home/20017755/interactive_map/silksong silksong
sync_one /home/20017755/interactive_map/subnautica subnautica
sync_one /home/20017755/interactive_map/subnautica_bz subnautica_bz
sync_one /home/20017755/interactive_map/phantom_hourglass phantom_hourglass
sync_one /home/20017755/interactive_map/skyrim skyrim
sync_one /home/20017755/interactive_map/zelda_la zelda_la
sync_one /home/20017755/interactive_map/zelda_EoW zelda_eow
sync_one /home/20017755/interactive_map/zelda_ww zelda_ww
sync_one /home/20017755/interactive_map/zelda_albw zelda_albw
sync_one /home/20017755/interactive_map/zelda_taol zelda_taol
sync_one /home/20017755/interactive_map/big_walk big_walk
sync_one /home/20017755/interactive_map/mk_world mk_world
sync_one /home/20017755/interactive_map/dredge dredge
sync_one /home/20017755/interactive_map/luigis_mansion luigis_mansion
sync_one /home/20017755/interactive_map/gta_sa gta_sa
sync_one /home/20017755/interactive_map/gta_vc gta_vc
sync_one /home/20017755/interactive_map/gta_3 gta_3
sync_one /home/20017755/interactive_map/pkm_rby pkm_rby
sync_one /home/20017755/interactive_map/gta_1 gta_1
sync_one /home/20017755/interactive_map/gta_2 gta_2
sync_one /home/20017755/interactive_map/gta_4 gta_4
sync_one /home/20017755/interactive_map/gta_cw gta_cw
sync_one /home/20017755/interactive_map/gta_5 gta_5
sync_one /home/20017755/interactive_map/gta_6 gta_6
sync_one /home/20017755/interactive_map/pragmata pragmata
sync_one /home/20017755/interactive_map/subnautica_2 subnautica_2
sync_one /home/20017755/interactive_map/luigis_mansion_3 luigis_mansion_3
sync_one /home/20017755/interactive_map/luigis_mansion_2 luigis_mansion_2
sync_one /home/20017755/interactive_map/sable sable
sync_one /home/20017755/interactive_map/wow_forever wow_forever
sync_one /home/20017755/interactive_map/wow wow
sync_one /home/20017755/interactive_map/pokopia pokopia
sync_one /home/20017755/interactive_map/slime_rancher_2 slime_rancher_2
sync_one /home/20017755/interactive_map/elden_ring_nightreign elden_ring_nightreign
sync_one /home/20017755/interactive_map/pokemon_legend_z_a pokemon_legend_z_a
sync_one /home/20017755/interactive_map/clair_obscur_exp_33 clair_obscur_exp_33
sync_one /home/20017755/interactive_map/donkey_kong_bananza donkey_kong_bananza
sync_one /home/20017755/interactive_map/satisfactory satisfactory
sync_one /home/20017755/interactive_map/palworld palworld
sync_one /home/20017755/interactive_map/hogwarts_legacy hogwarts_legacy
sync_one /home/20017755/interactive_map/slime_rancher slime_rancher
sync_one /home/20017755/interactive_map/zelda_oot_remake zelda_oot_remake
sync_one /home/20017755/interactive_map/phantom-blade-zero phantom_blade_zero
sync_one /home/20017755/interactive_map/ff_resonance ff_resonance
sync_one /home/20017755/interactive_map/castelvania_belmonts_curses castelvania_belmonts_curses
sync_one /home/20017755/interactive_map/pkm_legend_arceus pkm_legend_arceus
sync_one /home/20017755/interactive_map/pkm_scarlet_violet pkm_scarlet_violet
sync_one /home/20017755/interactive_map/pkm_fire_red_leaf_green pkm_fire_red_leaf_green
sync_one /home/20017755/interactive_map/kingdom_heart_3 kingdom_heart_3
sync_one /home/20017755/interactive_map/control_resonant control_resonant
sync_one /home/20017755/interactive_map/silent_hill_townfall silent_hill_townfall
sync_one /home/20017755/interactive_map/the_blood_of_dawnwalker the_blood_of_dawnwalker
sync_one /home/20017755/interactive_map/mortal_shell_2 mortal_shell_2
sync_one /home/20017755/interactive_map/onimusha_way_of_the_sword onimusha_way_of_the_sword
sync_one /home/20017755/interactive_map/croc_legend_of_gobbos croc_legend_of_gobbos
sync_one /home/20017755/interactive_map/beast_of_reincarnation beast_of_reincarnation
sync_one /home/20017755/interactive_map/assassins_creed_black_flag_resynced assassins_creed_black_flag_resynced
sync_one /home/20017755/interactive_map/007_first_light 007_first_light
sync_one /home/20017755/interactive_map/metal_gear_solid_peace_walker metal_gear_solid_peace_walker
sync_one /home/20017755/interactive_map/forza_horizon_6 forza_horizon_6
sync_one /home/20017755/interactive_map/mina_the_hollower mina_the_hollower
sync_one /home/20017755/interactive_map/metal_gear_solid_5 metal_gear_solid_5
sync_one /home/20017755/interactive_map/the_adventures_of_elliot the_adventures_of_elliot
sync_one /home/20017755/interactive_map/goat_simulator_3 goat_simulator_3
sync_one /home/20017755/interactive_map/crimson_desert crimson_desert
