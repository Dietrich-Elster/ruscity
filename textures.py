"""Рисует скины и иконки предметов."""
from PIL import Image,ImageDraw
import random,os
A='src/main/resources/assets/ruscity/textures/'
os.makedirs(A+'entity',exist_ok=True); os.makedirs(A+'item',exist_ok=True)

# развёртка скина: (u, v, ширина, высота, глубина)
PARTS={'head':(0,0,8,8,8),'body':(16,16,8,12,4),'rarm':(40,16,4,12,4),'larm':(32,48,4,12,4),'rleg':(0,16,4,12,4),'lleg':(16,48,4,12,4)}
def faces(p):
    u,v,w,h,d=PARTS[p]
    return {'top':(u+d,v,w,d),'bottom':(u+d+w,v,w,d),'right':(u,v+d,d,h),'front':(u+d,v+d,w,h),'left':(u+d+w,v+d,d,h),'back':(u+2*d+w,v+d,w,h)}

class Skin:
    def __init__(s): s.i=Image.new('RGBA',(64,64),(0,0,0,0)); s.r=random.Random(3)
    def px(s,x,y,c):
        n=s.r.randint(-6,6); s.i.putpixel((x,y),tuple(max(0,min(255,v+n)) for v in c)+(255,))
    def fill(s,part,c,rows=None,sides=None,cols=None):
        for name,(x,y,w,h) in faces(part).items():
            if sides and name not in sides: continue
            for j in range(h):
                if rows is not None and (name in('top','bottom') or j not in rows): continue
                for i in range(w):
                    if cols is None or i in cols: s.px(x+i,y+j,c)
    def face(s,i,j,c): x,y,_,_=faces('head')['front']; s.px(x+i,y+j,c)
    def body(s,i,j,c): x,y,_,_=faces('body')['front']; s.px(x+i,y+j,c)
    def save(s,n): s.i.save(A+'entity/'+n+'.png')

SKIN=(222,172,140)
def person(top,pants,shoes,hair,sleeve=None,woman=False):
    s=Skin()
    s.fill('head',SKIN)
    s.fill('head',hair,sides=('top','back')); s.fill('head',hair,rows=range(0,6 if woman else 3),sides=('right','left')); s.fill('head',hair,rows=range(0,2),sides=('front',))
    for i,c in ((1,(245,245,245)),(2,(60,80,110)),(5,(60,80,110)),(6,(245,245,245))): s.face(i,4,c)
    for i in (3,4): s.face(i,5,(195,140,115))
    for i in range(2,6): s.face(i,6,(170,80,75) if woman else (150,100,85))
    s.fill('body',top)
    for p in ('rarm','larm'):
        s.fill(p,sleeve or top); s.fill(p,SKIN,rows=range(10,12)); s.fill(p,SKIN,sides=('bottom',))
    for p in ('rleg','lleg'): s.fill(p,pants); s.fill(p,shoes,rows=range(10,12)); s.fill(p,shoes,sides=('bottom',))
    return s

NAVY=(30,40,75)
# 0: рабочий в спецовке
s=person(NAVY,NAVY,(25,25,25),(125,90,55))
s.fill('body',(40,90,200),rows=range(0,3)); s.fill('body',(190,195,200),rows=range(3,4))
for p in ('rarm','larm'): s.fill(p,NAVY)  ; s.fill(p,SKIN,rows=range(10,12))
for j in range(4,12): s.body(4,j,(15,20,45))
s.save('resident0')
# 1: продавщица в синем фартуке
s=person((150,155,170),(40,40,50),(60,40,35),(70,35,35),woman=True)
for j in range(12):
    for i in range(8):
        if (j>=3 and 1<=i<=6) or (j<3 and i in(1,6)): s.body(i,j,(30,90,190))
        elif (i+j)%2: s.body(i,j,(100,105,125))
s.fill('rleg',(30,90,190),rows=range(0,5),sides=('front',)); s.fill('lleg',(30,90,190),rows=range(0,5),sides=('front',))
s.save('resident1')
# 2: спортивный костюм
s=person((35,35,40),(35,35,40),(230,230,230),(80,60,40))
for p,side in (('rarm','right'),('larm','left'),('rleg','right'),('lleg','left')):
    s.fill(p,(235,235,235),sides=(side,),cols=(1,))
for j in range(12): s.body(3,j,(200,200,200))
s.save('resident2')
# 3: куртка и джинсы
s=person((95,100,85),(60,80,120),(50,35,25),(45,35,30))
for j in range(12): s.body(3,j,(60,62,55))
s.save('resident3')

# торговка-бабушка: платок, узорчатая жилетка, блузка в цветочек
s=person((230,220,200),(90,60,60),(50,35,30),(170,170,175),woman=True)
scarf=(140,25,45)
s.fill('head',scarf,sides=('top','back')); s.fill('head',scarf,rows=range(0,8),sides=('right','left')); s.fill('head',scarf,rows=range(0,2),sides=('front',))
for i,j in ((0,2),(0,3),(0,4),(0,5),(0,6),(7,2),(7,3),(7,4),(7,5),(7,6),(1,7),(6,7),(2,7),(5,7),(3,7),(4,7)): s.face(i,j,scarf)
for i,j in ((1,0),(5,1),(0,5),(7,3),(3,0)): s.face(i,j,(215,190,200))
for i in (2,3,4,5): s.face(i,2,(170,170,175))
for i,j in ((1,5),(6,5)): s.face(i,j,(205,150,125))
for name,(x,y,w,h) in faces('body').items():
    if name in('top','bottom'): continue
    for j in range(h):
        for i in range(w): s.px(x+i,y+j,(160,110,65) if (i+(j%4 if j%4<3 else 1))%3 else (45,30,25))
