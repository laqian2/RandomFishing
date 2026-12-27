"""最後的修整，蓋過前面的。眼睛不貼邊：四周至少一圈是身體。身體的邊緣不能有缺口。
Final touch-ups, applied last. Eyes keep body on every side, and body outlines have no gaps."""
from common import R
def P(id,s):
    g=R[id][0]
    for t in s.split():
        c,q=t.split(':')
        for a in q.split(';'):
            x,y=map(int,a.split(',')); g[y][x]=c
# ---- 眼睛往內移
P('mackerel','l:2,11 m:4,11;3,12')
P('glass_ray','g:4,7;7,7 e:5,7 w:6,7')
P('hatchetfish','d:3,5;2,6 w:4,5 e:5,5;3,6;4,6')
P('giant_isopod','l:1,9 w:2,9 e:3,9')
P('box_puffer','l:2,6 e:3,6 w:4,6')
P('sunset_mola','o:1,7;1,8;1,9;2,11')
P('mudskipper','.:3,5;4,5 o:2,4;3,4;4,4;1,5;5,5;1,6;5,6;1,7 m:2,5;3,5;4,5;2,6;4,6;2,7;3,7;4,7;5,7 l:2,7 e:3,6')
P('flounder','m:4,7;4,9 w:5,7;5,9 e:6,7;6,9')
for k in 'driftwood_bass tide_elder cloud_trout eyeblossom_koi castaway_cod developer_fish'.split(): P(k,'m:2,11 e:3,11')
P('goat_fish','m:2,11 e:3,11'); P('river_god','m:2,11 k:3,11'); P('fox_trout','m:2,10;5,7 e:3,10')
P('echo_char','m:2,12 e:3,12'); P('fish_with_hat','m:2,12 e:3,12'); P('upside_cod','m:2,4')
P('old_boot_carp','b:4,3 c:5,3 k:6,3 e:7,3')
P('sunflower_bass','B:4,7 e:5,7 w:6,7')
P('cow_fish','w:3,6 e:4,6'); P('leaf_fish','m:2,7 e:3,7 w:4,7'); P('acorn_darter','l:1,7 e:2,7')
P('birch_whitefish','l:3,10;4,10;3,12;4,12 m:4,11;5,11')
P('lily_gourami','l:4,8 e:5,8 o:11,11'); P('witch_kettle_fish','m:4,5 e:5,5 w:6,5')
P('mirage_carp','m:3,11 e:4,11 o:1,10;0,13;6,13')
P('pharaoh_perch','o:0,10;0,11 m:1,10 e:2,10;3,10')
P('dozing_cloud_carp','h:1,9;2,9 e:3,9;4,9'); P('lost_kite_fish','h:2,7 e:4,7')
P('updraft_ray','h:1,7 l:1,9 e:4,7;4,9'); P('string_thief_bream','l:2,6 e:4,6 o:13,9')
P('islet_grouper','h:2,8 e:3,8 o:13,11;10,13'); P('raincloud_catfish','l:3,5 e:4,5 o:2,8;11,10')
P('seal_faced_fish','l:3,5 e:4,5 .:0,9 o:11,13'); P('hand_warmer_fish','m:2,9 e:3,9')
P('glowberry_fish','l:1,9 e:3,9'); P('bone_pike','b:2,12 e:3,12')
P('half_grilled_cod','h:1,6 e:3,6'); P('soot_minnow','l:1,8 e:3,8'); P('ember_goby','h:2,7 e:3,7')
P('magma_eel','l:2,4 e:3,4 o:4,12'); P('soul_flounder','h:3,5 e:4,5')
P('crimson_cap_snapper','h:2,7 e:3,7'); P('warped_koi','h:2,6 e:3,6 o:13,9')
P('pearl_goby','l:1,8'); P('shulker_bass','y:2,9 e:3,9 w:4,9 o:12,14')
P('dragon_fry','l:2,8;2,9 w:3,8 e:4,8;3,9;4,9'); P('sakura_hime','h:2,10 e:3,10')
P('elder_thunder','m:3,7 e:4,7;5,7 o:11,15'); P('world_serpent','m:1,12 e:2,12')
P('molten_heart_dragon','h:2,6 e:4,6')
# ---- 補邊緣
P('pebble_goby','o:1,9'); P('moonfish','o:2,5;1,7;1,8;1,9'); P('captains_marlin','o:13,0'); P('whale_fry','o:5,13')
P('lantern_eel','o:12,13'); P('gulper','o:14,2'); P('clown_goby','o:10,13'); P('coral_sage','o:7,3')
P('seahorse_knight','o:5,15;6,15;7,15'); P('icicle_gar','.:4,10;9,10 o:3,10;8,7;7,7;8,11;2,14;4,14 m:4,10;5,10 l:6,10 h:7,10')
P('icicle_gar','o:8,10 .:8,11'); P('tide_elder','o:5,14'); P('river_god','o:1,14;5,14'); P('forest_spirit','o:8,3')
P('lungfish','o:6,12'); P('buried_sun','o:9,2'); P('yeti_catfish','W:7,11 o:5,14;8,14 .:4,14;7,14')
P('cloud_trout','o:3,14'); P('echo_char','o:8,3'); P('sky_carp','o:1,10;6,14'); P('dripstone_gar','o:2,14;3,14;4,14')
P('axolotl_dad','o:2,12'); P('eyeblossom_koi','o:10,10'); P('mycelium_emperor','o:11,14'); P('business_fish','o:12,10')
P('developer_fish','o:5,5;6,5;7,5;3,14'); P('chorus_puffer','o:4,3;5,3;12,4'); P('elytra_ray','o:8,12')
P('moonlit_kun','o:14,3'); P('cloud_kun','o:10,11')
