import json, math, random, os
import numpy as np
from PIL import Image, ImageDraw
R='src/main/resources/assets/kagune/'
random.seed(5)
COL={'rinkaku':(122,6,14),'ukaku':(150,18,72),'koukaku':(70,108,164),'noro':(74,20,112)}
LIGHT={'rinkaku':(220,60,70),'ukaku':(230,90,150),'koukaku':(150,190,240),'noro':(170,100,230)}
TYPES=['rinkaku','ukaku','koukaku','noro']
S=128

# ---------- текстуры самих кагуне (16x16, цветной шум)
def ktex(name,base,kind):
    a=np.zeros((16,16,4),np.uint8)
    for y in range(16):
        for x in range(16):
            n=random.randint(-14,14)
            c=np.array(base,float)+n
            if kind=='organic' and (x+y*2)%7==0: c*=0.7
            if kind=='crystal':
                c=c*(0.8+0.4*((x*3+y*5)%8)/8)
                if (x*5+y*3)%11==0: c=c+np.array([60,20,90])
            if kind=='armor':
                if x in (0,15) or y in (0,15): c=c*1.3
                if (x==7 or y==7): c=c*0.75
            a[y,x]=(*np.clip(c,0,255).astype(np.uint8),255)
    Image.fromarray(a).save(R+f'textures/entity/{name}.png')
ktex('rinkaku',(105,8,16),'organic'); ktex('ukaku',(215,208,215),'crystal')
ktex('koukaku',(70,105,160),'armor'); ktex('noro',(68,22,100),'organic')

# ---------- предмет «Паразит»
im=Image.new('RGBA',(128,128),(0,0,0,0)); d=ImageDraw.Draw(im)
pts=[(20,100),(40,70),(60,88),(82,52),(104,64),(112,34)]
d.line(pts,fill=(70,10,16,255),width=22,joint='curve')
d.line(pts,fill=(130,24,36,255),width=14,joint='curve')
for p in pts[1:]: d.ellipse((p[0]-9,p[1]-9,p[0]+9,p[1]+9),fill=(160,40,52,255))
d.ellipse((100,24,124,48),fill=(30,0,6,255)); d.ellipse((108,30,116,42),fill=(255,230,60,255)); d.line([(112,31),(112,41)],fill=(0,0,0,255),width=2)
im.resize((16,16),Image.LANCZOS).save(R+'textures/item/parasite.png')
json.dump({"parent":"minecraft:item/generated","textures":{"layer0":"kagune:item/parasite"}},open(R+'models/item/parasite.json','w'))

# ---------- иконки
def base(t):
    im=Image.new('RGBA',(S,S),(0,0,0,0)); d=ImageDraw.Draw(im)
    d.ellipse((2,2,S-3,S-3),fill=(14,8,12,255),outline=LIGHT[t]+(255,),width=5)
    return im,d
def arc_stroke(d,pts,col,w): d.line(pts,fill=col,width=w,joint='curve')
def bez(p0,p1,p2,n=14):
    return [((1-t)**2*p0[0]+2*(1-t)*t*p1[0]+t*t*p2[0],(1-t)**2*p0[1]+2*(1-t)*t*p1[1]+t*t*p2[1]) for t in [i/n for i in range(n+1)]]
def crystal(d,x,y,h,w,ang,col,hi):
    ca,sa=math.cos(ang),math.sin(ang)
    def P(px,py): return (x+px*ca-py*sa, y+px*sa+py*ca)
    d.polygon([P(0,-h),P(w,0),P(0,h*0.6),P(-w,0)],fill=col,outline=hi)
def jaws(d,cx,cy,s,col,tooth,open_=0.5):
    for sgn in (-1,1):
        tip=(cx+s, cy+sgn*s*open_)
        d.polygon([(cx-s*0.6,cy+sgn*s*0.1),(cx-s*0.2,cy+sgn*s*0.9),tip],fill=col)
        for k in range(4):
            tx=cx-s*0.1+k*s*0.28; ty=cy+sgn*(s*0.12+ (tx-cx)*open_*0.55)
            d.polygon([(tx,ty),(tx+s*0.1,ty),(tx+s*0.05,ty-sgn*s*0.28)],fill=tooth)
