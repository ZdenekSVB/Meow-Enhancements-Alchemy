"""Builds Navrhy/genetika-lektvary-navrh.html: the pick page for the Alchemy + Animal Genetics potions.

Usage: python tools/gen_genetics_potions_page.py <minecraft client jar>
Textures are read from the vanilla client jar and embedded, so the page works on its own.
"""
import base64, json, sys, zipfile
from pathlib import Path

TEXTURES = {
    'potion': 'item/potion', 'potion_overlay': 'item/potion_overlay', 'splash': 'item/splash_potion',
    'lingering': 'item/lingering_potion', 'feather': 'item/feather', 'egg': 'item/egg', 'wheat': 'item/wheat',
    'seeds': 'item/wheat_seeds', 'bone_meal': 'item/bone_meal', 'milk': 'item/milk_bucket', 'clock': 'item/clock_00',
    'chorus': 'item/chorus_fruit', 'rabbit_foot': 'item/rabbit_foot', 'steve': 'entity/player/wide/steve',
    'heart': 'gui/sprites/hud/heart/full', 'heart_bg': 'gui/sprites/hud/heart/container', 'sword': 'item/iron_sword',
    'pickaxe': 'item/iron_pickaxe', 'fox': 'item/fox_spawn_egg', 'cat': 'item/cat_spawn_egg',
    'rabbit': 'item/rabbit_spawn_egg', 'frog': 'item/frog_spawn_egg', 'parrot': 'item/parrot_spawn_egg',
    'pig': 'item/pig_spawn_egg', 'cow': 'item/cow_spawn_egg', 'horse': 'item/horse_spawn_egg',
    'sheep': 'item/sheep_spawn_egg', 'chicken': 'item/chicken_spawn_egg', 'raw_chicken': 'item/chicken',
    'leather': 'item/leather', 'porkchop': 'item/porkchop', 'name_tag': 'item/name_tag', 'stand': 'item/brewing_stand',
    'book': 'item/book', 'zombie': 'item/zombie_spawn_egg', 'redstone': 'item/redstone',
}

jar = zipfile.ZipFile(sys.argv[1])
data = {k: 'data:image/png;base64,' + base64.b64encode(jar.read(f'assets/minecraft/textures/{p}.png')).decode()
        for k, p in TEXTURES.items()}

