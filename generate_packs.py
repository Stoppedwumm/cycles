"""Generate original climate lookup tables. No game assets are copied."""
from pathlib import Path
import hashlib, json, struct, zipfile, zlib

# Each table gives cold, hot/dry, hot/humid RGB endpoints.
palettes = {
    'fall':   ('af9658 c5a34c 9da244','ce5d29 f6b936 e57b23','af4827 df942e d86127'),
    'winter': ('c6d6d3 c3ba92 93acaa','b4c6cc b5ad96 849d9c','abb9c1 b2987c 929994'),
    'spring': ('8ebe76 c4d959 68c747','9bcf78 cbe25c 62c842','a7bd6e d4ce58 83bc43'),
    'summer': ('bec15e edc952 c6b642','689b50 a4bc39 3e992e','a09f45 d9ae3a 84a233')
}
def chunk(name,data):
    return struct.pack('>I',len(data))+name+data+struct.pack('>I',zlib.crc32(name+data))
def table(colors):
    cold,dry,wet=[bytes.fromhex(c) for c in colors.split()]
    rows=bytearray()
    for y in range(256):
        rows.append(0)
        for x in range(256):
            # Vanilla indices are 255*(1-temperature), 255*(1-temperature*rainfall).
            # Sample a 32-step gradient to keep the packs compact.
            a=x//8
            b=min(31-a,31-y//8)
            rows.extend((a*c+(31-a-b)*d+b*w+15)//31 for c,d,w in zip(cold,dry,wet))
    return (b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',256,256,8,2,0,0,0))
            +chunk(b'IDAT',zlib.compress(rows,9))+chunk(b'IEND',b''))
out=Path(__file__).parent/'packs'
out.mkdir(exist_ok=True)
for season,tables in palettes.items():
    path=out/(season+'.zip')
    with zipfile.ZipFile(path,'w') as archive:
        meta={'pack':{'description':'Cycle | '+season.title()+' colors','min_format':[75,0],'max_format':[75,0]}}
        archive.writestr(zipfile.ZipInfo('pack.mcmeta'),json.dumps(meta))
        for key,colors in zip(('grass','foliage','dry_foliage'),tables):
            archive.writestr(zipfile.ZipInfo('assets/minecraft/textures/colormap/'+key+'.png'),table(colors))
    print(season,hashlib.sha1(path.read_bytes()).hexdigest())
