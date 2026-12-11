"""Builds Navrhy/kotel-vzhled-navrh.html: the pick page for how the great kettle and its hearth look.

Usage: python tools/gen_kettle_look_page.py <minecraft client jar>
Textures are read from the vanilla client jar and embedded; the scenes are drawn by a small voxel renderer
(orthographic, 45° from the side, 30° from above, z-buffered), so they look like the blocks would in game.
"""
import base64, json, sys, zipfile
from pathlib import Path

TEXTURES = {
    'c_side': 'block/cauldron_side', 'c_top': 'block/cauldron_top', 'c_inner': 'block/cauldron_inner',
    'c_bottom': 'block/cauldron_bottom', 'log': 'block/campfire_log', 'log_lit': 'block/campfire_log_lit',
    'soul_log_lit': 'block/soul_campfire_log_lit', 'fire': 'block/campfire_fire', 'soul_fire': 'block/soul_campfire_fire',
    'cobble': 'block/cobblestone', 'stone_bricks': 'block/stone_bricks', 'bricks': 'block/bricks',
    'water': 'block/water_still', 'grass': 'block/grass_block_top', 'campfire': 'item/campfire',
    'cauldron': 'item/cauldron', 'soul_campfire': 'item/soul_campfire',
}

jar = zipfile.ZipFile(sys.argv[1])
data = {k: 'data:image/png;base64,' + base64.b64encode(jar.read(f'assets/minecraft/textures/{p}.png')).decode()
        for k, p in TEXTURES.items()}

