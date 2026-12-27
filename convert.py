"""Превращает Axiom-блюпринты schematics/house*.bp в ресурсы мода и расставляет мебель.
Запуск из корня проекта: python3 tools/convert.py"""
import sys,os,glob,gzip,struct,random,collections
sys.path.insert(0,os.path.dirname(__file__))
from bp import load

N4=[(0,-1,'north'),(1,0,'east'),(0,1,'south'),(-1,0,'west')]
OPP={'north':'south','south':'north','east':'west','west':'east'}
THIN=('carpet','button','lever','tripwire','pressure_plate','snow','grass','sign','lantern','end_rod')

def S(n,p=()):
    return 'minecraft:'+n+('['+','.join(f'{k}={v}' for k,v in p)+']' if p else '')

def furnish(b,W,H,D,rng):
    def air(c): return c not in b
    def solid(c): return c in b and not any(t in b[c][0] for t in THIN)
    rays={}
    def enclosed(x,y,z):
        for dx,dz,_ in N4:
            i,j=x+dx,z+dz
            while 0<=i<W and 0<=j<D and air((i,y+1,j)) and air((i,y,j)): i+=dx; j+=dz
            if not(0<=i<W and 0<=j<D): return False
        return True
    def ceiling(x,y,z):
        for h in range(2,6):
            if not air((x,y+h,z)): return y+h
    free=collections.defaultdict(set)
    for y in range(1,H-2):
        for x in range(W):
            for z in range(D):
                f=b.get((x,y-1,z))
                if f is None or not(air((x,y,z)) and air((x,y+1,z))): continue
                n=f[0]
                if any(t in n for t in ('stairs','wall','pane','bars','door','grass','fence')): continue
                if 'slab' in n and dict(f[1]).get('type')=='bottom': continue
                if ceiling(x,y,z) and enclosed(x,y,z): free[y].add((x,z))
    interior=[]; spots=[]
    floors=sorted(y for y in free if len(free[y])>80)
    for y in floors:
        cells=free[y]; walk=set(cells)
        interior+= [(x,y,z) for x,z in cells]
        def wall(x,z): return solid((x,y,z)) and solid((x,y+1,z))
        def near(x,z,words,r=1):
            return any(any(w in b.get((x+i,y+k,z+j),('',))[0] for w in words)
                       for i in range(-r,r+1) for j in range(-r,r+1) for k in (-1,0,1))
        doorway={(x,z) for x,z in cells if ((x-1,z) not in cells and (x+1,z) not in cells) or ((x,z-1) not in cells and (x,z+1) not in cells)}
        blocked={c for c in cells if near(c[0],c[1],('_door','ladder')) or any((c[0]+dx,c[1]+dz) in doorway for dx,dz,_ in N4)}|doorway
        rooms=[]; seen=set()
        for c in sorted(cells-doorway):
            if c in seen: continue
            q=[c]; seen.add(c)
            for x,z in q:
                for dx,dz,_ in N4:
                    n=(x+dx,z+dz)
                    if n in cells and n not in doorway and n not in seen: seen.add(n); q.append(n)
            rooms.append(set(q))
        def connected_without(c):
            nb=[(c[0]+dx,c[1]+dz) for dx,dz,_ in N4]; nb=[n for n in nb if n in walk]
            if len(nb)<2: return True
            got={nb[0],c}; q=[nb[0]]; need=set(nb[1:])
            for x,z in q:
                for dx,dz,_ in N4:
                    n=(x+dx,z+dz)
                    if n in walk and n not in got:
                        got.add(n); q.append(n); need.discard(n)
                if not need: return True
            return False
        def take(c):
            if c not in walk or c in blocked or not connected_without(c): return False
            walk.discard(c); return True
        def along(room):
            r=[(x,z,f) for x,z in room for dx,dz,f in N4 if wall(x+dx,z+dz)]
            rng.shuffle(r); return r
        def put(room,blocks,count=1,line=False):
            """blocks: список (dy, имя, свойства); '@' = лицом от стены, '#' = лицом к стене."""
            done=0
            for x,z,f in along(room):
                if done>=count: break
                if (x,z) not in walk or not take((x,z)): continue
                for dy,n,p in blocks:
                    b[(x,y+dy,z)]=('minecraft:'+n,tuple((k,OPP[f] if v=='@' else f if v=='#' else v) for k,v in p))
                done+=1
                if line:
                    for dx,dz,_ in N4:
                        c=(x+dx,z+dz)
                        if done<count and c in room and wall(c[0]+dict((a[2],a) for a in N4)[f][0],c[1]+dict((a[2],a) for a in N4)[f][1]) and take(c):
                            for dy,n,p in blocks:
                                b[(c[0],y+dy,c[1])]=('minecraft:'+n,tuple((k,OPP[f] if v=='@' else f if v=='#' else v) for k,v in p))
                            done+=1
            return done
        def bed(room,color):
            for x,z,f in along(room):
                dx,dz=next((a,c) for a,c,n in N4 if n==f)
                head,foot=(x,z),(x-dx,z-dz)
                if foot not in room or head not in walk or foot not in walk: continue
                if not take(head): continue
                if not take(foot): walk.add(head); continue
                for c,part in ((head,'head'),(foot,'foot')):
                    b[(c[0],y,c[1])]=(f'minecraft:{color}_bed',(('facing',f),('part',part)))
                return
        def wall_carpet(room):
            for x,z,f in along(room):
                dx,dz=next((a,c) for a,c,n in N4 if n==f); wx,wz=x+dx,z+dz
                side=(abs(dz),abs(dx))
                tiles=[(wx+side[0]*i,wz+side[1]*i) for i in (0,1,2)]
                ok=all(wall(i,j) and (i-dx,j-dz) in room and (i+dx,j+dz) in cells and 'glass' not in b[(i,y+1,j)][0] for i,j in tiles)
                if not ok: continue
                for i,j in tiles:
                    for k in (1,2):
                        if solid((i,y+k,j)): b[(i,y+k,j)]=('minecraft:red_glazed_terracotta',(('facing',OPP[f]),))
                return
        kinds=['living','kitchen','bed']; k=rng.randrange(3)
        for room in sorted(rooms,key=len,reverse=True):
            if len(room)<3: continue
            if len(room)<7: kind='bath'
            else: kind=kinds[k%3]; k+=1
            lamp=min(room,key=lambda c:(c[0]-sum(a for a,_ in room)/len(room))**2+(c[1]-sum(a for _,a in room)/len(room))**2)
            if kind=='living':
                wall_carpet(room)
                put(room,[(0,'dark_oak_stairs',(('facing','#'),('half','bottom')))],3,True)
                put(room,[(0,'bookshelf',()),(1,'bookshelf',())],2,True)
                put(room,[(0,'barrel',(('facing','up'),)),(1,'black_concrete',())])
                put(room,[(0,'chest',(('facing','@'),))])
                put(room,[(0,'flower_pot',())])
            elif kind=='bed':
                bed(room,rng.choice(['red','green','blue','brown']))
                put(room,[(0,'spruce_planks',()),(1,'spruce_planks',())],2,True)
                put(room,[(0,'chest',(('facing','@'),))])
            elif kind=='kitchen':
                put(room,[(0,'furnace',(('facing','@'),))])
                put(room,[(0,'cauldron',(('level','2'),))])
                put(room,[(0,'white_concrete',()),(1,'white_concrete',())])
                put(room,[(0,'crafting_table',())])
                if put(room,[(0,'oak_fence',()),(1,'white_carpet',())]): put(room,[(0,'oak_stairs',(('facing','#'),('half','bottom')))])
            else:
                put(room,[(0,'quartz_stairs',(('facing','#'),('half','bottom')))])
                put(room,[(0,'cauldron',(('level','1'),))])
            for x,z in room:
                if (x,z) in walk and (x,z)!=lamp and kind in('living','bed') and rng.random()<.35 and air((x,y,z)):
                    b[(x,y,z)]=('minecraft:red_carpet' if kind=='living' else 'minecraft:brown_carpet',())
            c=ceiling(lamp[0],y,lamp[1])
            if c and air((lamp[0],c-1,lamp[1])) and c-1>=y+2: b[(lamp[0],c-1,lamp[1])]=('minecraft:lantern',(('hanging','true'),))
        if y==floors[0]:
            c=[c for c in walk if c not in doorway and air((c[0],y,c[1]))]
            rng.shuffle(c); spots=[(x,y,z) for x,z in c[:10]]
    return interior,spots,floors