PAGE = r'''<!DOCTYPE html>
<html lang="cs"><head><meta charset="utf-8"><title>Alchemy + Animal Genetics – lektvary pro zvířata</title>
<style>
*{box-sizing:border-box}body{margin:0;background:#1d2330;color:#e8e2d4;font:14px/1.45 "Segoe UI",system-ui,sans-serif}
main{max-width:1120px;margin:0 auto;padding:22px 24px 110px}h1{font-size:20px;margin:0 0 4px}.sub{color:#9aa3b5;margin:0 0 10px}
h2{font-size:17px;margin:26px 0 8px;display:flex;align-items:center;gap:10px}h2 .k{background:#2a3142;border-radius:4px;padding:0 8px;color:#f2c94c}
h2 .q{font-size:13px;font-weight:400;color:#9aa3b5}
.row{display:flex;gap:14px;flex-wrap:wrap}.card{background:#2a3142;border:2px solid transparent;border-radius:8px;padding:12px;width:336px;cursor:pointer}
.row.multi .card{width:208px}.row.multi canvas{width:184px!important;height:104px!important}
.card:hover{border-color:#4a5677}.card.on{border-color:#f2c94c;background:#323a4f}.lbl{font-weight:600;font-size:15px;margin-bottom:8px}.lbl b{background:#1d2330;border-radius:4px;padding:0 8px;color:#f2c94c;margin-right:6px}
canvas{image-rendering:pixelated;display:block;border-radius:4px}.pm{font-size:12px;margin-top:8px;color:#c9c2b2}.p{color:#8fd19e}.m{color:#e08a70}
.fixed{background:#232a3a;border-radius:8px;padding:10px 14px;margin-top:22px;font-size:13px;color:#c9c2b2}.fixed b{color:#f3e2b8}
#pick{position:fixed;left:0;right:0;bottom:0;background:#141922;border-top:1px solid #3a4560;padding:10px 24px;display:flex;gap:14px;align-items:center;flex-wrap:wrap}
#pick code{background:#2a3142;padding:3px 8px;border-radius:4px;color:#f2c94c;font:13px Consolas,monospace}#pick button{background:#3a4560;color:#fff;border:0;border-radius:5px;padding:6px 12px;cursor:pointer}
</style></head>
<body><main>
<h1>Lektvary pro zvířata · Alchemy + Animal Genetics</h1>
<p class="sub">Tvůj nápad: lektvar růstu, změny pohlaví a slepičí proměny. V řádku L můžeš označit víc lektvarů, v ostatních řádcích vyber jednu variantu. Kód dole zkopíruj a pošli mi ho.</p>
<div id="sections"></div>
<div class="fixed"><b>Dané z tvého zadání:</b> proměněné zvíře má model, životy a drop slepice (kdo ho zabije, dostane slepičí maso a peří). Hráč jako slepice je zhruba 1 blok vysoký, má životy slepice a padá pomalu jako slepice. Vrhací lektvar zasáhne zvířata kolem, doznívající udělá mrak a kadidelnice je umí taky.<br>
<b>Můj návrh navíc:</b> po návratu má zvíře stejný podíl životů jako slepice (napůl zraněná slepice = napůl zraněná kráva). Jméno, sedlo, ochočení a geny koně zůstanou. Proměněný kůň se nedá osedlat ani pářit.<br>
<b>Pohlaví</b> zná Animal Genetics zatím jen u koní, proto lektvar pohlaví účinkuje jen na koně.</div>
</main>
<div id="pick"><span>Výběr:</span><code id="pickTxt"></code><button id="copy">Zkopírovat</button></div>
<script>
const T=__TEXTURES__;
const IM={};
const load=()=>Promise.all(Object.keys(T).map(k=>new Promise(r=>{const i=new Image();i.onload=()=>{IM[k]=i;r()};i.src=T[k]})));
const W=128,H=72,S=2.4;
const C={grow:'#9ccc3c',sex:'#d870c8',hen:'#efe3c0',fert:'#ff6f9c',young:'#8fd3ff'};
function bg(x){x.fillStyle='#9cc3f0';x.fillRect(0,0,W,H);x.fillStyle='#6a9a3a';x.fillRect(0,H-12,W,4);x.fillStyle='#7a5434';x.fillRect(0,H-8,W,8)}
function bgGui(x){x.fillStyle='#c6c6c6';x.fillRect(0,0,W,H)}
function it(x,k,X,Y,s=16){const i=IM[k];x.drawImage(i,0,0,i.width,Math.min(i.height,i.width),X,Y,s,s)}
function face(x,X,Y,s=16){x.drawImage(IM.steve,8,8,8,8,X,Y,s,s);x.drawImage(IM.steve,40,8,8,8,X,Y,s,s)}
function tint(x,mask,col,X,Y,s=16){const c=document.createElement('canvas');c.width=c.height=16;const o=c.getContext('2d');o.drawImage(IM[mask],0,0,16,16,0,0,16,16);o.globalCompositeOperation='multiply';o.fillStyle=col;o.fillRect(0,0,16,16);o.globalCompositeOperation='destination-in';o.drawImage(IM[mask],0,0,16,16,0,0,16,16);x.drawImage(c,X,Y,s,s)}
function pot(x,col,X,Y,s=16,kind='potion'){tint(x,'potion_overlay',col,X,Y,s);it(x,kind,X,Y,s)}
function tx(x,t,X,Y,c='#303030',sz=7){x.font='bold '+sz+'px "Segoe UI",sans-serif';x.fillStyle=c;x.fillText(t,X,Y)}
function arrow(x,X,Y,l=14,c='#303030'){x.fillStyle=c;x.fillRect(X,Y,l,2);x.beginPath();x.moveTo(X+l+4,Y+1);x.lineTo(X+l-1,Y-3);x.lineTo(X+l-1,Y+5);x.fill()}
function cross(x,X,Y,s=12){x.strokeStyle='#d02020';x.lineWidth=2;x.beginPath();x.moveTo(X,Y);x.lineTo(X+s,Y+s);x.moveTo(X+s,Y);x.lineTo(X,Y+s);x.stroke();x.lineWidth=1}
function ok(x,X,Y){x.strokeStyle='#2c9a3c';x.lineWidth=2;x.beginPath();x.moveTo(X,Y+5);x.lineTo(X+4,Y+9);x.lineTo(X+11,Y);x.stroke();x.lineWidth=1}
function hearts(x,n,X,Y,max=10){for(let i=0;i<max;i++){x.drawImage(IM.heart_bg,X+i*8,Y);if(i<n)x.drawImage(IM.heart,X+i*8,Y)}}
function plus(x,X,Y){tx(x,'+',X,Y,'#303030',10)}
function sym(x,t,X,Y){tx(x,t,X,Y,t==='♀'?'#c0307a':'#2a5ad0',11)}
function bubble(x,X,Y,w,h){x.fillStyle='rgba(255,255,255,.75)';x.fillRect(X,Y,w,h)}
function ing(x,k,col){bgGui(x);it(x,k,8,6,14);plus(x,25,17);pot(x,col,34,6,14);x.fillStyle='rgba(0,0,0,.12)';x.fillRect(0,26,W,1)}

const D={
 // L – which potions (several)
 L1(x){ing(x,'bone_meal',C.grow);it(x,'cow',14,44,10);arrow(x,30,50);it(x,'cow',54,32,26);tx(x,'mládě → dospělé',76,52,'#303030',7)},
 L2(x){ing(x,'chorus',C.sex);it(x,'horse',8,36,24);sym(x,'♀',36,52);arrow(x,48,48);it(x,'horse',72,36,24);sym(x,'♂',100,52)},
 L3(x){ing(x,'feather',C.hen);it(x,'cow',8,36,24);arrow(x,38,48);it(x,'chicken',62,38,20);it(x,'clock',90,40,14);tx(x,'na čas',88,64,'#303030',7)},
 L4(x){ing(x,'wheat',C.fert);it(x,'cow',8,38,20);it(x,'cow',26,38,20);x.drawImage(IM.heart,50,45);arrow(x,62,49,10);it(x,'clock',82,40,14);tx(x,'hned znovu',72,66,'#303030',7)},
 L5(x){ing(x,'egg',C.young);it(x,'cow',8,32,26);arrow(x,40,48);it(x,'cow',66,44,12);it(x,'clock',90,40,14);tx(x,'na čas mládě',66,66,'#303030',7)},
 // Z – which mods
 ZA(x){bgGui(x);it(x,'stand',10,10,20);plus(x,34,25);it(x,'horse',44,10,20);arrow(x,70,20);[C.grow,C.sex,C.hen].forEach((c,i)=>pot(x,c,90+i*12,12,14));tx(x,'Alchemy + Genetics',8,50,'#303030',8);tx(x,'jinak nic',8,62,'#606060',7)},
 ZB(x){bgGui(x);it(x,'stand',10,6,18);arrow(x,34,15);pot(x,C.grow,56,6,14);pot(x,C.hen,70,6,14);tx(x,'vždy',92,18,'#606060',7);
   it(x,'horse',10,36,18);arrow(x,34,45);pot(x,C.sex,56,36,14);tx(x,'jen s Genetics',74,48,'#606060',7)},
 ZC(x){bgGui(x);it(x,'horse',10,10,20);arrow(x,36,20);[C.grow,C.sex,C.hen].forEach((c,i)=>pot(x,c,58+i*12,12,14));tx(x,'vše v Genetics',8,50,'#303030',8);tx(x,'vaří se ve vanilla stojanu',8,62,'#606060',7)},
 // R – growth
 RA(x){bg(x);it(x,'cow',10,44,12);pot(x,C.grow,28,20,14,'splash');arrow(x,46,50);it(x,'cow',70,30,28);tx(x,'hned',102,50,'#303030',8)},
 RB(x){bg(x);it(x,'clock',6,8,14);tx(x,'10× rychleji',24,19,'#303030',8);[10,14,19,25].forEach((s,i)=>it(x,'cow',8+i*28,60-s,s))},
 RC(x){bgGui(x);pot(x,C.grow,8,10,14);x.fillStyle='#555';x.fillRect(28,15,80,6);x.fillStyle=C.grow;x.fillRect(29,16,39,4);tx(x,'½',110,21,'#303030',8);
   pot(x,C.grow,8,36,14);pot(x,C.grow,22,36,14);x.fillStyle='#555';x.fillRect(40,41,68,6);x.fillStyle=C.grow;x.fillRect(41,42,66,4);tx(x,'1',110,47,'#303030',8);tx(x,'jako krmení, ale velký krok',8,66,'#606060',7)},
 // P – sex
 PA(x){bg(x);it(x,'horse',6,34,24);sym(x,'♀',32,50);arrow(x,44,46);it(x,'horse',66,34,24);sym(x,'♂',92,50);it(x,'book',104,10,16);tx(x,'trvale',6,14,'#303030',8)},
 PB(x){bg(x);it(x,'horse',4,36,20);sym(x,'♀',26,50);arrow(x,36,46,8);it(x,'horse',52,36,20);sym(x,'♂',74,50);arrow(x,84,46,8);sym(x,'♀',104,50);it(x,'clock',54,8,14)},
 PC(x){bg(x);it(x,'horse',6,34,24);sym(x,'♀',32,50);x.fillStyle='#303030';x.fillRect(44,40,10,1);x.fillRect(44,40,1,16);x.fillRect(44,55,10,1);
   arrow(x,56,39,8);sym(x,'♂',72,44);tx(x,'50 %',86,44,'#303030',8);arrow(x,56,54,8);sym(x,'♀',72,60);tx(x,'50 %',86,60,'#303030',8)},
 // S – into what
 SA(x){bg(x);['cow','pig','horse'].forEach((k,i)=>it(x,k,6,6+i*20,16));arrow(x,30,34,22);it(x,'chicken',64,24,26);tx(x,'vždy slepice',62,64,'#303030',7)},
 SB(x){bgGui(x);[['feather','chicken'],['rabbit_foot','rabbit'],['seeds','parrot']].forEach(([a,b],i)=>{it(x,a,10,4+i*22,16);arrow(x,32,12+i*22,14);it(x,b,56,4+i*22,16)});tx(x,'přísada',80,22,'#606060',7);tx(x,'= zvíře',80,32,'#606060',7)},
 SC(x){bg(x);it(x,'cow',6,32,24);arrow(x,34,44);bubble(x,56,10,64,44);tx(x,'?',58,20,'#303030',10);['chicken','rabbit','frog','parrot'].forEach((k,i)=>it(x,k,62+(i%2)*26,16+Math.floor(i/2)*18,16))},
 // H – the player as a hen
 HA(x){bg(x);face(x,6,8,16);arrow(x,26,15,10);it(x,'chicken',44,4,22);hearts(x,2,72,8,2);it(x,'feather',94,4,14);
   it(x,'sword',10,36,16);cross(x,12,38);it(x,'pickaxe',34,36,16);cross(x,36,38);pot(x,'#ffffff',60,36,16);ok(x,80,40);tx(x,'jen pít',90,48,'#303030',7)},
 HB(x){bg(x);face(x,6,8,16);arrow(x,26,15,10);it(x,'chicken',44,4,22);hearts(x,2,72,8,2);it(x,'feather',94,4,14);
   it(x,'sword',10,36,16);ok(x,28,40);it(x,'pickaxe',44,36,16);ok(x,62,40);tx(x,'ruce normálně',78,48,'#303030',7)},
 HC(x){bg(x);face(x,6,6,14);arrow(x,24,12,8);it(x,'chicken',38,2,20);hearts(x,2,62,6,2);it(x,'feather',82,2,14);
   it(x,'egg',8,30,14);tx(x,'snáší',24,41,'#303030',7);it(x,'seeds',56,30,14);x.drawImage(IM.heart,72,33);tx(x,'léčí',84,41,'#303030',7);
   it(x,'fox',8,50,14);it(x,'cat',24,50,14);tx(x,'loví tě',42,61,'#c03030',7)},
 // D – how long
 DA(x){bgGui(x);it(x,'clock',10,10,18);tx(x,'1:30',32,23,'#303030',10);it(x,'redstone',70,10,16);tx(x,'déle',88,22,'#606060',7);it(x,'milk',10,40,18);ok(x,32,44);tx(x,'mléko zruší',48,52,'#303030',8)},
 DB(x){bgGui(x);it(x,'clock',10,10,18);tx(x,'1:30',32,23,'#303030',10);it(x,'redstone',70,10,16);tx(x,'déle',88,22,'#606060',7);it(x,'milk',10,40,18);cross(x,12,42,14);tx(x,'jen čas',40,52,'#303030',8)},
 DC(x){bgGui(x);tx(x,'∞',14,30,'#303030',22);tx(x,'trvale',40,24,'#303030',9);pot(x,'#5ad0b0',10,42,18);tx(x,'protilék vrátí',34,54,'#303030',8)},
};

const SECTIONS=[
 ['L','Které lektvary chceš (označ víc)',true,[['1','Růst','kostní moučka; mládě hned vyroste',['+ tvůj nápad','']],
  ['2','Pohlaví','chorus; klisna ↔ hřebec',['+ tvůj nápad','− jen koně']],
  ['3','Slepičí proměna','pírko; zvíře nebo hráč je na čas slepice',['+ tvůj nápad','']],
  ['4','Plodnost (můj nápad)','pšenice; zvíře se může hned znovu pářit',['+ rychlejší chov koní','− méně čekání']],
  ['5','Omlazení (můj nápad)','vejce; dospělé zvíře je na čas mládětem',['+ opak růstu, legrace','− málo užitečné']]]],
 ['Z','Kdy jsou lektvary ve hře',false,[['A','Jen s oběma mody','lektvary se objeví, jen když máš Alchemy i Animal Genetics',['+ přesně jak jsi psal','− kdo má jen Alchemy, nic nedostane']],
  ['B','Růst a slepice vždy, pohlaví s Genetics','co nepotřebuje geny, je v Alchemy vždy; pohlaví přibude s Animal Genetics',['+ víc hráčů si užije','− Alchemy bez Genetics má zvířecí lektvary']],
  ['C','Vše v Animal Genetics','lektvary přidá Genetics a vaří se i ve vanilla stojanu, Alchemy nemusíš mít',['+ hráč chovatel nepotřebuje druhý mod','− nevyužijí se věci z Alchemy']]]],
 ['R','Jak působí růst',false,[['A','Hned dospělé','zasažené mládě okamžitě vyroste',['+ jednoduché a jasné','− chov je pak hodně rychlý']],
  ['B','Zrychlený růst','po dobu účinku roste mládě 10× rychleji',['+ vidíš, jak roste','− musíš počkat']],
  ['C','Velký krok','jedna lahev = půl růstu, dvě lahve = dospělé',['+ dražší, chov zůstane hrou','− dvě lahve na zvíře']]]],
 ['P','Jak působí pohlaví (koně)',false,[['A','Trvale','klisna se stane hřebcem nebo naopak, zapíše se do plemenné knihy',['+ srovnáš poměr ve stádě','− chov přestane řešit štěstí']],
  ['B','Na čas','po dobu účinku má kůň opačné pohlaví, pak se vrátí',['+ jedno páření navíc','− zmatek v knize']],
  ['C','Hod mincí','50 % se pohlaví změní natrvalo, jinak nic',['+ chov zůstane trochu náhodný','− můžeš vyplýtvat lahve']]]],
 ['S','Na co proměna mění',false,[['A','Vždy slepice','každý lektvar udělá slepici, jak jsi psal',['+ jednoduché, poznáš ho hned','− jen jedno zvíře']],
  ['B','Podle přísady','pírko = slepice, králičí tlapka = králík, semínka = papoušek',['+ víc zvířat, ty vybereš','− víc receptů']],
  ['C','Náhodné malé zvíře','slepice, králík, žába nebo papoušek, podle náhody',['+ překvapení, legrace','− nevíš, co dostaneš']]]],
 ['H','Hráč jako slepice',false,[['A','Celá slepice','1 blok, 2 srdce, pomalý pád; nejde kopat, bojovat ani stavět, jen chodit a pít',['+ opravdu jsi slepice','− na čas skoro nic neuděláš']],
  ['B','Slepičí tělo','1 blok, 2 srdce, pomalý pád; ruce fungují normálně',['+ projdeš dírou 1×1 a přežiješ pád','− málo omezení']],
  ['C','Slepice se vším','jako B + snášíš vejce, semínka léčí, lišky a kočky tě loví',['+ nejvíc „slepičí“ chování','− nejvíc práce, lišky nebezpečné']]]],
 ['D','Jak dlouho proměna trvá',false,[['A','Čas, mléko zruší','1:30 jako lektvar, redstone prodlouží, mléko ji ukončí',['+ jako ostatní lektvary','− snadno se zruší']],
  ['B','Jen čas','1:30, redstone prodlouží, mléko nepomůže',['+ proměna se nedá obejít','− na zvířeti nic nevrátíš dřív']],
  ['C','Trvale do protiléku','zůstane slepicí, dokud nedostane lektvar zpětné proměny',['+ slepicí farma z krav, kouzlo','− další lektvar navíc']]]]];

const pick={};
function update(){document.getElementById('pickTxt').textContent='Zvířata '+SECTIONS.map(([k,,multi])=>{const v=pick[k];return k+'-'+(multi?([...(v||[])].sort().join('')||'?'):(v||'?'))}).join(' ')}
function scene(fn){const c=document.createElement('canvas');c.width=W;c.height=H;c.style.width=W*S+'px';c.style.height=H*S+'px';const x=c.getContext('2d');x.imageSmoothingEnabled=false;D[fn](x);return c}
load().then(()=>{const root=document.getElementById('sections');
 SECTIONS.forEach(([k,title,multi,vars])=>{const h=document.createElement('h2');h.innerHTML='<span class="k">'+k+'</span>'+title;root.append(h);
  const row=document.createElement('div');row.className='row'+(multi?' multi':'');root.append(row);if(multi)pick[k]=new Set();
  vars.forEach(([v,name,desc,pm])=>{const d=document.createElement('div');d.className='card';d.innerHTML='<div class="lbl"><b>'+v+'</b>'+name+'</div>';d.append(scene(k+v));
   d.insertAdjacentHTML('beforeend','<div class="pm">'+desc+'<br><span class="p">'+pm[0]+'</span>'+(pm[1]?'<br><span class="m">'+pm[1]+'</span>':'')+'</div>');
   d.onclick=()=>{if(multi){d.classList.toggle('on');d.classList.contains('on')?pick[k].add(v):pick[k].delete(v)}
     else{row.querySelectorAll('.card').forEach(e=>e.classList.remove('on'));d.classList.add('on');pick[k]=v}update()};row.append(d)})});
 update()});
document.getElementById('copy').onclick=()=>navigator.clipboard.writeText(document.getElementById('pickTxt').textContent);
</script></body></html>
'''

out = Path(__file__).resolve().parent.parent / 'Navrhy' / 'genetika-lektvary-navrh.html'
out.write_text(PAGE.replace('__TEXTURES__', json.dumps(data)), encoding='utf-8')
print(out, out.stat().st_size)
