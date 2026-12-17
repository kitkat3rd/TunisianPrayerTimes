'use strict';
const $ = id => document.getElementById(id);
const fmt = value => value.toLocaleString('en-GB');
const when = t => new Date(t).toLocaleString('en-GB',{day:'numeric',month:'short',hour:'2-digit',minute:'2-digit'});
const day = t => new Date(t).toLocaleDateString('en-GB',{day:'numeric',month:'short',year:'numeric'});
const imageRoot = '../work/algeria-mosques-20261212/review/';
const starter = ['DZ/way/316295947','DZ/relation/17805398','DZ/way/267210976','DZ/relation/5397416','DZ/relation/17977173','DZ/relation/14581869','DZ/relation/5833114'];
let database, stamp, activity, rows=[], results=[], chosen=null, position=-1, rendered=0, loading=false;
let filter='all', country='dz', order='match', searchTimer, origin=null;
function node(tag,classname,label) {
 const el=document.createElement(tag);
 if(classname) el.className=classname;
 if(label!=null) el.textContent=label;
 return el;
}
function setButtons(group,key){
 for(const b of $(group).querySelectorAll('button')) b.setAttribute('aria-pressed',String(b.dataset.value===key));
}
function loadScript(path,fail){
 const s=node('script');
 s.src='review-data/'+path+'.js?v='+Date.now();
 s.onload=()=>s.remove();
 s.onerror=()=>{s.remove();if(fail)fail()};
 document.head.append(s);
}
function displayWork(){
 if(!database) return;
 const subset=rows.filter(r=>!r.archive&&(country==='all'||r.country===country));
 const n=subset.filter(r=>r.geometry).length, total=subset.length;
 $('mapped').textContent=fmt(n);
 $('pins').textContent=fmt(total-n);
 $('bar').style.width=(n*100/total)+'%';
 $('bar').parentElement.title=fmt(n)+' mapped out of '+fmt(total)+' listed mosques';
 $('when').textContent='Updated '+when(stamp.at);
 $('when').title='Catalogue updated '+new Date(stamp.at).toLocaleString();
 const state=$('status'), count=$('checked');
 count.replaceChildren();
 const item=activity && country!=='tn' ? activity : null;
 const current=item?.active && Date.now()-Date.parse(item.at)<60*60*1000;
 state.classList.toggle('active',!!current);
 state.textContent=current?'Current work':item?'Last activity':country==='tn'?'Tunisia':'Algeria';
 state.title=item?when(item.at):'';
 $('activity').textContent=item?.title|| (country==='tn'?'Published mosque boundaries':'Mosques found beyond the original pins');
 if(item&&item.total!=null){
  count.append(node('b','',fmt(item.done)+' / '+fmt(item.total)),item.unit);
 }else if(country==='tn'){
  count.append(node('b','',fmt(subset.filter(r=>r.geometry).length)),'in the app');
 }else count.append(node('b','',fmt(database.dz.withoutPin)),'beyond the original pins');
}
function readCatalogue(){
 if(loading) return;
 loading=true;
 $('reload').disabled=true;
 loadScript('catalogue',()=>{
  loading=false;
  $('reload').disabled=false;
  if(!database) message('The local catalogue is unavailable. Use Refresh to try again.');
  $('when').textContent='Refresh failed';
 });
}
function refresh(){
 loadScript('activity');
 if(!database) readCatalogue(); else loadScript('version');
}
window.mosqueWork=info=>{activity=info; displayWork()};
window.mosqueVersion=v=>{if(!stamp || v.id!==stamp.id) readCatalogue()};
window.mosqueCatalogue=(version, data)=>{
 loading=false;
 $('reload').disabled=false;
 stamp=version;
 const initial=!database;
 database=data;
 rows=[];
 for(const k of ['dz','tn']){
  for(const row of data[k].rows){
   row.country=k;
   row.rank=starter.indexOf(row.id);
   if(row.rank<0) row.rank=99;
   row.time=Date.parse(row.date)||0;
   rows.push(row);
  }
 }
 if(initial) fromURL();
 else {displayWork();search(true)}
 const snapshot=stamp;
 let i=0;
 function indexPart(){
  if(snapshot!==stamp) return;
  const end=Math.min(i+540,rows.length);
  for(;i<end;i++) indexRow(rows[i]);
  if(i<rows.length) setTimeout(indexPart,5);
 }
 setTimeout(indexPart,90);
};
$('reload').onclick=refresh;
setInterval(()=>{if(!document.hidden)refresh()},15000);
document.addEventListener('visibilitychange',()=>{if(!document.hidden)refresh()});

