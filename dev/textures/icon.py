"""材質包的圖標（遊戲裡「伺服器資源包」旁邊那張）。32x32 畫好再放大四倍。用金鯉，月亮當背景"""
import io, math
from PIL import Image
import a1, a2, a3, a4
from common import img
H = lambda c: tuple(int(c[i:i+2], 16) for i in (0, 2, 4)) + (255,)
SKY = ['1b2740', '20304c', '263a59', '2d4566']; SEA = ['27506e', '21445f', '1b3850', '162d42']
def icon():
    im = Image.new('RGBA', (32, 32)); p = im.load()
    for y in range(32):
        for x in range(32):
            # 天空一層一層變亮，交界用錯開的點過渡
            k = y / 5.6; b = int(k) + ((k % 1 > .72) and (x + y) % 2 == 0); p[x, y] = H(SKY[min(3, b)])
            d = math.hypot(x - 16, y - 12.5)
            if d < 10.6: p[x, y] = H('3a5474')
            if d < 9.3: p[x, y] = H('b9cfdd')
            if d < 9.3 and (x - 16) + (y - 12.5) > 7.2: p[x, y] = H('93b2c8')
    for x, y in ((11, 7), (12, 7), (11, 8), (21, 16), (20, 17), (21, 17), (14, 18), (19, 5)): p[x, y] = H('93b2c8')
    for x, y in ((3, 4), (27, 3), (29, 10), (5, 13), (2, 9), (24, 1)): p[x, y] = H('c9d6e6')
    for y in range(23, 32):
        for x in range(32):
            w = 23 + (1 if (x // 3) % 3 == 1 else 0)
            if y >= w: p[x, y] = H(SEA[min(3, (y - w) // 2)])
            if y == w: p[x, y] = H('7fb0c4')
    # 月亮在水裡的倒影
    for y, a, b in ((25, 11, 15), (25, 18, 21), (27, 13, 19), (29, 10, 14), (29, 17, 20), (30, 15, 17)):
        for x in range(a, b): p[x, y] = H('8fb0c6')
    f = img('gold_koi').convert('RGBA'); q = f.load()
    # 深色外框，縮小了也看得清楚
    at = (8, 5)
    for y in range(16):
        for x in range(16):
            if q[x, y][3] > 127:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)): p[at[0]+x+dx, at[1]+y+dy] = H('4a2f1c')
    for y in range(16):
        for x in range(16):
            if q[x, y][3] > 127: p[at[0]+x, at[1]+y] = q[x, y][:3] + (255,)
    # 躍出水面的水花
    for x, y in ((6, 21), (5, 19), (9, 22), (12, 21), (4, 22), (13, 23), (7, 23), (8, 23), (10, 23)): p[x, y] = H('dcecf2')
    # 浮標
    for x, y, c in ((26, 21, 'e9ecec'), (26, 20, 'e9ecec'), (25, 22, 'c0392b'), (26, 22, 'd9503f'), (27, 22, 'a32c20'), (25, 23, 'e9ecec'), (26, 23, 'ffffff'), (27, 23, 'cfd6d8'), (24, 24, 'dcecf2'), (28, 24, 'dcecf2')): p[x, y] = H(c)
    for i in range(32):
        for a, b in ((i, 0), (0, i), (i, 31), (31, i)): p[a, b] = H('0f1826')
    b = io.BytesIO(); im.resize((128, 128), Image.NEAREST).save(b, 'PNG', optimize=True); return b.getvalue()
if __name__ == '__main__': open('/tmp/icon.png', 'wb').write(icon())
