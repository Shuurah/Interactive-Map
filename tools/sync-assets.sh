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
  cp "$src"/site/assets/sidebar.webp "$dst/assets/" 2>/dev/null || true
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