// The same query may mix an Arabic name, a Latin place, an alias or a few
// letters of each. Keep primary-name and locality matches ahead of sound-alikes.
const digits='٠١٢٣٤٥٦٧٨٩۰۱۲۳۴۵۶۷۸۹';
function numbers(text){return text.replace(/[٠-٩۰-۹]/g,c=>digits.indexOf(c)%10)}
function normal(text){
 return numbers(text.toLowerCase().normalize('NFKD').replace(/\p{M}|ـ/gu,'')
  .replace(/[إأآٱ]/g,'ا').replace(/[ىيئ]/g,'ي').replace(/ؤ/g,'و').replace(/ة/g,'ه')
  .replace(/ڨ|گ/g,'ق').replace(/œ/g,'oe').replace(/[^\p{L}\d]+/gu,' ').trim());
}
const letters={ا:'',ب:'b',ت:'t',ث:'t',ج:'j',ح:'h',خ:'x',د:'d',ذ:'d',ر:'r',ز:'z',س:'s',ش:'c',ص:'s',ض:'d',ط:'t',ظ:'z',ع:'',غ:'g',ف:'f',ق:'k',ك:'k',ل:'l',م:'m',ن:'n',ه:'h',و:'',ي:'',ء:''};
function sounds(text){
 return text.replace(/^(?:ال|el|al)(?=.{3})/,'').replace(/(?:tch|sh|ch)/g,'c')
  .replace(/kh/g,'x').replace(/gh/g,'g').replace(/dj/g,'j').replace(/th/g,'t')
  .replace(/dh/g,'d').replace(/ph/g,'f').replace(/q/g,'k').replace(/[aeiouyw]/g,'')
  .replace(/[ء-ي]/g,c=>letters[c]??c).replace(/(.)\1+/g,'$1');
}
const generic=new Set(normal('مسجد جامع مسجـد مساجد مصلى mosquee mosque mosques masjid mesjid masdjid djamaa jamia jamaa جامع la du de des le of al el a').split(' '));
function tokenize(s){return s.split(' ').filter(x=>x&&!generic.has(x))}
function indexRow(r){
 if(r.idx) return r.idx;
 const name=normal(r.name), town=normal([r.town,r.latin,r.region].join(' '));
 const rest=normal([r.id,...r.aka].join(' '));
 const nameWords=tokenize(name);
 const words=[...new Set(tokenize(name+' '+town+' '+rest))];
 const soundsSet=new Set();
 for(const w of words) {
  const x=sounds(w);
  if(x.length>1)soundsSet.add(x);
 }
 const places=town.replaceAll(' ','');
 return r.idx={name,town,places,key:normal(r.id),joined:nameWords.join(''),words,sounds:[...soundsSet],all:' '+name+' '+town+' '+rest+' '};
}
// Bounded Damerau-Levenshtein for omitted letters and neighboring swaps.
function near(a,b,limit){
 const m=a.length,n=b.length;
 if(Math.abs(m-n)>limit || !limit) return false;
 let prev=Array.from({length:n+1},(_,i)=>i), before;
 for(let i=1;i<=m;i++){
  const now=[i];
  let best=i;
  for(let j=1;j<=n;j++){
   let x=Math.min(now[j-1]+1,prev[j]+1,prev[j-1]+(a[i-1]!==b[j-1]));
   if(i>1 && j>1 && a[i-1]===b[j-2] && a[i-2]===b[j-1]) x=Math.min(x,before[j-2]+1);
   now.push(x);
   best=Math.min(x,best);
  }
  if(best>limit) return false;
  before=prev;prev=now;
 }
 return prev[n]<=limit;
}
function scoreFor(index,terms,phrase,joined,memo){
 if(index.key===phrase) return 2000;
 let score=0;
 for(const {term,sound,allow} of terms){
  if(index.all.includes(' '+term+' ')){
   score+=index.name.split(' ').includes(term)?130:index.town.split(' ').includes(term)?116:105;
  }else if(index.all.includes(' '+term)) score+=88;
  else if(index.all.includes(term)) score+=73;
  else if(index.joined.includes(term)||index.places.includes(term)) score+=69;
  else if(sound.length>=2 && index.sounds.includes(sound)) score+=49;
  else if(sound.length>=3 && index.sounds.some(s=>s.includes(sound))) score+=37;
  else if(allow && index.words.some(w=>{
   if(Math.abs(w.length-term.length)>allow || (w.charCodeAt(0)>1500)!==(term.charCodeAt(0)>1500))return false;
   let byWord=memo.get(term);
   if(!byWord) memo.set(term,byWord=new Map());
   if(!byWord.has(w)) byWord.set(w,near(term,w,allow));
   return byWord.get(w);
  })) score+=28;
  else return -1;
 }
 if(index.name===phrase || (joined && index.joined===joined))score+=80;
 else if(index.name.includes(phrase)) score+=28;
 if(index.town===phrase || index.town.startsWith(phrase+' ')) score+=22;
 return score;
}
function coordinates(text){
 const m=numbers(text).replace(/٫/g,'.').match(/(?:^|[@?=&\s])(-?\d{1,2}(?:\.\d+)?)\s*(?:[,،;]|\s)\s*(-?\d{1,3}(?:\.\d+)?)(?:[^\d.]|$)/);
 if(!m) return null;
 const a=Number(m[1]), b=Number(m[2]);
 // Integers in a name (e.g. 1 11 1954) need to stay search terms.
 if(a>=18&&a<40&&b>=-10&&b<=14)return [b,a];
 if(b>=18&&b<40&&a>=-10&&a<=14)return [a,b];
 return null;
}
function insideRing([x,y],ring){
 let inside=false;
 for(let i=1;i<ring.length;i++){
  const [a,b]=ring[i-1],[c,d]=ring[i];
  if((b>y)!==(d>y)&&x<a+(c-a)*(y-b)/(d-b))inside=!inside;
 }
 return inside;
}
function contains(row,point){
 return polygons(row).some(([outer,...holes])=>insideRing(point,outer)&&!holes.some(h=>insideRing(point,h)));
}
function distance(point,at){
 const d=Math.PI/180;
 const h=Math.sin((point[1]-at[1])*d/2)**2+Math.cos(point[1]*d)*Math.cos(at[1]*d)*Math.sin((point[0]-at[0])*d/2)**2;
 return 12742000*Math.asin(Math.sqrt(Math.min(1,h)));
}
const collator=new Intl.Collator(['ar','fr'],{sensitivity:'base',numeric:true});
const constructionQuery=/(?:^| )(?:under construction|en construction|construction|chantier|قيد البناء|قيد الانجاز|طور الانجاز)(?= |$)/u;
function search(preserve=false,wanted=null){
 if(!database) return;
 const raw=$('query').value.trim(), query=normal(raw);
 const constructionOnly=constructionQuery.test(query);
 const q=constructionOnly?query.replace(constructionQuery,'').trim():query;
 $('clear').hidden=!raw;
 const words=tokenize(q).filter(s=>!['ben','bin','ibn','ابن','بن'].includes(s));
 if(!words.length && q && !generic.has(q)) words.push(...q.split(' '));
 const terms=words.slice(0,14).map(term=>({term,sound:sounds(term),allow:term.length>=7?2:term.length>=4?1:0}));
 const memo=new Map(), joined=words.join('');
 origin=coordinates(raw);
 results=[];
 for(const row of rows){
  if(country!=='all' && row.country!==country)continue;
  if(constructionOnly&&!row.buildingWork)continue;
  if(filter==='archive'?!row.archive:row.archive)continue;
  if((filter==='pins'&&row.geometry)||(filter==='mapped'&&!row.geometry))continue;
  row.distance=origin?distance(origin,row.at):null;
  row.inside=!!origin&&row.distance<1500&&contains(row,origin);
  row.score=terms.length&&!origin ? scoreFor(indexRow(row),terms,q,joined,memo) : 0;
  if(row.score>=0)results.push(row);
 }
 // A short place such as Ater also sounds like unrelated names. Use weak
 // phonetic matches as a fallback when a literal search finds little.
 if(!origin && terms.length===1 && terms[0].sound.length<3 && results.filter(r=>r.score>=88).length>=8){
  results=results.filter(r=>r.score>=69);
 }
 const tie=(a,b)=>a.rank-b.rank || !!b.geometry-!!a.geometry || b.time-a.time || a.id.localeCompare(b.id);
 if(order==='area')for(const r of results)area(r);
 results.sort((a,b)=>{
  if(order==='latest')return b.time-a.time||tie(a,b);
  if(order==='area')return b.area-a.area||tie(a,b);
  if(order==='name'||order==='town')return collator.compare(a[order],b[order])||tie(a,b);
  return origin?b.inside-a.inside||a.distance-b.distance:b.score-a.score||tie(a,b);
 });
 $('sortkey').textContent=origin&&order==='match'?'Nearest':$('sortby').selectedOptions[0].textContent;
 $('count').textContent=fmt(results.length)+(results.length===1?' mosque':' mosques');
 let index=results.findIndex(r=>r.id===(wanted||(preserve&&chosen?.id)));
 if(index<0)index=0;
 const oldScroll=preserve?$('results').scrollTop:0;
 $('results').replaceChildren();rendered=0;
 drawList(Math.max(index+1,36));
 if(!results.length){
  const empty=node('div','empty','No matching mosques');
  const reset=node('button','more','Clear filters');
  reset.onclick=()=>{$('query').value='';filter='all';country='all';apply()};
  empty.append(reset);
  $('results').append(empty);
 }
 const changed=results[index]?.id!==chosen?.id;
 select(index,!preserve || changed);
 if(preserve&&!changed) $('results').scrollTop=oldScroll;
}
function apply(wanted=null){
 if(country==='dz'&&filter==='archive')filter='all';
 $('filter').querySelector('[data-value=archive]').hidden=country==='dz';
 setButtons('countries',country);
 setButtons('filter',filter);
 $('sortby').value=order;
 displayWork();search(false,wanted);
}
for(const group of ['filter','countries']){
 $(group).onclick=e=>{
  const button=e.target.closest('button');
  if(!button)return;
  if(group==='filter') filter=button.dataset.value;
  else country=button.dataset.value;
  apply();
 };
}
$('sortby').onchange=()=>{order=$('sortby').value;search()};
$('query').oninput=()=>{clearTimeout(searchTimer);searchTimer=setTimeout(()=>search(),125)};
$('clear').onclick=()=>{$('query').value='';search();$('query').focus()};
function fromURL(){
 const fragment=location.hash.slice(1);
 const p=new URLSearchParams(fragment);
 let id=p.get('id')||decodeURIComponent(fragment.split('&')[0]);
 const record=rows.find(r=>r.id===id);
 country=['tn','dz','all'].includes(p.get('country'))?p.get('country'):(record?.country||'dz');
 filter=record?.archive?'archive':(['pins','mapped','archive'].includes(p.get('show'))?p.get('show'):'all');
 order=['name','town','latest','area'].includes(p.get('sort'))?p.get('sort'):'match';
 $('query').value=p.get('q')||'';
 apply(id);
}
function remember(){
 const p=new URLSearchParams();
 if(chosen)p.set('id',chosen.id);
 if(country!=='dz')p.set('country',country);
 if(filter!=='all')p.set('show',filter);
 if(order!=='match')p.set('sort',order);
 if($('query').value)p.set('q',$('query').value);
 history.replaceState(null,'','#'+p.toString());
}
window.addEventListener('hashchange',()=>{if(database)fromURL()});

