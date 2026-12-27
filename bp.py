import struct,gzip,io,collections
def nbt(f):
    def rd(n): return f.read(n)
    def num(fmt): return struct.unpack('>'+fmt,rd(struct.calcsize(fmt)))[0]
    def s(): return rd(num('H')).decode('utf8','replace')
    def v(t):
        if t in (1,2,3,4,5,6): return num(' bhiqfd'[t].strip())
        if t==7: return rd(num('i'))
        if t==8: return s()
        if t==9:
            et=num('b'); return [v(et) for _ in range(num('i'))]
        if t==10:
            d={}
            while True:
                tt=num('b')
                if tt==0: return d
                k=s(); d[k]=v(tt)
        if t==11: return [num('i') for _ in range(num('i'))]
        if t==12: return [num('q') for _ in range(num('i'))]
        raise ValueError(t)
    t=num('b'); s(); return v(t)
def load(p):
    f=open(p,'rb'); assert f.read(4)==bytes.fromhex('0ae5bb36')
    hl=struct.unpack('>i',f.read(4))[0]; head=nbt(io.BytesIO(f.read(hl)))
    tl=struct.unpack('>i',f.read(4))[0]; thumb=f.read(tl)
    bl=struct.unpack('>i',f.read(4))[0]; data=nbt(io.BytesIO(gzip.decompress(f.read(bl))))
    blocks={}
    for sec in data['BlockRegion']:
        bs=sec['BlockStates']; pal=bs['palette']; d=bs.get('data')
        bits=max(4,(len(pal)-1).bit_length()); per=64//bits
        for i in range(4096):
            idx=0 if d is None else ((d[i//per]&(2**64-1))>>((i%per)*bits))&((1<<bits)-1)
            e=pal[idx]; n=e['Name']
            if n in('minecraft:air','minecraft:structure_void','minecraft:cave_air','minecraft:void_air'): continue
            blocks[(sec['X']*16+(i&15), sec['Y']*16+(i>>8), sec['Z']*16+((i>>4)&15))]=(n,tuple(sorted(e.get('Properties',{}).items())))
    return head,thumb,data,blocks