def heart(d,cx,cy,s,col):
    d.ellipse((cx-s,cy-s,cx,cy),fill=col); d.ellipse((cx,cy-s,cx+s,cy),fill=col)
    d.polygon([(cx-s,cy-s*0.3),(cx+s,cy-s*0.3),(cx,cy+s*1.1)],fill=col)
def save(im,t,i): im.resize((32,32),Image.LANCZOS).save(R+f'textures/gui/{t}_{i}.png')

L=lambda t: LIGHT[t]+(255,); C=lambda t: COL[t]+(255,)
# Ринкаку
t='rinkaku'
im,d=base(t)
for k,(sx,ex) in enumerate([(30,98),(98,30),(40,88),(88,40)]):
    arc_stroke(d,bez((sx,100),((sx+ex)/2,20+k*8),(ex,70+k*6)),L(t) if k%2 else C(t),9)
save(im,t,0)
im,d=base(t)
for k in range(3): arc_stroke(d,bez((30+k*34,110),(40+k*30,50),(64,56)),L(t),8)
d.ellipse((54,46,74,66),fill=(255,255,255,255)); save(im,t,1)
im,d=base(t)
arc_stroke(d,bez((30,100),(30,34),(84,34)),L(t),9); d.polygon([(84,18),(110,34),(84,52)],fill=L(t)); d.line([(30,100),(30,118)],fill=C(t),width=9); save(im,t,2)
im,d=base(t)
for x in (36,56,76,96): d.line([(x,18),(x,86)],fill=L(t),width=8)
d.ellipse((20,86,108,112),outline=L(t),width=5); d.line([(30,100),(98,100)],fill=C(t),width=4); save(im,t,3)
im,d=base(t)
for k in range(10):
    a=k*math.pi/5; d.line([(64,64),(64+math.cos(a)*50,64+math.sin(a)*50)],fill=L(t) if k%2 else C(t),width=7)
d.ellipse((50,50,78,78),fill=(255,230,230,255)); save(im,t,4)
# Укаку
t='ukaku'
im,d=base(t)
for k in range(5): crystal(d,64+(k-2)*18,70-abs(k-2)*6,34,9,(k-2)*0.28,C(t),L(t))
save(im,t,0)
im,d=base(t)
for k in range(5): d.polygon([(30,56+k*8),(104-k*8,40+k*14),(60,64+k*8)],fill=L(t) if k%2 else C(t))
for y in (36,64,92): d.line([(10,y),(40,y)],fill=(255,255,255,200),width=3)
save(im,t,1)
im,d=base(t)
for k in range(6):
    a=k*math.pi/3; crystal(d,64+math.cos(a)*34,64+math.sin(a)*34,18,6,a+math.pi/2,C(t),L(t))
d.ellipse((52,52,76,76),outline=L(t),width=4); save(im,t,2)
im,d=base(t)
for k in range(8):
    a=k*math.pi/4; crystal(d,64+math.cos(a)*30,64+math.sin(a)*30,28,8,a+math.pi/2,C(t) if k%2 else L(t),(255,255,255,255))
save(im,t,3)
im,d=base(t)
for k in range(4):
    x=30+k*22; crystal(d,x+10,40+k*10,26,8,0.6,C(t) if k%2 else L(t),L(t)); d.line([(x-14,6+k*10),(x+4,34+k*10)],fill=(255,150,190,160),width=4)
d.line([(14,112),(114,112)],fill=L(t),width=5); save(im,t,4)
# Коукаку
t='koukaku'
im,d=base(t)
d.polygon([(30,102),(86,24),(106,24),(106,42),(48,112)],fill=L(t)); d.polygon([(30,102),(48,112),(26,118)],fill=C(t)); d.line([(34,94),(92,28)],fill=(255,255,255,255),width=3); save(im,t,0)
im,d=base(t)
d.polygon([(34,26),(94,26),(94,70),(64,108),(34,70)],fill=C(t),outline=L(t)); d.line([(64,30),(64,100)],fill=L(t),width=5); d.line([(38,56),(90,56)],fill=L(t),width=5); save(im,t,1)
im,d=base(t)
d.polygon([(54,14),(74,14),(74,50),(94,50),(94,64),(34,64),(34,50),(54,50)],fill=L(t))
d.line([(20,98),(50,84),(64,112),(80,84),(108,98)],fill=C(t),width=7); d.line([(24,110),(104,110)],fill=L(t),width=4); save(im,t,2)
im,d=base(t)
d.rectangle((28,52,100,100),fill=C(t),outline=L(t))
for x in (28,52,76): d.rectangle((x,36,x+16,52),fill=L(t))
d.rectangle((54,70,74,100),fill=(14,8,12,255)); save(im,t,3)
im,d=base(t)
d.rectangle((54,14,74,70),fill=C(t)); d.rectangle((26,14,102,44),fill=L(t))
for k in range(8):
    a=k*math.pi/4; d.line([(64,96),(64+math.cos(a)*40,96+math.sin(a)*22)],fill=L(t),width=5)