def utf(s): d=s.encode(); return struct.pack('>H',len(d))+d

def main():
    seen=[]; i=0
    for path in sorted(glob.glob('schematics/*house*.bp')):
        raw=load(path)[3]
        if raw in seen: print(path,'— копия другой схемы, пропущена'); continue
        seen.append(raw)
        mn=[min(k[a] for k in raw) for a in range(3)]
        b={(x-mn[0],y-mn[1],z-mn[2]):v for (x,y,z),v in raw.items()}
        W,H,D=[max(k[a] for k in b)+1 for a in range(3)]
        interior,spots,floors=furnish(b,W,H,D,random.Random(7+i))
        pal=[]; idx={}; out=[]
        for (x,y,z),(n,p) in sorted(b.items(),key=lambda e:(e[0][1],e[0][2],e[0][0])):
            s=S(n.split(':')[1],p)
            if s not in idx: idx[s]=len(pal); pal.append(s)
            out.append(struct.pack('>BBBH',x,y,z,idx[s]))
        data=struct.pack('>HHH',W,H,D)+struct.pack('>H',len(pal))+b''.join(map(utf,pal))
        data+=struct.pack('>i',len(out))+b''.join(out)
        for l in (interior,spots):
            data+=struct.pack('>i',len(l))+b''.join(struct.pack('>BBB',*c) for c in l)
        open(f'src/main/resources/assets/ruscity/houses/{i}.bin','wb').write(gzip.compress(data,mtime=0))
        c=collections.Counter(v[0][10:] for v in b.values())
        print(path,(W,H,D),'этажи',floors,'сундуки',c['chest'],'печи',c['furnace'],'кровати',sum(v for k,v in c.items() if k.endswith('_bed'))//2,'жильцы',len(spots))
        i+=1
    print('домов:',i)
main()