PAGE = r'''<!DOCTYPE html>
<html lang="cs"><head><meta charset="utf-8"><title>Alchemy – velký kotel na táboráku</title>
<meta name="claude:search" content="Výběrová stránka vzhledu velkého kotle pro Minecraft mod Meow Alchemy. Druhé kolo: velký vanilla kotel postavený na velkém táboráku ve třech podobách a dvě možnosti hladiny lektvaru, kreslené z vanilla textur v izometrickém pohledu s náhledem a posuvníkem dávek. Klikem se vybírá varianta a dole vzniká kód výběru ke zkopírování.">
<meta name="viewport" content="width=device-width,initial-scale=1">
<style>
*{box-sizing:border-box}body{margin:0;background:#1d2330;color:#e8e2d4;font:14px/1.45 "Segoe UI",system-ui,sans-serif}
main{max-width:1120px;margin:0 auto;padding:22px 24px 110px}h1{font-size:20px;margin:0 0 4px}.sub{color:#9aa3b5;margin:0 0 10px}
h2{font-size:17px;margin:26px 0 8px;display:flex;align-items:center;gap:10px}h2 .k{background:#2a3142;border-radius:4px;padding:0 8px;color:#f2c94c}
h2 .q{font-size:13px;font-weight:400;color:#9aa3b5}
.row{display:flex;gap:14px;flex-wrap:wrap}.card{background:#2a3142;border:2px solid transparent;border-radius:8px;padding:12px;width:344px;cursor:pointer}
.card:hover{border-color:#4a5677}.card.on{border-color:#f2c94c;background:#323a4f}.lbl{font-weight:600;font-size:15px;margin-bottom:8px}.lbl b{background:#1d2330;border-radius:4px;padding:0 8px;color:#f2c94c;margin-right:6px}
canvas{image-rendering:pixelated;display:block;border-radius:4px;width:100%}.pm{font-size:12px;margin-top:8px;color:#c9c2b2}.p{color:#8fd19e}.m{color:#e08a70}
.hero{display:flex;gap:20px;align-items:flex-start;flex-wrap:wrap;background:#232a3a;border-radius:8px;padding:14px}.hero canvas{width:520px;max-width:100%}
.hero .side{flex:1;min-width:260px}.hero label{display:block;margin:6px 0;cursor:pointer}.now{font-size:16px;font-weight:600;color:#f3e2b8;margin-bottom:8px}
.fixed{background:#232a3a;border-radius:8px;padding:10px 14px;margin-top:22px;font-size:13px;color:#c9c2b2}.fixed b{color:#f3e2b8}
#pick{position:fixed;left:0;right:0;bottom:0;background:#141922;border-top:1px solid #3a4560;padding:10px 24px;display:flex;gap:14px;align-items:center;flex-wrap:wrap}
#pick code{background:#2a3142;padding:3px 8px;border-radius:4px;color:#f2c94c;font:13px Consolas,monospace}#pick button{background:#3a4560;color:#fff;border:0;border-radius:5px;padding:6px 12px;cursor:pointer}
</style></head>
<body><main>
<h1>Velký kotel · kolo 2: kotel na táboráku</h1>
<p class="sub">Podle tebe: vanilla kotel, který nelevituje, hlubší místo na lektvar, prázdný kotel je vidět jako prázdný a pod ním velký táborák, který dává smysl. Kotel teď zabírá celé 2×2×2 bloky, tedy místo kotlíků i táboráků. Vyber, jak sedí na ohni a jak stoupá hladina. Posuvníkem nahoře zkusíš počet dávek.</p>
<div class="hero"><canvas id="hero"></canvas><div class="side"><div class="now" id="heroTxt"></div>
<label><input type="checkbox" id="soul"> duší táboráky (modrý oheň, vaří 40 s místo 60 s)</label>
<label>Dávky v kotli: <b id="dosesTxt">6</b> z 9<br><input type="range" id="doses" min="0" max="9" value="6" style="width:240px"></label>
<p class="pm">Pohled shora z rohu, jako bys stál vedle kotle. Kreslené z vanilla textur ve skutečné velikosti bloků.</p></div></div>
<div id="sections"></div>
<div class="fixed"><b>Z kola 1 a tvého zadání:</b> kotel je zvětšený vanilla kotlík (K-A) a ohniště je velký táborák. Kotel se přemění sám, jakmile stojí 4 prázdné kotlíky 2×2 na 4 táborácích, Shift + klik už nebude potřeba. Kotel s ohněm pak zabírá oba patra: dole oheň a nohy, nahoře nádoba.<br>
<b>Hladina funguje:</b> prázdný kotel ukazuje dno a vnitřní stěny, s každou dávkou (nebo po třech, podle H) hladina stoupne, nabíráním lahví klesá. Barva je barva lektvaru, při vaření bublá.<br>
<b>Oheň:</b> hoří, když hořely táboráky. Vodou nebo lopatou uhasíš, křesadlem zapálíš. Ze 4 duší táboráků hoří modře a vaří za 40 s. Rozbitím ohně dostaneš 4 stejné táboráky a kotel se rozpadne na 4 kotlíky (lektvar se ztratí), rozbitím kotle zbudou 4 kotlíky a 4 táboráky.</div>
</main>
<div id="pick"><span>Výběr:</span><code id="pickTxt"></code><button id="copy">Zkopírovat</button></div>
<script>
const T=__TEXTURES__;
const TX={};
const load=()=>Promise.all(Object.keys(T).map(k=>new Promise(r=>{const i=new Image();i.onload=()=>{const c=document.createElement('canvas');c.width=i.width;c.height=i.height;const o=c.getContext('2d');o.drawImage(i,0,0);TX[k]={w:i.width,d:o.getImageData(0,0,i.width,i.height).data,img:i};r()};i.src=T[k]})));

// ---- voxel renderer: orthographic, yaw 45°, pitch 30°, z-buffer ----
const E=[Math.SQRT1_2*Math.cos(Math.PI/6),Math.sin(Math.PI/6),Math.SQRT1_2*Math.cos(Math.PI/6)];
const R=[Math.SQRT1_2,0,-Math.SQRT1_2];
const U=[-Math.SQRT1_2*Math.sin(Math.PI/6),Math.cos(Math.PI/6),-Math.SQRT1_2*Math.sin(Math.PI/6)];
const dot=(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2];
function hex(c){return[parseInt(c.slice(1,3),16)/255,parseInt(c.slice(3,5),16)/255,parseInt(c.slice(5,7),16)/255]}
function makeView(w,h,k,ox,oy){return{w,h,k,ox,oy,img:new ImageData(w,h),z:new Float32Array(w*h).fill(-1e9)}}
function proj(v,p){return[v.ox+v.k*dot(p,R),v.oy-v.k*dot(p,U)]}
// quad: origin O, edges A (texture u) and B (texture v), texture uv window in texels, scale = world px per texel
function quad(v,O,A,B,tex,o={}){
  const t=TX[tex],tw=t.w,sh=o.shade??1,tint=o.tint?hex(o.tint):[1,1,1],sc=o.scale??1,u0=o.u0??0,v0=o.v0??0;
  const la=Math.hypot(...A),lb=Math.hypot(...B);const uLen=o.uw??la/sc,vLen=o.vh??lb/sc;
  const P=proj(v,O),PA=proj(v,[O[0]+A[0],O[1]+A[1],O[2]+A[2]]),PB=proj(v,[O[0]+B[0],O[1]+B[1],O[2]+B[2]]);
  const a=[PA[0]-P[0],PA[1]-P[1]],b=[PB[0]-P[0],PB[1]-P[1]],det=a[0]*b[1]-a[1]*b[0];if(Math.abs(det)<1e-6)return;
  const xs=[P[0],PA[0],PB[0],PA[0]+b[0]],ys=[P[1],PA[1],PB[1],PA[1]+b[1]];
  const x0=Math.max(0,Math.floor(Math.min(...xs))),x1=Math.min(v.w-1,Math.ceil(Math.max(...xs))),y0=Math.max(0,Math.floor(Math.min(...ys))),y1=Math.min(v.h-1,Math.ceil(Math.max(...ys)));
  const d0=dot(O,E),dA=dot(A,E),dB=dot(B,E),D=v.img.data;
  for(let y=y0;y<=y1;y++)for(let x=x0;x<=x1;x++){
    const px=x+.5-P[0],py=y+.5-P[1];const s=(px*b[1]-py*b[0])/det,q=(a[0]*py-a[1]*px)/det;
    if(s<0||s>=1||q<0||q>=1)continue;
    const depth=d0+s*dA+q*dB,i=y*v.w+x;if(depth<=v.z[i])continue;
    const tu=((Math.floor(u0+s*uLen)%tw)+tw)%tw,tv=((Math.floor(v0+q*vLen)%tw)+tw)%tw,ti=(tv*tw+tu)*4;
    if(t.d[ti+3]<128)continue;v.z[i]=depth;
    D[i*4]=t.d[ti]*sh*tint[0];D[i*4+1]=t.d[ti+1]*sh*tint[1];D[i*4+2]=t.d[ti+2]*sh*tint[2];D[i*4+3]=255}
}
// box: draws the three faces the camera sees (top, south +z, east +x); f = texture or {top,south,east,side}
function box(v,x0,y0,z0,x1,y1,z1,f,o={}){
  const g=k=>typeof f==='string'?f:(f[k]??f.side);const sc=o.scale??1;
  quad(v,[x0,y1,z0],[x1-x0,0,0],[0,0,z1-z0],g('top'),{...o,shade:1,u0:x0/sc,v0:z0/sc});
  quad(v,[x0,y1,z1],[x1-x0,0,0],[0,-(y1-y0),0],g('south'),{...o,shade:.8,u0:x0/sc,v0:(32-y1)/sc});
  quad(v,[x1,y1,z1],[0,0,-(z1-z0)],[0,-(y1-y0),0],g('east'),{...o,shade:.62,u0:-z1/sc,v0:(32-y1)/sc});
}
// hollow ring of walls (outer x0..x1, z0..z1, thickness th), inner faces with f.inner
function ring(v,x0,y0,z0,x1,y1,z1,th,f,o={}){
  const inner=f.inner??f.side;
  box(v,x0,y0,z0,x1,y1,z0+th,{top:f.top,side:f.side,south:inner},o);
  box(v,x0,y0,z1-th,x1,y1,z1,{top:f.top,side:f.side},o);
  box(v,x0,y0,z0+th,x0+th,y1,z1-th,{top:f.top,side:f.side,east:inner},o);
  box(v,x1-th,y0,z0+th,x1,y1,z1-th,{top:f.top,side:f.side},o);
}
function fire(v,x0,z0,x1,z1,y0,y1,tex,ember){
  const w=x1-x0,h=y1-y0,cx=(x0+x1)/2,cz=(z0+z1)/2;
  quad(v,[x0,y1,cz],[w,0,0],[0,-h,0],tex,{uw:16,vh:16});
  quad(v,[cx,y1,z1],[0,0,-(z1-z0)],[0,-h,0],tex,{uw:16,vh:16});
  quad(v,[x0+2,y1,z1-2],[w-4,0,-(z1-z0-4)],[0,-h,0],tex,{uw:16,vh:16});
}
function liquid(v,x0,z0,x1,z1,y,col){quad(v,[x0,y,z0],[x1-x0,0,0],[0,0,z1-z0],'water',{tint:col,scale:2})}

const CAUL={top:'c_top',side:'c_side',inner:'c_inner'};
const LIQ='#b45ad8';
// the vanilla cauldron doubled (texels doubled too), its legs standing on y = base
function kettle(v,base,legH,doses,steps){const s=2,o={scale:2};
  const legs=[[0,0,4,2],[0,2,2,4],[12,0,16,2],[14,2,16,4],[0,14,4,16],[0,12,2,14],[12,14,16,16],[14,12,16,14]];
  legs.forEach(([a,b,c,d])=>box(v,a*s,base,b*s,c*s,base+legH,d*s,{top:'c_bottom',side:'c_side'},o));
  const f=base+legH;box(v,4,f,4,28,f+2,28,{top:'c_inner',side:'c_side'},o);
  ring(v,0,f,0,32,32,32,4,CAUL,o);
  const n=steps===3?Math.ceil(doses/3)*3:doses;
  if(n>0)liquid(v,4,4,28,28,f+2+(30-(f+2))*n/9,LIQ);
  return 32-(f+2)}
function flames(v,O,A,h,tex){const w=Math.hypot(...A);quad(v,[O[0],O[1]+h,O[2]],A,[0,-h,0],tex,{uw:w,vh:16})}
const SETUP={
 // A: legs on the ground, logs crossing under it and sticking out on all four sides, flames licking the sides
 A(v,soul,doses,steps){const lit=soul?'soul_log_lit':'log_lit',fx=soul?'soul_fire':'fire';
  box(v,4,0,4,28,1,28,lit);
  box(v,3,0,10,29,4,15,'log');box(v,3,0,17,29,4,22,'log');
  box(v,10,4,3,15,8,29,'log');box(v,17,4,3,22,8,29,'log');
  flames(v,[5,1,16],[22,0,0],10,fx);flames(v,[16,1,27],[0,0,-22],10,fx);flames(v,[6,1,26],[20,0,-20],10,fx);
  return kettle(v,0,10,doses,steps)},
 // B: the vanilla campfire doubled; the kettle stands with short legs on the upper logs
 B(v,soul,doses,steps){const lit=soul?'soul_log_lit':'log_lit',fx=soul?'soul_fire':'fire';
  box(v,8,0,1,24,2,31,lit);
  box(v,2,0,-3,8,6,35,'log');box(v,24,0,-3,30,6,35,'log');
  box(v,-3,5,3,35,11,9,'log');box(v,-3,5,23,35,11,29,'log');
  flames(v,[6,2,16],[20,0,0],12,fx);flames(v,[16,2,26],[0,0,-20],12,fx);
  return kettle(v,11,3,doses,steps)},
 // C: no legs, the kettle sits in the embers inside a frame of logs, flames rising all around it
 C(v,soul,doses,steps){const lit=soul?'soul_log_lit':'log_lit',fx=soul?'soul_fire':'fire',o={scale:2};
  box(v,-1,0,-1,33,1,33,lit);
  box(v,-5,0,-5,37,6,-1,'log');box(v,-5,0,33,37,6,37,'log');box(v,-5,0,-1,-1,6,33,'log');box(v,33,0,-1,37,6,33,'log');
  flames(v,[0,1,32.5],[32,0,0],13,fx);flames(v,[32.5,1,32],[0,0,-32],13,fx);
  return kettle(v,1,1,doses,steps)},
};
function ground(v){quad(v,[-8,0,-8],[48,0,0],[0,0,48],'grass',{tint:'#79c05a'})}
function render(canvas,set,steps,soul,doses,K=5){
  const w=Math.round(80*K),h=Math.round(72*K),v=makeView(w,h,K,w/2,h*0.6);
  ground(v);const depth=SETUP[set](v,soul,doses,steps);
  canvas.width=w;canvas.height=h;const x=canvas.getContext('2d');x.fillStyle='#9cc3f0';x.fillRect(0,0,w,h);
  const t=document.createElement('canvas');t.width=w;t.height=h;t.getContext('2d').putImageData(v.img,0,0);x.drawImage(t,0,0);
  return depth}

const SECTIONS=[
 ['S','Kotel na ohni','jak kotel sedí na velkém táboráku',[
  ['A','Na nohách nad ohněm','Kotel stojí nohami na zemi, mezi nohama jsou vyšší mezery. Pod ním leží zkřížená polena a hoří oheň, nic nepřečnívá ven za kotel.',['+ nic nelevituje, nohy stojí na zemi','+ oheň a polena jsou vidět mezi nohama','+ hloubka 20 px (vanilla kotlík má 12)'],['− oheň je vidět jen mezi nohama']],
  ['B','Na velkém táboráku','Vanilla táborák 2× větší, kotel stojí krátkými nohami na horních polenech. Oheň hoří mezi polény pod ním.',['+ přesně tvar vanilla táboráku','+ kotel jasně stojí na polenech'],['− nejmělčí: 16 px']],
  ['C','Zasazený do žhavých uhlíků','Kotel bez nohou sedí přímo v uhlících, kolem dokola rám z polen a plameny stoupají po celém obvodu.',['+ nejhlubší: 28 px','+ oheň je vidět ze všech stran'],['− kotel nemá nohy jako vanilla kotlík']],
 ]],
 ['H','Hladina','jak stoupá lektvar',[
  ['A','Po každé dávce','9 stupňů: každá nalitá lahev zvedne hladinu, každá nabraná ji sníží.',['+ hned vidíš, kolik dávek zbývá'],['− víc stupňů modelu (9)']],
  ['B','Po třech dávkách','3 stupně jako vanilla kotlík: hladina se pohne po každé třetí dávce.',['+ jako vanilla kotlík'],['− 1 a 3 dávky vypadají stejně']],
 ]],
];
const pick={S:'A',H:'A'};
function opts(){return{soul:document.getElementById('soul').checked,doses:+document.getElementById('doses').value}}
function update(){
  document.getElementById('pickTxt').textContent='Kotel '+SECTIONS.map(([k])=>k+'-'+(pick[k]||'?')).join(' ');
  const {soul,doses}=opts();document.getElementById('dosesTxt').textContent=doses;
  const depth=render(document.getElementById('hero'),pick.S,pick.H==='B'?3:9,soul,doses,6);
  const nm=(s,id)=>SECTIONS.find(x=>x[0]===s)[3].find(x=>x[0]===id)[1];
  document.getElementById('heroTxt').textContent='S-'+pick.S+' '+nm('S',pick.S)+' + H-'+pick.H+' '+nm('H',pick.H)+' · hloubka '+depth+' px';
  document.querySelectorAll('canvas[data-s]').forEach(c=>{const s=c.dataset.s,id=c.dataset.id;
    render(c,s==='S'?id:pick.S,(s==='H'?id:pick.H)==='B'?3:9,soul,s==='H'?4:doses,4)});
  document.querySelectorAll('.card').forEach(c=>c.classList.toggle('on',pick[c.dataset.s]===c.dataset.id));
}
load().then(()=>{
  const root=document.getElementById('sections');
  SECTIONS.forEach(([s,title,q,cards])=>{
    root.insertAdjacentHTML('beforeend',`<h2><span class="k">${s}</span>${title}<span class="q">${q}</span></h2><div class="row" id="row${s}"></div>`);
    const row=document.getElementById('row'+s);
    cards.forEach(([id,name,desc,plus,minus])=>{
      const d=document.createElement('div');d.className='card';d.dataset.s=s;d.dataset.id=id;
      d.innerHTML=`<div class="lbl"><b>${s}-${id}</b>${name}</div><canvas data-s="${s}" data-id="${id}"></canvas><div class="pm">${desc}<br>${plus.map(p=>`<span class="p">${p}</span>`).join('<br>')}<br>${minus.map(m=>`<span class="m">${m}</span>`).join('<br>')}</div>`;
      d.onclick=()=>{pick[s]=id;update()};row.appendChild(d)})});
  document.getElementById('soul').onchange=update;document.getElementById('doses').oninput=update;
  document.getElementById('copy').onclick=()=>navigator.clipboard.writeText(document.getElementById('pickTxt').textContent);
  update()});
</script></body></html>
'''

out = Path(__file__).resolve().parent.parent / 'Navrhy' / 'kotel-vzhled-navrh.html'
out.write_text(PAGE.replace('__TEXTURES__', json.dumps(data)), encoding='utf-8')
print(out)
