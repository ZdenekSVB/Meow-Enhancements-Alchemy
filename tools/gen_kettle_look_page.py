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
<html lang="cs"><head><meta charset="utf-8"><title>Alchemy – vzhled velkého kotle a ohniště</title>
<meta name="claude:search" content="Výběrová stránka vzhledu velkého kotle pro Minecraft mod Meow Alchemy. Tři varianty kotle a tři varianty ohniště pod ním, kreslené z vanilla textur v izometrickém pohledu, s živým náhledem kombinace. Klikem se vybírá varianta a dole vzniká kód výběru ke zkopírování.">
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
<h1>Velký kotel · vzhled kotle a ohniště</h1>
<p class="sub">Čtyři kotlíky 2×2 na čtyřech táborácích se samy přemění v jeden velký kotel nad jedním velkým ohništěm. V každém řádku vyber jednu variantu. Náhled nahoře ukazuje, jak spolu vybraný kotel a ohniště vypadají. Kód dole zkopíruj a pošli mi ho.</p>
<div class="hero"><canvas id="hero"></canvas><div class="side"><div class="now" id="heroTxt"></div>
<label><input type="checkbox" id="soul"> duší táboráky (modrý oheň, vaří 40 s místo 60 s)</label>
<label><input type="checkbox" id="full" checked> v kotli je lektvar</label>
<p class="pm">Pohled shora z rohu, jako bys stál vedle kotle. Kreslené z vanilla textur ve skutečné velikosti bloků.</p></div></div>
<div id="sections"></div>
<div class="fixed"><b>Dané z tvého zadání:</b> kotel se přemění sám, jakmile stojí 4 prázdné kotlíky 2×2 na 4 táborácích. Nezáleží na tom, co postavíš poslední. Shift + klik už nebude potřeba. Čtyři táboráky pod ním se spojí v jedno ohniště, takže je hned vidět, že jde o velký kotel.<br>
<b>Můj návrh navíc:</b> ohniště hoří, když hořely táboráky. Vědrem vody nebo lopatou ho uhasíš, křesadlem zapálíš. Když byly všechny 4 táboráky duší, hoří modře a vaří rychleji jako dosud. Rozbitím kotle zbudou 4 kotlíky. Rozbitím ohniště zbudou 4 stejné táboráky a kotel nad ním se rozpadne zpět na kotlíky. Lektvar v kotli se při rozpadu ztratí.</div>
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
// ---- kettles, standing on y = 16 ----
const KETTLE={
 // A: the vanilla cauldron model doubled, texels doubled too: reads as one big cauldron
 A(v,full){const s=2,o={scale:2},Y=16;
  const legs=[[0,0,4,2],[0,2,2,4],[12,0,16,2],[14,2,16,4],[0,14,4,16],[0,12,2,14],[12,14,16,16],[14,12,16,14]];
  legs.forEach(([a,b,c,d])=>box(v,a*s,Y,b*s,c*s,Y+3*s,d*s,{top:'c_bottom',side:'c_side'},o));
  box(v,4,Y+6,4,28,Y+8,28,{top:'c_inner',side:'c_side'},o);
  ring(v,0,Y+6,0,32,Y+16,32,4,CAUL,o);
  if(full)liquid(v,4,4,28,28,Y+14,LIQ)},
 // B: a big-bellied iron pot with a lip and two handles
 B(v,full){const Y=16,f={top:'c_top',side:'c_side',inner:'c_inner'},o={tint:'#c4c4d0'};
  [[6,6],[22,6],[6,22],[22,22]].forEach(([a,c])=>box(v,a,Y-3,c,a+4,Y,c+4,'c_side',o));
  box(v,7,Y,7,25,Y+2,25,{top:'c_bottom',side:'c_side'},o);
  box(v,4,Y+2,4,28,Y+3,28,{top:'c_inner',side:'c_side'},o);
  ring(v,4,Y+2,4,28,Y+5,28,2,f,o);
  ring(v,1,Y+5,1,31,Y+12,31,2,f,o);
  ring(v,3,Y+12,3,29,Y+14,29,2,f,o);
  ring(v,2,Y+14,2,30,Y+16,30,2,f,o);
  [[31,33],[-1,1]].forEach(([a,b])=>{box(v,a,Y+11,12,b,Y+12,13,'c_side',o);box(v,a,Y+11,19,b,Y+12,20,'c_side',o)});
  box(v,33,Y+11,12,34,Y+12,20,'c_side',o);box(v,-2,Y+11,12,-1,Y+12,20,'c_side',o);
  if(full)liquid(v,4,4,28,28,Y+13,LIQ)},
 // C: an iron basin set into a stone-brick surround
 C(v,full){const Y=16;
  [[0,0],[28,0],[0,28],[28,28]].forEach(([a,c])=>box(v,a,0,c,a+4,Y,c+4,'stone_bricks'));
  ring(v,0,Y,0,32,Y+10,32,4,{top:'stone_bricks',side:'stone_bricks',inner:'stone_bricks'});
  box(v,4,Y,4,28,Y+4,28,{top:'c_inner',side:'c_side'});
  ring(v,4,Y+4,4,28,Y+15,28,2,CAUL);
  box(v,3,Y+14,3,29,Y+15,5,'c_top');box(v,3,Y+14,27,29,Y+15,29,'c_top');box(v,3,Y+14,5,5,Y+15,27,'c_top');box(v,27,Y+14,5,29,Y+15,27,'c_top');
  if(full)liquid(v,6,6,26,26,Y+13,LIQ)},
};
// ---- hearths, y 0..16 under the kettle ----
const HEARTH={
 // A: a ring of cobblestone, crossed logs and one big flame
 A(v,soul){const lit=soul?'soul_log_lit':'log_lit',fx=soul?'soul_fire':'fire';
  ring(v,0,0,0,32,5,32,4,{top:'cobble',side:'cobble'});
  box(v,4,0,4,28,1,28,lit);
  box(v,6,1,9,26,5,14,'log');box(v,6,1,18,26,5,23,'log');
  box(v,9,5,6,14,9,26,'log');box(v,18,5,6,23,9,26,'log');
  fire(v,5,5,27,27,4,22,fx)},
 // B: a brick oven, the fire seen through the openings
 B(v,soul){const lit=soul?'soul_log_lit':'log_lit',fx=soul?'soul_fire':'fire',b='bricks';
  box(v,0,0,0,32,16,4,{side:b,top:b,south:b});box(v,0,0,4,4,16,28,{side:b,top:b,east:b});
  box(v,0,0,28,9,16,32,b);box(v,23,0,28,32,16,32,b);box(v,9,11,28,23,16,32,b);
  box(v,28,0,4,32,16,9,b);box(v,28,0,23,32,16,28,b);box(v,28,11,9,32,16,23,b);
  box(v,4,0,4,28,1,28,lit);
  box(v,8,1,10,24,5,15,'log');box(v,8,1,18,24,5,23,'log');
  fire(v,7,7,25,25,3,15,fx)},
 // C: one big campfire: the vanilla campfire model doubled
 C(v,soul){const lit=soul?'soul_log_lit':'log_lit',fx=soul?'soul_fire':'fire',o={scale:2};
  box(v,8,0,1,24,2,31,lit,o);
  box(v,2,0,0,8,6,32,'log');box(v,24,0,0,30,6,32,'log');
  box(v,0,5,3,32,11,9,'log');box(v,0,5,23,32,11,29,'log');
  fire(v,5,5,27,27,2,24,fx)},
};
function ground(v){quad(v,[-8,0,-8],[48,0,0],[0,0,48],'grass',{tint:'#79c05a'})}
function render(canvas,k,o,soul,full,K=5){
  const w=Math.round(72*K),h=Math.round(66*K),v=makeView(w,h,K,w/2,h*0.56);
  ground(v);HEARTH[o](v,soul);KETTLE[k](v,full);
  canvas.width=w;canvas.height=h;const x=canvas.getContext('2d');x.fillStyle='#9cc3f0';x.fillRect(0,0,w,h);
  const t=document.createElement('canvas');t.width=w;t.height=h;t.getContext('2d').putImageData(v.img,0,0);x.drawImage(t,0,0)}