save(im,t,4)
# Норо
t='noro'
im,d=base(t)
jaws(d,50,64,48,C(t),(255,255,255,255),0.5); save(im,t,0)
im,d=base(t)
jaws(d,50,64,40,C(t),(255,255,255,255),0.45); d.polygon([(100,60),(124,64),(100,68)],fill=L(t)); d.line([(124,64),(88,64)],fill=L(t),width=4); save(im,t,1)
im,d=base(t)
d.rectangle((52,22,76,106),fill=L(t)); d.rectangle((22,52,106,76),fill=L(t)); d.ellipse((56,56,72,72),fill=(255,255,255,255)); save(im,t,2)
im,d=base(t)
jaws(d,44,44,34,C(t),(255,255,255,255),0.5); heart(d,84,92,16,L(t)); save(im,t,3)
im,d=base(t)
for (cx,cy,s) in ((34,34,22),(94,34,22),(34,94,22),(94,94,22)): jaws(d,cx,cy,s,C(t),(255,255,255,255),0.5)
d.ellipse((54,54,74,74),fill=L(t)); save(im,t,4)

# ---------- символы типов (64x64) и глаз пассивки
def sym(t):
    im=Image.new('RGBA',(S,S),(0,0,0,0)); d=ImageDraw.Draw(im)
    if t=='rinkaku':
        for sx,ex in ((30,20),(54,50),(74,78),(98,108)): arc_stroke(d,bez((64,104),((sx+64)/2,60),(ex,16)),L(t),9)
    elif t=='ukaku':
        for k in range(5): crystal(d,64+(k-2)*22,70-abs(k-2)*10,50-abs(k-2)*6,12,(k-2)*0.35,C(t),L(t))
    elif t=='koukaku':
        d.polygon([(30,100),(40,30),(64,14),(88,30),(98,100),(64,114)],fill=C(t),outline=L(t)); d.line([(64,18),(64,110)],fill=L(t),width=5)
        d.polygon([(14,60),(30,40),(30,86)],fill=L(t)); d.polygon([(114,60),(98,40),(98,86)],fill=L(t))
    else:
        jaws(d,48,64,64,C(t),(255,255,255,255),0.45); d.ellipse((12,50,30,78),fill=L(t))
    im.resize((64,64),Image.LANCZOS).save(R+f'textures/gui/symbol_{t}.png')
for t in TYPES: sym(t)
im=Image.new('RGBA',(S,S),(0,0,0,0)); d=ImageDraw.Draw(im)
d.ellipse((2,2,S-3,S-3),fill=(14,8,12,255),outline=(200,200,210,255),width=5)
d.pieslice((10,30,118,98),180,360,fill=(235,235,240,255)); d.pieslice((10,30,118,98),0,180,fill=(235,235,240,255))
d.ellipse((38,36,90,92),fill=(150,20,30,255)); d.ellipse((58,40,70,88),fill=(0,0,0,255))
im.resize((32,32),Image.LANCZOS).save(R+'textures/gui/passive.png')

