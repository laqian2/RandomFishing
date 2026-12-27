"""畫好的魚做成材質包。用法：python3 build.py <misode/mcmeta 的 26.3-assets 資料夾>
Builds the resource pack: python3 build.py <checkout of misode/mcmeta, tag 26.3-assets>"""
import sys, os, re, json, io, zipfile, hashlib, yaml
HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.join(HERE, '..', '..'); sys.path.insert(0, HERE)
import a1, a2, a3, a4, a5, a6, a7, a8, b1
from icon import icon
from common import R, img
names = re.search(r'FISH = paths\("fish", (.*?)\)', open(ROOT + '/src/main/java/me/qian2/fishing/FishingPlugin.java', encoding='utf-8').read()).group(1)
fish = {}
for n in re.findall(r'"(\w+)"', names):
    if n != 'example': fish.update(yaml.safe_load(open(ROOT + f'/src/main/resources/fish/{n}.yml', encoding='utf-8')))
extra = set(R) - set(fish) - set(b1.THINGS); assert not extra, extra
files = {'pack.mcmeta': json.dumps({'pack': {'description': 'RandomFishing by qian2', 'min_format': 97, 'max_format': 999}}), 'pack.png': icon()}
bases = {}
for k, f in {**fish, **{k: {'item': v} for k, v in b1.THINGS.items()}}.items():
    if k not in R: continue
    b = io.BytesIO(); img(k).save(b, "PNG", optimize=True)
    files[f'assets/randomfishing/textures/item/{k}.png'] = b.getvalue()
    files[f'assets/randomfishing/models/item/{k}.json'] = json.dumps({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'randomfishing:item/{k}'}})
    bases.setdefault((f.get('model') or f.get('item', 'cod')).split('[')[0], []).append(k)
# 原版的樣子放在最後，沒有標記的物品完全不受影響
for b, ks in bases.items():
    d = json.load(open(f'{sys.argv[1]}/assets/minecraft/items/{b}.json'))
    d['model'] = {'type': 'minecraft:select', 'property': 'minecraft:custom_model_data', 'index': 0, 'fallback': d['model'],
                  'cases': [{'when': f'randomfishing:{k}', 'model': {'type': 'minecraft:model', 'model': f'randomfishing:item/{k}'}} for k in ks]}
    files[f'assets/minecraft/items/{b}.json'] = json.dumps(d, separators=(',', ':'))
out = ROOT + '/release/textures.zip'
with zipfile.ZipFile(out, 'w', zipfile.ZIP_DEFLATED, compresslevel=9) as z:
    for n in sorted(files): z.writestr(zipfile.ZipInfo(n, (2026, 1, 1, 0, 0, 0)), files[n], zipfile.ZIP_DEFLATED)
sha = hashlib.sha1(open(out, 'rb').read()).hexdigest()
# 網址用 commit 編號，內容永遠不變。先推材質包，再把那次的編號當第二個參數跑一次
url = f'https://raw.githubusercontent.com/laqian2/RandomFishing/{sys.argv[2]}/release/textures.zip' if len(sys.argv) > 2 else ''
if url:
    with open(ROOT + '/src/main/resources/textures.yml', 'w', encoding='utf-8') as t:
        t.write(f'# 由 dev/textures/build.py 產生\nurl: {url}\nsha1: "{sha}"\nfish:\n' + ''.join(f'  {k}: {b}\n' for b, ks in bases.items() for k in ks if k in fish) + 'things:\n' + ''.join(f'  {k}: {v}\n' for k, v in b1.THINGS.items()))
print(len(bases), 'items', len(R), 'pictures', os.path.getsize(out), 'bytes', hashlib.sha1(open(out, 'rb').read()).hexdigest())
