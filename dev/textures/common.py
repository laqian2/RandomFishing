import colorsys
from PIL import Image
from shapes import S
R={}  # id -> (rows, palette)
def rgb(h): return tuple(int(h[i:i+2],16) for i in(0,2,4))
def hx(c): return '%02X%02X%02X'%tuple(max(0,min(255,round(v))) for v in c)
def dark(h,k,cool=.12):
    r,g,b=rgb(h); c=(r*k,g*k,b*k); t=(38,34,58); return hx(tuple(a*(1-cool)+u*cool for a,u in zip(c,t)))
def mix(a,b,k): return hx(tuple(x*(1-k)+y*k for x,y in zip(rgb(a),rgb(b))))
def D(id,shape,cols,ops=(),flip=None,**x):
    b,h,f=cols.split(); g=[list(r) for r in S[shape]]
    p=dict(o=dark(b,.40),d=dark(b,.72,.08),m=b,l=mix(b,h,.38),h=h,f=f,F=dark(f,.66),e='15161D',w='EDE9DD',W=dark(b,.55)); p.update(x)
    for op in ops:
        k,*a=op.split(':')
        cells=[(x_,y) for y in range(16) for x_ in range(16) if g[y][x_] in 'mdlh']
        side=shape in('SIDE','PUFF','TINY','GOBY','RAY','FLAT')
        if k=='bands':
            c,per,wd,off=a[0],int(a[1]),int(a[2]),int(a[3])
            for x_,y in cells:
                if ((x_ if side else x_-y)+off)%per<wd: g[y][x_]=c
        elif k=='line':
            for x_,y in cells:
                if (y if side else x_+y)==int(a[1]): g[y][x_]=a[0]
        elif k=='spots':
            n,off=int(a[1]),int(a[2])
            for x_,y in cells:
                if (x_*3+y*5+off)%n==0 and g[y][x_] in(a[3] if len(a)>3 else 'mdl'): g[y][x_]=a[0]
        elif k=='rep':
            for y in range(16):
                for x_ in range(16):
                    if g[y][x_] in a[0]: g[y][x_]=a[1]
        elif k=='zone':  # char, t from..to along body
            for x_,y in cells:
                if int(a[1])<=(x_ if side else x_-y)<=int(a[2]): g[y][x_]=a[0]
        elif k=='px':
            for q in a[1].split(';'):
                x_,y=map(int,q.split(',')); g[y][x_]=a[0]
        elif k=='put':
            X,Y=int(a[0]),int(a[1])
            for j,r in enumerate(a[2].split('/')):
                for i,c in enumerate(r):
                    if c!='.' and 0<=X+i<16 and 0<=Y+j<16: g[Y+j][X+i]='.' if c=='_' else c
        elif k=='eye':
            for y in range(16):
                for x_ in range(16):
                    if g[y][x_] in'ew': g[y][x_]=a[0]
        else: raise Exception(k)
    if flip=='v': g=g[::-1]
    R[id]=(g,p)
def C(id,pal,s,**x):
    p={'e':'15161D','w':'EDE9DD',**dict(q.split('=') for q in pal.split())}; r=s.strip('\n').split('\n'); assert len(r)<=16,(id,len(r))
    for l in r: assert len(l)<=16,(id,l,len(l))
    r=[list((l+'.'*16)[:16]) for l in r]; r+=[['.']*16 for _ in range(16-len(r))]
    for l in r:
        for c in l: assert c=='.' or c in p,(id,c)
    R[id]=(r,p)
def img(id):
    g,p=R[id]; im=Image.new('RGBA',(16,16))
    for y in range(16):
        for x in range(16):
            c=g[y][x]
            if c!='.': im.putpixel((x,y),rgb(p[c])+(255,))
    return im