for j in range(12):
    for i in (3,4): s.body(i,j,(20,20,22) if j>2 else (230,220,200))
for p in ('rarm','larm'):
    for i,(x,y,w,h) in enumerate(faces(p).values()):
        for k in range(5): 
            px,py=x+(k*3+i)%w,y+(k*5+i)%max(1,h-2); s.px(px,py,(200,100,90))
for p in ('rleg','lleg'): s.fill(p,SKIN,rows=range(8,10))
s.save('trader')
# металлоприёмщик: ~45 лет, седой, усы, кепка, рабочая форма
s=person(NAVY,NAVY,(20,20,20),(185,185,188))
cap=(45,38,33)
s.fill('head',cap,sides=('top',)); s.fill('head',cap,rows=range(0,2))
for i in range(1,7): s.face(i,6,(215,215,215))
for i,j in ((1,7),(6,7)): s.face(i,j,(215,215,215))
for i in (2,3,4,5): s.face(i,7,SKIN)
for j in range(12): s.body(3,j,(150,160,190) if j<4 else (60,75,110))
for i in (1,2,5,6): s.body(i,4,(150,150,160))
s.save('buyer')

def icon(name,draw):
    i=Image.new('RGBA',(16,16),(0,0,0,0)); draw(ImageDraw.Draw(i)); i.save(A+'item/'+name+'.png')
FONT={'1':['.#.','##.','.#.','.#.','###'],'0':['###','#.#','#.#','#.#','###']}
def bill(v,bg,fg):
    def f(d):
        d.rectangle([0,3,15,12],fill=bg,outline=fg); d.rectangle([2,5,13,10],outline=fg+(120,))
        x=8-len(v)*2
        for c in v:
            for j,r in enumerate(FONT[c]):
                for i,ch in enumerate(r):
                    if ch=='#': d.point((x+i,5+j),fill=(90,20,25))
            x+=4
    return f
icon('rub1',bill('1',(238,218,165),(120,90,60)))
icon('rub10',bill('10',(190,215,180),(60,100,80)))
icon('rub100',bill('100',(228,190,175),(140,60,60)))
def bottle(glass,label,stripe,cap):
    def f(d):
        d.rectangle([7,0,8,1],fill=cap); d.rectangle([7,2,8,4],fill=glass); d.rectangle([5,5,10,15],fill=glass)
        d.rectangle([5,8,10,12],fill=label); d.line([5,10,10,10],fill=stripe); d.line([6,6,6,7],fill=(255,255,255,150))
    return f
icon('beer_abakan',bottle((110,65,25),(240,228,190),(170,30,30),(200,170,60)))
icon('vodka',bottle((200,225,240),(245,245,245),(190,30,35),(190,190,190)))
icon('kvass',bottle((75,40,20),(215,170,80),(100,60,20),(220,180,50)))
def doshirak(d):
    d.polygon([(1,6),(14,6),(12,13),(3,13)],fill=(200,40,35)); d.rectangle([1,4,14,6],fill=(240,240,240))
    d.line([3,9,12,9],fill=(250,210,60)); d.line([4,11,11,11],fill=(250,210,60))
icon('doshirak',doshirak)
def pelmeni(d):
    d.rectangle([2,2,13,14],fill=(60,110,190))
    for x,y in ((4,5),(8,7),(4,10),(9,11)): d.ellipse([x,y,x+3,y+2],fill=(240,220,170),outline=(180,150,100))
icon('pelmeni',pelmeni)
def can(body,label):
    def f(d): d.rectangle([3,4,12,13],fill=body); d.ellipse([3,2,12,5],fill=(200,200,205),outline=(120,120,125)); d.rectangle([3,7,12,11],fill=label)
    return f
icon('tushenka',can((150,150,155),(150,45,35)))
icon('sgushchenka',can((170,175,180),(50,90,180)))
def bread(d): d.rectangle([2,6,13,12],fill=(85,45,25)); d.ellipse([2,3,13,9],fill=(120,70,35)); d.point([(5,5),(8,4),(10,6),(7,6)],fill=(230,210,160))
icon('borodinsky',bread)
def sausage(d): d.line([3,12,12,3],fill=(160,60,55),width=5); d.point([(5,10),(8,8),(10,5)],fill=(235,200,190)); d.point([(2,13),(13,2)],fill=(220,220,220))
icon('kolbasa',sausage)
def chips(d): d.polygon([(3,1),(12,1),(13,14),(2,14)],fill=(40,130,60)); d.ellipse([4,6,11,11],fill=(240,200,70)); d.line([3,3,12,3],fill=(220,40,40))
icon('chips',chips)
def icecream(d): d.polygon([(5,8),(10,8),(8,15),(7,15)],fill=(200,140,60)); d.ellipse([4,1,11,9],fill=(250,245,230),outline=(200,190,170))
icon('plombir',icecream)
