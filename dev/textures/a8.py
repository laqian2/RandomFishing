"""最後的修整，蓋過前面的。眼睛不壓在黑框上。身體的邊緣不能有缺口。
Final touch-ups, applied last. Eyes do not touch the outline side-on, and body outlines have no gaps."""
from common import R
def P(id,s):
    g=R[id][0]
    for t in s.split():
        c,q=t.split(':')
        for a in q.split(';'):
            x,y=map(int,a.split(',')); g[y][x]=c
# ---- 眼睛直接壓在黑框上的才移，而且只移到剛好離開。斜斜碰到的看起來沒問題，不要動
P('hatchetfish','d:3,5;2,6 w:4,5 e:5,5;3,6;4,6')
P('giant_isopod','l:1,9 w:2,9 e:3,9')
P('box_puffer','l:2,6 e:3,6 w:4,6')
P('sunflower_bass','B:4,7 e:5,7 w:6,7')
P('acorn_darter','l:1,7 e:2,7')
P('pharaoh_perch','o:0,10;0,11 m:1,10 e:2,10;3,10')
P('dozing_cloud_carp','h:1,9 e:2,9;3,9'); P('lost_kite_fish','h:2,7 e:3,7')
P('updraft_ray','h:1,7;2,7 l:1,9;2,9 e:3,7;3,9'); P('string_thief_bream','l:2,6 e:3,6')
P('glowberry_fish','l:1,9 e:3,9')
P('half_grilled_cod','h:1,6 e:3,6'); P('soot_minnow','l:1,8 e:3,8'); P('magma_eel','l:2,4 e:3,4'); P('pearl_goby','l:1,8')
P('dragon_fry','l:2,8;2,9 w:3,8 e:4,8;3,9;4,9'); P('sakura_hime','h:2,10 e:3,10')
P('world_serpent','m:1,12 e:2,12'); P('molten_heart_dragon','h:2,6 e:3,6')
P('fox_trout','m:5,7')  # 多出來的一顆黑點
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
P('sunset_mola','o:1,7;1,8;1,9;2,11'); P('lily_gourami','o:11,11'); P('mirage_carp','o:1,10;0,13;6,13')
P('string_thief_bream','o:13,9'); P('islet_grouper','o:13,11;10,13'); P('raincloud_catfish','o:2,8;11,10')
P('seal_faced_fish','.:0,9 o:11,13'); P('magma_eel','o:4,12'); P('warped_koi','o:13,9'); P('shulker_bass','o:12,14'); P('elder_thunder','o:11,15')
# ---- 置中：上下或左右的空白差兩格以上就挪到中間
def middle(id):
    g,p=R[id]; ys=[y for y in range(16) if any(c!='.' for c in g[y])]; xs=[x for x in range(16) if any(g[y][x]!='.' for y in range(16))]
    dx,dy=[int((15-max(q)-min(q))/2) for q in(xs,ys)]
    if dx or dy: R[id]=([[g[y-dy][x-dx] if 0<=y-dy<16 and 0<=x-dx<16 else '.' for x in range(16)] for y in range(16)],p)
    return dx,dy
MOVED={k:m for k in list(R) if (m:=middle(k))!=(0,0)}