function world([lon,lat],n){
 return [(lon+180)/360*n,(1-Math.asinh(Math.tan(lat*Math.PI/180))/Math.PI)*n/2];
}
function metres(lat,n){return Math.cos(lat*Math.PI/180)*40075016.686/n}
function polygons(r){
 const g=r.geometry;
 if(!g)return [];
 return g.type==='MultiPolygon'?g.coordinates:[g.coordinates];
}
function area(r){
 if(r.area!=null)return r.area;
 const n=2**27, unit=metres(r.at[1],n);
 const eccentricity2=0.0066943799901413165;
 const correction=(1-eccentricity2)/(1-eccentricity2*Math.sin(r.at[1]*Math.PI/180)**2)**2;
 let sum=0;
 for(const poly of polygons(r)){
  for(let i=0;i<poly.length;i++){
   const ring=poly[i].map(p=>world(p,n));
   const [x0,y0]=ring[0];
   let twice=0;
   for(let j=1;j+1<ring.length;j++){
    const [x1,y1]=ring[j],[x2,y2]=ring[j+1];
    twice+=(x1-x0)*(y2-y0)-(y1-y0)*(x2-x0);
   }
   sum+=(i?-1:1)*Math.abs(twice)/2;
  }
 }
 return r.area=Math.round(sum*unit*unit*correction);
}
function shape(r){
 if(r.shape)return r.shape;
 const n=256*2**(r.view?.[1]??19), unit=metres(r.at[1],n);
 let l=Infinity,t=Infinity,h=-Infinity,b=-Infinity;
 const rings=polygons(r).map(poly=>poly.map(ring=>ring.map(point=>{
  const [x,y]=world(point,n);
  l=Math.min(l,x);t=Math.min(t,y);h=Math.max(h,x);b=Math.max(b,y);
  return [x,y];
 })));
 const [cx,cy]=rings.length?[(l+h)/2,(t+b)/2]:world(r.at,n);
 return r.shape={n,cx,cy,unit,polys:rings,w:rings.length?h-l:110/unit,h:rings.length?b-t:90/unit};
}
function thumbnail(row){
 const el=node('span','thumb'+(row.geometry?'':' pin'));
 el.setAttribute('aria-hidden','true');
 if(!row.geometry){
  el.innerHTML='<svg><use href="#pin"/></svg>';
  return el;
 }
 const g=shape(row), s=27/Math.max(1,g.w,g.h);
 const ns='http://www.w3.org/2000/svg';
 const svg=document.createElementNS(ns,'svg');
 svg.setAttribute('viewBox','0 0 32 32');
 for(const poly of g.polys){
  const path=document.createElementNS(ns,'path');
  const d=poly.map(ring=>'M'+ring.map(([x,y])=>[(16+(x-g.cx)*s).toFixed(2),(16+(y-g.cy)*s).toFixed(2)].join(',')).join('L')+'Z').join('');
  path.setAttribute('d',d);path.setAttribute('fill','currentColor');
  path.setAttribute('fill-rule','evenodd');path.setAttribute('fill-opacity','.18');
  path.setAttribute('stroke-width','1.4');svg.append(path);
 }
 el.append(svg);
 return el;
}
function locationNames(row){
 const english=row.country==='dz'?row.latin:row.town;
 const arabic=row.country==='dz'?row.town:row.latin;
 const places=english.split(/,\s*/).filter(s=>s&&!/\b(province|wilaya)\b/i.test(s));
 const plain=[...new Map(places.map(s=>[normal(s).replace(/^algiers$/,'alger'),s])).values()].join(', ');
 return [...new Set([plain,arabic].filter(Boolean))];
}
function drawList(count){
 const list=$('results');
 list.querySelector('.more')?.remove();
 const frag=document.createDocumentFragment();
 while(rendered<Math.min(count,results.length)){
  const i=rendered++,r=results[i], button=node('button','result');
  button.dataset.index=i;
  const text=node('span','result-text');
  const name=node('bdi','',r.name);
  const localities=locationNames(r);
  const arabic=/[\u0600-\u06ff]/.test($('query').value);
  const where=localities[arabic?localities.length-1:0];
  const place=node('bdi','sub',where+(country==='all'?(r.country==='dz'?' · Algeria':' · Tunisia'):''));
  text.append(name,place);
  button.title=[r.name,...localities,r.id].join(' · ');
  button.setAttribute('aria-label',r.name+', '+localities.join(', ')+', '+(r.archive?'archive':r.geometry?'mapped':'pin only'));
  button.append(thumbnail(r),text);
  if(origin)button.append(node('small','',r.inside?'Inside':r.distance>=1000?(r.distance/1000).toFixed(1)+' km':Math.round(r.distance)+' m'));
  button.onclick=()=>select(i,true);
  frag.append(button);
 }
 if(rendered<results.length){
  const more=node('button','more','Show more');
  more.onclick=()=>drawList(rendered+60);
  frag.append(more);
 }
 list.append(frag);
}
$('results').addEventListener('scroll',()=>{
 const list=$('results');
 if(rendered<results.length && list.scrollTop+list.clientHeight>list.scrollHeight-100)drawList(rendered+42);
},{passive:true});
function select(i,scroll){
 const prev=chosen;
 chosen=results[i]||null;
 position=chosen?i:-1;
 if(i>=rendered)drawList(i+30);
 const list=$('results');
 list.querySelector('[aria-current=true]')?.removeAttribute('aria-current');
 const active=list.querySelector('[data-index="'+i+'"]');
 active?.setAttribute('aria-current','true');
 if(scroll&&active){
  const a=active.getBoundingClientRect(), l=list.getBoundingClientRect();
  if(i===0)list.scrollTop=0;
  else if(a.top<l.top||a.bottom>l.bottom)list.scrollTop+=a.top-l.top-(l.height-a.height)/2;
 }
 remember();
 for(const k of ['tools','selection','details'])$(k).hidden=!chosen;
 $('prev').disabled=i<=0;$('nextrow').disabled=i>=results.length-1;
 if(!chosen){
  frame=null;
  $('canvas').hidden=true;
  $('scale').textContent=$('credit').textContent='';
  message('No matching mosque');
  return;
 }
 $('canvas').hidden=false;
 $('name').textContent=chosen.name;
 document.title=chosen.name+' · Mosque atlas';
 $('place').replaceChildren(...locationNames(chosen).map(t=>node('bdi','',t)));
 const [lon,lat]=chosen.at;
 $('open').href='https://www.google.com/maps/@'+lat+','+lon+',19z/data=!3m1!1e3';
 $('open').title=lat.toFixed(6)+', '+lon.toFixed(6);
 $('size').classList.toggle('pin',!chosen.geometry);
 $('size').textContent=chosen.geometry?(chosen.archive?'Archived · ':'')+fmt(area(chosen))+' m²':'Pin only';
 $('size').title=chosen.geometry?'Approximate mapped area':'No automatic silencing here';
 const date=chosen.geometry&&chosen.time?'Traced '+day(chosen.time):'';
 $('date').classList.toggle('building-work',!!(chosen.buildingWork||chosen.cleared));
 $('date').textContent=chosen.cleared?'Site cleared in imagery':chosen.buildingWork?'Construction visible in imagery':date;
 $('date').title=chosen.buildingWork?date+' · '+chosen.id:chosen.id;
 $('toggle').hidden=!chosen.geometry;
 if(prev?.id===chosen.id&&frame&&prev.offset===chosen.offset&&prev.cleared===chosen.cleared&&JSON.stringify(prev.view)===JSON.stringify(chosen.view)&&
    JSON.stringify(prev.alternate)===JSON.stringify(chosen.alternate)&&JSON.stringify(prev.geometry)===JSON.stringify(chosen.geometry)){
  render();return;
 }
 loadMap(chosen);
}
function step(n){
 if(!chosen||position+n<0||position+n>=results.length)return;
 const focus=document.activeElement?.classList.contains('result');
 select(position+n,true);
 if(focus)$('results').querySelector('[aria-current=true]')?.focus({preventScroll:true});
}
$('prev').onclick=()=>step(-1);
$('nextrow').onclick=()=>step(1);
document.addEventListener('keydown',e=>{
 if(e.ctrlKey||e.altKey||e.metaKey||e.isComposing||e.target.tagName==='SELECT'||document.querySelector('dialog[open]'))return;
 if(e.key==='/'&&e.target!==$('query')){e.preventDefault();$('query').focus();return}
 if(e.target===$('query')&&e.key==='Escape'){$('clear').click();return}
 if(e.key==='ArrowDown'||e.key==='ArrowUp'){
  e.preventDefault();step(e.key==='ArrowUp'?-1:1);
 }
 if(e.target===$('query'))return;
 if(e.key==='ArrowLeft'||e.key==='ArrowRight')step(e.key==='ArrowLeft'?-1:1);
 if(e.key==='+'||e.key==='=')zoom(1.25);
 if(e.key==='-')zoom(.8);
 if(e.key==='0')fit();
 if(e.key==='b')$('toggle').click();
});