const SECTIONS=[
 ['K','Kotel','jak vypadá nádoba',[
  ['A','Zvětšený vanilla kotlík','Přesně vanilla kotlík, jen 2× větší i s 2× většími pixely. Nohy v rozích, jedna nádrž bez přepážek.',['+ okamžitě poznáš kotlík, jen obří','+ sedí k vanilla stylu'],['− málo „čarodějnický“']],
  ['B','Baňatý litinový kotel','Tmavý hrnec s břichem, zúženým hrdlem, límcem a dvěma uchy po stranách. Stojí na čtyřech krátkých nožkách.',['+ nejvíc „alchymistický“ kotel','+ na první pohled jiný než kotlíky'],['− nejvíc vlastních tvarů']],
  ['C','Kotel zasazený do zdiva','Železná nádrž zapuštěná do věnce z kamenných cihel na čtyřech cihlových sloupcích, kraj kotle vyčnívá nad zdivo.',['+ vypadá jako postavená stavba','+ pevný, mohutný dojem'],['− kotlík je vidět jen nahoře']],
 ]],
 ['O','Ohniště','co je pod kotlem místo čtyř táboráků',[
  ['A','Kamenný kruh s vatrou','Věnec z dlažebních kamenů, uvnitř zkřížená polena a jeden velký plamen přes celé ohniště.',['+ plamen je dobře vidět','+ jasně jedno ohniště'],['− nízké, kotel „visí“ nad ním']],
  ['B','Cihlová pec','Pec z cihel, oheň svítí otvory zepředu a z boku.',['+ kotel pevně sedí na peci','+ vypadá jako dílna'],['− oheň je vidět jen otvory']],
  ['C','Jeden obří táborák','Vanilla táborák 2× větší: dvě vrstvy polen a jeden velký plamen.',['+ hned poznáš táborák','+ nejbližší tomu, co postavíš'],['− bez kamene nebo cihel']],
 ]],
];
const pick={K:'A',O:'A'};
function opts(){return{soul:document.getElementById('soul').checked,full:document.getElementById('full').checked}}
function update(){
  document.getElementById('pickTxt').textContent='Kotel '+SECTIONS.map(([k])=>k+'-'+(pick[k]||'?')).join(' ');
  const {soul,full}=opts();render(document.getElementById('hero'),pick.K,pick.O,soul,full,7);
  const nm=(s,id)=>SECTIONS.find(x=>x[0]===s)[3].find(x=>x[0]===id)[1];
  document.getElementById('heroTxt').textContent='K-'+pick.K+' '+nm('K',pick.K)+' + O-'+pick.O+' '+nm('O',pick.O);
  document.querySelectorAll('canvas[data-s]').forEach(c=>{const s=c.dataset.s,id=c.dataset.id;
    render(c,s==='K'?id:pick.K,s==='O'?id:pick.O,soul,full,4.4)});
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
  document.getElementById('soul').onchange=update;document.getElementById('full').onchange=update;
  document.getElementById('copy').onclick=()=>navigator.clipboard.writeText(document.getElementById('pickTxt').textContent);
  update()});
</script></body></html>
'''

out = Path(__file__).resolve().parent.parent / 'Navrhy' / 'kotel-vzhled-navrh.html'
out.write_text(PAGE.replace('__TEXTURES__', json.dumps(data)), encoding='utf-8')
print(out)