# ---------- lang
N={
'rinkaku':[('Кровавый шквал','Четыре щупальца поочерёдно бьют справа и слева серией быстрых ударов.'),
 ('Хватка хищника','Щупальца хватают противника и притягивают его к тебе.'),
 ('Кагуне-крюк','Щупальце цепляется за поверхность и тянет тебя к точке зацепления.'),
 ('Кровавый разлом','Все четыре щупальца разом бьют по области вокруг тебя.'),
 ('Кровавый апокалипсис','Серия мощных ударов щупалец по ближайшим противникам.'),
 ('Жажда крови','Здоровье ниже 50%: скорость +30%, урон +50%, перезарядка в 3 раза быстрее.')],
'ukaku':[('Кристальный залп','Крылья выпускают веер острых красных кристаллов по взгляду.'),
 ('Воздушный рывок','Быстрый рывок вперёд на крыльях.'),
 ('Крылья бури','Кристаллы вращаются вокруг тебя и поражают ближайших врагов.'),
 ('Кристальный шторм','Большой залп кристаллов по выбранному направлению.'),
 ('Метеоритный дождь','На выбранную область обрушивается множество красных кристаллов.'),
 ('Лёгкость хищника','Здоровье ниже 50%: скорость +30%, прыжок выше.')],
'koukaku':[('Клинок разрушения','Броня превращается в огромный клинок и наносит мощный удар.'),
 ('Стена защиты','На короткое время резко снижает входящий урон.'),
 ('Землетрясение','Удар по земле: ударная волна отбрасывает ближайших врагов.'),
 ('Стальной бастион','Броня усиливается и даёт дополнительную защиту.'),
 ('Абсолютное крушение','Кагуне становится огромным молотом и бьёт по большой области.'),
 ('Железная плоть','При низком здоровье даёт дополнительное сопротивление урону.')],
'noro':[('Укус чудовища','Четыре щупальца по очереди бросаются на врага и кусают.'),
 ('Пожирающий захват','Пасти хватают противника и притягивают к тебе.'),
 ('Регенерация','Ты восстанавливаешь часть здоровья.'),
 ('Плоть бездны','Щупальца атакуют ближайших врагов, часть урона лечит тебя.'),
 ('Пожирание','Все четыре щупальца разом атакуют ближайших врагов.'),
 ('Бессмертная плоть','Здоровье ниже 30%: сильнее регенерация и выше защита.')]}
lang={"item.kagune.parasite":"Паразит","itemGroup.kagune":"Токийский гуль — Кагуне",
 "key.categories.kagune":"Tokyo Ghoul — Kagune Controls",
 "key.kagune.wheel":"Колесо способностей","key.kagune.use":"Использовать выбранную способность",
 "key.kagune.skill1":"Способность 1","key.kagune.skill2":"Способность 2","key.kagune.skill3":"Способность 3",
 "key.kagune.skill4":"Способность 4","key.kagune.skill5":"Способность 5","key.kagune.crawl":"Режим передвижения кагуне",
 "entity.kagune.crystal":"Кристалл",
 "message.kagune.got":"Ты получил кагуне: %s","message.kagune.none":"У тебя нет кагуне. Съешь «Паразита».",
 "message.kagune.cooldown":"Перезарядка: %s с","message.kagune.notarget":"Нет цели","message.kagune.crawl.on":"Режим передвижения: ВКЛ","message.kagune.crawl.off":"Режим передвижения: ВЫКЛ",
 "kagune.wheel.passive":"Пассивная способность","kagune.wheel.cooldown":"Перезарядка: %s с","kagune.wheel.ready":"Готово","kagune.wheel.select":"ЛКМ — выбрать",
 "kagune.type.rinkaku":"Ринкаку","kagune.type.ukaku":"Укаку","kagune.type.koukaku":"Коукаку","kagune.type.noro":"Норо"}
for t in TYPES:
    for i,(n,ds) in enumerate(N[t]):
        lang[f"kagune.{t}.{i}.name"]=n; lang[f"kagune.{t}.{i}.desc"]=ds
for l in ('ru_ru','en_us'): json.dump(lang,open(R+f'lang/{l}.json','w'),ensure_ascii=False,indent=1)
json.dump({"pack":{"description":"Kagune","pack_format":15}},open('src/main/resources/pack.mcmeta','w'))
json.dump({"type":"minecraft:crafting_shapeless","ingredients":[{"item":"minecraft:rotten_flesh"},{"item":"minecraft:spider_eye"},{"item":"minecraft:fermented_spider_eye"}],
 "result":{"item":"kagune:parasite"}},open('src/main/resources/data/kagune/recipes/parasite.json','w'),indent=1)