// Keep the native, north-up Web Mercator registration. The background and
// every ring are drawn using the same camera and pixel origin at every zoom.
const canvas=$('canvas'), ctx=canvas.getContext('2d',{alpha:false});
let frame=null, pendingDraw=false;
function message(text){
 $('message').textContent=text;
 $('message').hidden=!text;
}
function provider(view){
 if(view[0]==='e'&&view[6])return 'Esri Wayback';
 if(view[0]==='b')return 'Bing aerial';
 return view[0]==='n'?view[7]:view[0]==='e'?'Esri World Imagery':'Google satellite';
}
function loadMap(row,alternate=false,previous=null){
 const g=shape(row), view=alternate?row.alternate:row.view;
 const {boundary=true,panX=0,panY=0,factor=1}=previous||{};
 const f=frame={g,row,alternate,images:[],boundary,panX,panY,factor,source:'',ready:!view};
 $('toggle').setAttribute('aria-pressed',String(boundary));
 canvas.setAttribute('aria-label',row.name+(row.geometry?' · mosque boundary':' · untraced pin'));
 message('');
 $('credit').textContent='';
 $('credit').disabled=!row.alternate;
 const offset=alternate&&row.offset;
 const note=offset?'The two images are offset here. ':'';
 const viewName=other=>provider(other?row.alternate:row.view)+(row.cleared&&other?' · Former building':'');
 $('credit').title=row.alternate?note+'Switch to '+viewName(!alternate):'';
 if(row.alternate)$('credit').setAttribute('aria-label',viewName(alternate)+'. '+$('credit').title);
 else $('credit').removeAttribute('aria-label');
 if(view){
  const [type,z,x0,y0,w,h,file]=view;
  const native=type==='n', esri=type==='e';
  const tiles=type==='b'?'tiles/bing/':esri?(file?'tiles/wayback/'+file+'/':'tiles/'):'gtiles/';
  f.source=viewName(alternate)+(offset?' · Image offset':'');
  // Both sources use the same Mercator grid but may be recorded at
  // different zoom levels. Keep the polygon, camera and cursor fixed.
  const ratio=g.n/(256*2**z);
  const files=[];
  if(native)files.push([file,x0,y0,w,h]);
  else for(let y=Math.floor(y0/256);y<=Math.floor((y0+h-1)/256);y++){
   for(let x=Math.floor(x0/256);x<=Math.floor((x0+w-1)/256);x++){
    files.push([tiles+z+'-'+x+'-'+y+'.jpg',x*256,y*256,256,256]);
   }
  }
  let remaining=files.length;
  for(const [path,x,y,width,height] of files){
   const img=new Image();
   const done=()=>{
    if(frame!==f)return;
    if(--remaining===0){f.ready=true;render()}
   };
   img.onload=()=>{f.images.push({img,x:x*ratio,y:y*ratio,width:width*ratio,height:height*ratio});done()};
   img.onerror=done;
   img.src=imageRoot+path;
  }
 }
 render();
}
$('credit').onclick=()=>{
 if(chosen?.alternate&&frame)loadMap(chosen,!frame.alternate,frame);
};
function fit(){
 if(!frame)return;
 frame.panX=frame.panY=0;frame.factor=1;render();
}
function render(){
 if(pendingDraw)return;
 pendingDraw=true;
 requestAnimationFrame(()=>{pendingDraw=false;paint()});
}
function paint(){
 const f=frame;
 if(!f)return;
 const w=canvas.clientWidth,h=canvas.clientHeight,ratio=Math.min(3,window.devicePixelRatio||1);
 if(w<1||h<1)return;
 if(canvas.width!==Math.round(w*ratio)||canvas.height!==Math.round(h*ratio)){
  canvas.width=Math.round(w*ratio);canvas.height=Math.round(h*ratio);
 }
 ctx.setTransform(ratio,0,0,ratio,0,0);
 const {g,images}=f;
 let fitScale=Math.min(w*.8/Math.max(g.w,1),h*.79/Math.max(g.h,1));
 if(w<540)fitScale=Math.min(w*.79/Math.max(g.w,1),h*.69/Math.max(g.h,1));
 const scale=f.scale=fitScale*f.factor;
 const dx=w/2+f.panX,dy=h/2+f.panY;
 const px=x=>dx+(x-g.cx)*scale,py=y=>dy+(y-g.cy)*scale;
 const visible=images.length&&f.ready;
 ctx.fillStyle=visible?'#233631':'#eaf0ec';
 ctx.fillRect(0,0,w,h);
 if(visible){
  ctx.imageSmoothingEnabled=true;
  ctx.imageSmoothingQuality='high';
  for(const {img,x,y,width,height} of images){
   const left=px(x),top=py(y);
   const sx=Math.round(left*ratio)/ratio,sy=Math.round(top*ratio)/ratio;
   ctx.drawImage(img,sx,sy,Math.round((left+width*scale)*ratio)/ratio-sx,Math.round((top+height*scale)*ratio)/ratio-sy);
  }
  $('credit').textContent=f.source;
 }else{
  ctx.strokeStyle='#d9e3dd';ctx.lineWidth=1;
  ctx.beginPath();
  const spacing=40;
  for(let i=dx%spacing;i<w;i+=spacing){ctx.moveTo(i,0);ctx.lineTo(i,h)}
  for(let i=dy%spacing;i<h;i+=spacing){ctx.moveTo(0,i);ctx.lineTo(w,i)}
  ctx.stroke();
  $('credit').textContent=f.ready?(g.polys.length?'Boundary only':'Location only'):'Loading imagery…';
 }
 ctx.lineJoin='round';ctx.lineCap='round';
 if(f.boundary&&g.polys.length){
  for(const poly of g.polys){
   ctx.beginPath();
   for(const ring of poly){
    ring.forEach(([x,y],i)=>{if(!i)ctx.moveTo(px(x),py(y));else ctx.lineTo(px(x),py(y))});
    ctx.closePath();
   }
   ctx.fillStyle=visible?'#00ffda12':'#138b7138';
   ctx.fill('evenodd');
   ctx.strokeStyle=visible?'#002d36af':'#ffffff';
   ctx.lineWidth=w<520?3.5:4.7;ctx.stroke();
   ctx.strokeStyle=visible?'#40ffeb':'#007463';
   ctx.lineWidth=w<520?1.9:2.6;ctx.stroke();
  }
 }else if(!g.polys.length){
  ctx.beginPath();ctx.arc(dx,dy,13,0,2*Math.PI);
  ctx.fillStyle='#bd7521';ctx.fill();ctx.strokeStyle='#fff';ctx.lineWidth=4;ctx.stroke();
  ctx.fillStyle='#fff';ctx.beginPath();ctx.arc(dx,dy,4,0,2*Math.PI);ctx.fill();
 }
 if(origin&&f.boundary&&g.polys.length){
  const [x,y]=world(origin,g.n);
  ctx.beginPath();ctx.arc(px(x),py(y),5,0,2*Math.PI);
  ctx.fillStyle='#ff5a37';ctx.fill();ctx.strokeStyle='#fff';ctx.lineWidth=2;ctx.stroke();
 }
 const max=(w<480?68:98)*g.unit/scale;
 const unit=10**Math.floor(Math.log10(max));
 const length=[5,2,1].find(i=>unit*i<=max)*unit;
 $('scale').style.setProperty('--m',(length*scale/g.unit)+'px');
 $('scale').textContent=Number(length.toPrecision(3))+' m';
}
function zoom(by,x=canvas.clientWidth/2,y=canvas.clientHeight/2){
 const f=frame;
 if(!f)return;
 const factor=Math.min(15,Math.max(.35,f.factor*by)),mult=factor/f.factor;
 f.panX=f.panX*mult+(x-canvas.clientWidth/2)*(1-mult);
 f.panY=f.panY*mult+(y-canvas.clientHeight/2)*(1-mult);
 f.factor=factor;render();
}
const pointers=new Map();
canvas.addEventListener('pointerdown',e=>{
 if(!frame||e.button!==0)return;
 pointers.set(e.pointerId,[e.clientX,e.clientY]);canvas.setPointerCapture(e.pointerId);
});
canvas.addEventListener('pointermove',e=>{
 const old=pointers.get(e.pointerId);
 if(!old||!frame)return;
 const x=e.clientX,y=e.clientY;
 if(pointers.size===1){frame.panX+=x-old[0];frame.panY+=y-old[1]}
 else{
  const [u,v]=[...pointers.values()].find(p=>p!==old);
  const bounds=canvas.getBoundingClientRect();
  zoom(Math.hypot(x-u,y-v)/Math.max(1,Math.hypot(old[0]-u,old[1]-v)),(x+u)/2-bounds.left,(y+v)/2-bounds.top);
 }
 pointers.set(e.pointerId,[x,y]);render();
});
for(const event of ['pointerup','pointercancel','lostpointercapture'])canvas.addEventListener(event,e=>pointers.delete(e.pointerId));
canvas.onwheel=e=>{
 e.preventDefault();zoom(Math.exp(-Math.max(-240,Math.min(e.deltaY,240))*.002),e.offsetX,e.offsetY);
};
canvas.ondblclick=fit;
$('toggle').onclick=()=>{
 if(!frame)return;
 frame.boundary=!frame.boundary;
 $('toggle').setAttribute('aria-pressed',String(frame.boundary));render();
};
$('plusbtn').onclick=()=>zoom(1.3);
$('minusbtn').onclick=()=>zoom(1/1.3);
$('center').onclick=fit;
$('expand').onclick=async()=>{
 if(document.fullscreenElement) await document.exitFullscreen();
 else await $('map').requestFullscreen();
};
$('expand').hidden=!document.fullscreenEnabled;
document.addEventListener('fullscreenchange',()=>{
 $('expand').title=document.fullscreenElement?'Exit full screen':'Expand map';
 $('expand').setAttribute('aria-label',$('expand').title);
 fit();
});
new ResizeObserver(render).observe(canvas);
refresh();
