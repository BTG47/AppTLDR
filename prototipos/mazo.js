// Todo (neu) es la mesa con los tres mazos; cada mazo abre su propio mundo.
// Parámetros: n=neu|ai|dev|sec, g=guardar|eliminar|despues (gesto congelado), foto=0 (sin imagen), vacio=1, quieto=1 (sin animación)
const q=new URLSearchParams(location.search),quieto=!!q.get('quieto')||matchMedia('(prefers-reduced-motion:reduce)').matches;
const $=(s,r=document)=>r.querySelector(s),lim=(v,a,b)=>Math.max(a,Math.min(b,v));
const NL={neu:'Todo',ai:'AI',dev:'Dev',sec:'InfoSec'},orden=Object.keys(NL);
// Atmósfera: h1/h2 horizonte, luz del borde, m1/m2 adornos
const TEMAS={
 ai:{cinta:['#1F35FF','#fff','AI'],h1:'#1322A6',h2:'#060A38',luz:'#59C8FF',m1:'#1A33D6',m2:'#2A62EE',adorno:agua},
 dev:{cinta:['#FFD21F','#0A0A0A','Dev'],h1:'#0E4652',h2:'#03141A',luz:'#CFF5C4',m1:'#FFD21F',m2:'#B8860B',adorno:noche},
 sec:{cinta:['#E80626','#fff','InfoSec'],h1:'#6E0314',h2:'#1A0207',luz:'#FF4A5E',m1:'#E80626',m2:'#8E0A1D',adorno:malla},
 neu:{cinta:['#E9E9ED','#0A0A0A','TLDR'],h1:'#363842',h2:'#0B0C0F',luz:'#F1F1F4',m1:'#565967',m2:'#565967',adorno:arcos}};
const I={basura:'<path d="M4 6h16M9 6V3h6v3M6 6l1 15h10l1-15"/>',guardar:'<path d="M6 3h12v18l-6-5-6 5z"/>',luego:'<path d="M12 20V5M5 12l7-7 7 7"/>',regresa:'<path d="M9 5L4 10l5 5M4 10h11v9"/>',
 abrir:'<path d="M7 17L18 6M9 6h9v9"/>',lista:'<path d="M4 6h16M4 12h16M4 18h16"/>',config:'<path d="M4 7h9M19 7h1M4 17h1M11 17h9"/><path d="M13 4h6v6h-6zM5 14h6v6H5z"/>',inicio:'<path d="M4 11l8-7 8 7v9H4z"/>',luna:'<path d="M19 15A8.5 8.5 0 0 1 9 5a8.5 8.5 0 1 0 10 10z"/>'};
const ic=(k,s=22)=>`<svg class="ic" width="${s}" height="${s}" viewBox="0 0 24 24" aria-hidden="true">${I[k]}</svg>`;

let n=TEMAS[q.get('n')]?q.get('n'):'neu',cola=[...NOTICIAS],ultima=null,reloj,fin=false;
const quedan={ai:16,dev:16,sec:15},total=()=>n==='neu'?quedan.ai+quedan.dev+quedan.sec:quedan[n];
const visibles=()=>cola.filter(d=>n==='neu'||d.nl===n);

document.body.innerHTML=`<main class="${quieto?'quieto':''}"><canvas aria-hidden="true"></canvas>
<p class="oculto" aria-live="polite"></p>
<div class="mazos" hidden><header><h1>¿Por dónde empiezas?</h1><button class="i" aria-label="Ver como lista">${ic('lista')}</button><button class="i" aria-label="Config">${ic('config')}</button></header>${['ai','dev','sec'].map(k=>`<button class="mazo t-${k}" data-m="${k}"><i class="hoja"></i><i class="hoja"></i><span class="cara"><canvas width="688" height="300"></canvas><b>${NL[k]}</b><em></em></span></button>`).join('')}</div>
<div class="relevo" aria-hidden="true" hidden><b></b><em></em></div><div class="tablero vuelo"></div><div class="tablero mano"></div>
<div class="fin" hidden><h1></h1><p></p>${ic('luna',54)}</div>
<div class="cu guardar"><i></i><div>${ic('guardar',40)}<b>Guardar</b></div></div><div class="cu eliminar"><i></i><div>${ic('basura',40)}<b>Eliminar</b></div></div><div class="arriba"><span>${ic('luego',20)}Después</span></div>
<div class="linea"><p><strong></strong>por ver</p><div class="hueco"></div><button class="lu">${ic('luego',15)}Después</button></div>
<footer><button class="on ini">${ic('inicio',20)}Inicio</button><button class="gdo">${ic('guardar',20)}Guardado</button></footer></main>`;
const main=$('main'),tab=$('.mano'),lienzo=$('main>canvas'),lz=lienzo.getContext('2d');let c=lz;
const minis=[...document.querySelectorAll('.mazo')].map(e=>{const x=$('canvas',e).getContext('2d');x.scale(2,2);x.translate(0,-640);return [e.dataset.m,x]});

/* ---------- Tarjetas ---------- */
function crea(d){const e=document.createElement('div');e.className=`carta t-${d.nl}`;
 const sin=`<div class="img sin"><b aria-hidden="true">${d.sec.split(' & ')[0]}</b></div>`;
 e.innerHTML=`<div class="eco"></div><article>${q.get('foto')==='0'||!d.img?sin:`<div class="img"><img src="${d.img}" alt="" draggable="false"></div>`}
 <div class="txt"><p class="sec">${d.sec}<em>${d.et}</em></p><h2 class="${d.t.length>58?'largo':''}">${d.t}</h2><p class="r">${d.r}</p><button class="mas" hidden>Leer más</button></div>
 <div class="pie"><button class="a el">${ic('basura',20)}<small>← Eliminar</small></button><button class="ab">Abrir artículo ${ic('abrir',18)}</button><button class="a gu">${ic('guardar',20)}<small>Guardar →</small></button></div><div class="velo"></div></article>`;
 const im=$('img',e);if(im)im.onerror=()=>im.parentNode.outerHTML=sin;
 const k={e,d,x:0,y:0,vx:0,vy:0,g:0,vg:0};
 $('.el',e).onclick=()=>decide(k,'eliminar');$('.gu',e).onclick=()=>decide(k,'guardar');$('.mas',e).onclick=ev=>{ev.stopPropagation();abre(k)};
 arrastre(k);return k}
function ajusta(k){const r=$('.r',k.e),m=$('.mas',k.e);if(k.e.classList.contains('abierta'))return;
 r.style.webkitLineClamp='unset';m.hidden=true;
 const alto=$('.pie',k.e).offsetTop-$('.txt',k.e).offsetTop-r.offsetTop+$('.txt',k.e).offsetTop-6,lin=23.25;
 if(r.scrollHeight>alto){m.hidden=false;r.style.webkitLineClamp=Math.max(1,Math.floor((alto-36)/lin))}}
function abre(k){const a=k.e.classList.toggle('abierta'),m=$('.mas',k.e);k.e.style.touchAction=a?'pan-y':'none';m.textContent=a?'Leer menos':'Leer más';
 if(a)$('.r',k.e).style.webkitLineClamp='unset';else{$('.txt',k.e).scrollTop=0;setTimeout(()=>ajusta(k),quieto?0:350)}}
let frente,detras,salientes=[];
function pon(k,abajo){abajo?tab.prepend(k.e):tab.append(k.e);ajusta(k);return k}
function llena(){const v=visibles();frente=pon(crea(v[0]),true);frente.g=1;detras=pon(crea(v[1]),true)}
function promueve(){frente=detras;frente.vg=2;detras=pon(crea(visibles()[1]),true)}
const lejos={guardar:[1,0],eliminar:[-1,0],despues:[0,-1],baja:[0,1]};
function lanza(k,dir){k.dir=lejos[dir];k.e.style.pointerEvents='none';k.vx=k.dir[0]?k.dir[0]*Math.max(900,Math.abs(k.vx)):0;k.vy=k.dir[1]?k.dir[1]*Math.max(1300,Math.abs(k.vy)):k.vy*.3;salientes.push(k)}
function decide(k,que){if(k!==frente||fin)return;
 cola=cola.filter(d=>d!==k.d);cola.push(k.d);lanza(k,que);empuja(que);navigator.vibrate?.(12);
 if(que!=='despues'){quedan[k.d.nl]--;ultima={d:k.d,que};avisa()}else{ultima=null;avisa()}
 if(que==='guardar'){const g=$('.gdo');g.classList.remove('late');void g.offsetWidth;g.classList.add('late')}
 if(total()<=0){frente=null;const s=['ai','dev','sec'].find(k=>quedan[k]>0);if(s){$('.vuelo').append(k.e);return cambia(s,{x:que==='guardar'?W:que==='eliminar'?0:W/2,y:420,relevo:true})}return termina()}
 promueve();cuenta()}
function deshace(){if(!ultima)return;const {d,que}=ultima;ultima=null;avisa();quedan[d.nl]++;cola=[d,...cola.filter(o=>o!==d)];
 if(n!=='neu'&&n!==d.nl){cambia(d.nl);return}
 if(fin){fin=false;$('.fin').hidden=true;$('.linea').classList.remove('solo');monta();return}
 detras.e.remove();detras=frente;detras.vg=0;tab.prepend(detras.e);frente=pon(crea(d));frente.g=1;frente.x=lejos[que][0]*420;cuenta()}
function avisa(){clearTimeout(reloj);const h=$('.hueco');h.innerHTML='';if(!ultima)return;
 h.innerHTML=`<button class="des" aria-label="Deshacer ${ultima.que}">${ic('regresa',17)}Deshacer</button>`;$('.des').onclick=deshace;reloj=setTimeout(()=>{ultima=null;avisa()},5000)}
function cuenta(){const s=$('.linea strong');if(s.textContent===''+total())return;s.textContent=total();s.classList.remove('salta');void s.offsetWidth;s.classList.add('salta')}
function termina(){const otras=quedan.ai+quedan.dev+quedan.sec;fin=true;$('.fin h1').textContent=otras?`Terminaste ${NL[n]}`:'Terminaste por hoy';
 $('.fin p').textContent=otras?`Te quedan ${otras} noticias en los otros mazos.`:'Las noticias de mañana llegan entre las 6:30 y las 9:00.';mesa(false);if(frente&&!salientes.includes(frente))frente.e.remove();frente=null;detras?.e.remove();detras=null;$('.fin').hidden=false;$('.linea').classList.add('solo')}
function monta(){[frente,detras].forEach(k=>k?.e.remove());frente=detras=null;const m=n==='neu';mesa(m);if(!m)llena();cuenta()}
let tm;function mesa(si,elegido){const m=$('.mazos');clearTimeout(tm);$('.lu').hidden=si||fin;m.classList.toggle('sale',!si);
 document.querySelectorAll('.mazo').forEach(b=>{const k=b.dataset.m;b.classList.toggle('elegido',k===elegido);b.classList.toggle('listo',!quedan[k]);$('em',b).textContent=quedan[k]||'Listo';b.setAttribute('aria-label',`${NL[k]}, ${quedan[k]} por ver`)});
 if(si)m.hidden=false;else if(quieto||m.hidden)m.hidden=true;else tm=setTimeout(()=>m.hidden=true,260)}

/* ---------- Newsletter activo ---------- */
function tema(){main.classList.remove(...orden.map(k=>'t-'+k));main.classList.add('t-'+n);$('.oculto').textContent=n==='neu'?'Todo':NL[n]}
// o: de dónde sale el círculo. o.mazo: se abrió desde la mesa. o.relevo: se acabó el mazo anterior
function cambia(a,o={}){if(a===n)return;const s=Math.sign(orden.indexOf(a)-orden.indexOf(n));n=a;tema();salta();
 capas.push({t:a,p:quieto?1:0,x:o.x??W/2,y:o.y??690});
 fin=false;$('.fin').hidden=true;$('.linea').classList.remove('solo');
 if(frente&&!quieto){frente.vx=0;$('.vuelo').append(...[detras,frente].filter(Boolean).map(k=>k.e));
  if(a==='neu'){if(detras)lanza(detras,'baja');lanza(frente,'baja');detras=null}else{detras?.e.remove();detras=null;lanza(frente,s>0?'eliminar':'guardar')}frente=null}
 if(total()<=0){[frente,detras].forEach(k=>k?.e.remove());frente=detras=null;return termina()}
 monta();if(a==='neu')return;
 if(o.mazo!==undefined){mesa(false,a);if(!quieto){frente.y=o.mazo;frente.g=0;frente.e.classList.add('entra')}}
 else if(quieto)return;
 else if(o.relevo)releva();
 else{frente.x=s*90;frente.g=.4;frente.e.classList.add('entra')}}
// Relevo entre mazos: el nombre cruza en grande y las cartas se reparten desde abajo. Un toque lo salta
let finRelevo;
function releva(){const e=$('.relevo');$('b',e).textContent=NL[n];$('em',e).textContent=`${quedan[n]} por ver`;e.hidden=false;main.classList.add('relevando');finRelevo=setTimeout(salta,1350)}
function salta(){clearTimeout(finRelevo);$('.relevo').hidden=true;main.classList.remove('relevando')}
main.addEventListener('pointerdown',salta);

/* ---------- Gesto: 1 a 1 con el dedo, con inercia, y se puede atrapar a medio camino ---------- */
const PUNTO=110;let toca=null;
function arrastre(k){const e=k.e;
 e.onpointerdown=v=>{if(k!==frente||v.target.closest('button'))return;e.classList.remove('entra');toca={k,x0:v.clientX-k.x,y0:v.clientY-k.y,xi:v.clientX,yi:v.clientY,m:[[v.timeStamp,k.x,k.y]],paso:false};k.vx=k.vy=0;e.setPointerCapture(v.pointerId)};
 e.onpointermove=v=>{if(toca?.k!==k)return;const ab=e.classList.contains('abierta');k.x=v.clientX-toca.x0;let y=v.clientY-toca.y0;
  k.y=ab||Math.abs(k.x)>Math.abs(y)?y*.12*(ab?0:1):y>0?y*.18:y;
  toca.m.push([v.timeStamp,k.x,k.y]);if(toca.m.length>5)toca.m.shift();
  const l=Math.abs(k.x)>PUNTO||k.y<-PUNTO;if(l!==toca.paso){toca.paso=l;if(l)navigator.vibrate?.(12)}};
 e.onpointerup=v=>{if(toca?.k!==k)return;const t=toca;toca=null;const [a,z]=[t.m[0],t.m.at(-1)],dt=Math.max(8,v.timeStamp-a[0])/1000;k.vx=(z[1]-a[1])/dt;k.vy=(z[2]-a[2])/dt;
  if(Math.hypot(v.clientX-t.xi,v.clientY-t.yi)<6){if(!$('.mas',e).hidden)abre(k);return}
  const px=k.x+k.vx*.12,py=k.y+k.vy*.12;
  if(Math.abs(px)>PUNTO&&Math.abs(px)>Math.abs(py)&&px*k.x>0)decide(k,px>0?'guardar':'eliminar');
  else if(py<-PUNTO&&!e.classList.contains('abierta'))decide(k,'despues')};
 e.onpointercancel=()=>{if(toca?.k===k)toca=null}}

/* ---------- Física y pintado ---------- */
const W=384,H=832,TAU=Math.PI*2;let lento=0;
function resorte(o,p,v,meta,rig,amo,dt){o[v]+=((meta-o[p])*rig-o[v]*amo)*dt;o[p]+=o[v]*dt}
function pose(k,t){const a=1-k.g;k.e.style.transform=`translate3d(${k.x}px,${k.y+a*12}px,0) rotate(${k.x/26+a*(2.6+Math.sin(t*.7)*.7)}deg) scale(${1-a*.045})`;k.e.style.setProperty('--ov',lim(a*.62,0,1))}
// Cada decisión empuja el fondo: onda circular desde donde salió la carta, cinta acelerada y adornos que se mecen
let congela=null,par=0,alza=0,cu=[0,0,0],avance=0,corre=0,ondas=[];const vaiven={x:0,vx:0,y:0,vy:0};
function empuja(que){if(quieto)return;const [dx,dy]=lejos[que];vaiven.vx+=dx*520;vaiven.vy+=dy?300:110;corre+=dx?dx*620:420;ondas.push({x:dx?(dx>0?W:0):W/2,y:dy?520:640,p:0})}
const capas=[{t:n,p:1}];
function mueve(dt,t){
 if(frente){const f=frente;if(congela)[f.x,f.y]=congela;
  else if(toca?.k!==f)if(quieto){f.x=f.y=f.vx=f.vy=0}else{resorte(f,'x','vx',0,330,26,dt);resorte(f,'y','vy',0,330,26,dt)}
  if(quieto)f.g=1;else resorte(f,'g','vg',1,260,24,dt);
  pose(f,t);const av=lim(Math.max(Math.abs(f.x),-f.y)/170,0,1);
  if(detras){if(detras.g>av+.02&&!quieto)resorte(detras,'g','vg',av,260,28,dt);else detras.g=av;pose(detras,t)}}
 salientes=salientes.filter(k=>{if(quieto){k.e.remove();return false}k.vx+=k.dir[0]*5200*dt;k.vy+=k.dir[1]*5200*dt;k.x+=k.vx*dt;k.y+=k.vy*dt;pose(k,t);if(Math.abs(k.x)>480||Math.abs(k.y)>760){k.e.remove();return false}return true});
 const f=toca||congela?frente:null,m=f?[lim(f.x/PUNTO,0,1),lim(-f.x/PUNTO,0,1),Math.abs(f.x)<50?lim(-f.y/PUNTO,0,1):0]:[0,0,0];
 ['.guardar','.eliminar','.arriba'].forEach((s,i)=>{cu[i]=f?m[i]:cu[i]*(quieto?0:Math.exp(-dt*16));const e=$(s,main);e.style.setProperty('--p',cu[i]<.002?0:cu[i]);e.style.visibility=cu[i]<.002?'hidden':'';e.classList.toggle('lista',cu[i]>=1)});
 resorte(vaiven,'x','vx',0,70,9,dt);resorte(vaiven,'y','vy',0,110,11,dt);corre*=Math.exp(-dt*3.2);if(!quieto)avance+=(22+corre)*dt;
 lento+=((frente?.x||0)*.07-lento)*Math.min(1,dt*9);par=lento+vaiven.x;ondas.forEach(o=>o.p+=dt/.6);ondas=ondas.filter(o=>o.p<1);alza+=((fin?120:0)-alza)*(quieto?1:Math.min(1,dt*4));
 capas.forEach(a=>a.p=Math.min(1,a.p+dt/.55));const u=capas.findLastIndex(a=>a.p>=1);if(u>0)capas.splice(0,u)}


// Horizonte común. Solo en AI el borde ondula, como agua
const alto=(x,tm,t,d=0)=>{const cx=262+par*.6,r=1200;return 1864-alza-vaiven.y+d-Math.sqrt(r*r-(x-cx)**2)+(tm==='ai'?Math.sin(x*.021+t*.8+d)*4+Math.sin(x*.047-t*.55)*2:0)};
function borde(tm,t,d){c.beginPath();for(let x=-8;x<=W+8;x+=6)c.lineTo(x,alto(x,tm,t,d))}
function escena(tm,t,mini){const T=TEMAS[tm];let g=c.createLinearGradient(0,0,0,H);g.addColorStop(0,'#000');g.addColorStop(.45,'#000');g.addColorStop(1,T.h2);c.fillStyle=g;c.fillRect(0,0,W,H);
 T.adorno(t,T,false);
 const sube=Math.sin(t*.23)*5;
 borde(tm,t*.8+2,-34-sube);c.lineTo(W+8,H);c.lineTo(-8,H);c.globalAlpha=.32;c.fillStyle=T.h1;c.fill();c.globalAlpha=1;
 borde(tm,t,sube*.5);c.lineTo(W+8,H);c.lineTo(-8,H);g=c.createLinearGradient(0,655-alza,0,H);g.addColorStop(0,T.h1);g.addColorStop(1,T.h2);c.fillStyle=g;c.fill();
 borde(tm,t,sube*.5);c.strokeStyle=T.luz;for(const [w,a] of [[14,.07],[6,.13],[1.6,.85]]){c.lineWidth=w;c.globalAlpha=a;c.stroke()}c.globalAlpha=1;
 if(!mini){for(const o of ondas){const s=1-(1-o.p)**3;c.beginPath();c.arc(o.x,o.y,s*560,0,TAU);c.strokeStyle=T.luz;c.lineWidth=26*(1-o.p);c.globalAlpha=.5*(1-o.p);c.stroke()}c.globalAlpha=1}
 T.adorno(t,T,true);if(!mini)cinta(tm,t)}
// Cinta con el nombre del mazo, inclinada arriba. Detrás, otra más oscura corre al revés
const anchos={};
function franja(txt,fondo,tinta,y,giro,alto,letra,paso){c.save();c.translate(W/2,y);c.rotate(giro);c.fillStyle=fondo;c.fillRect(-230,-alto/2,460,alto);
 if(letra){c.font=`italic 900 ${letra}px "Barlow Condensed"`;const per=anchos[txt]??=c.measureText(txt).width;c.fillStyle=tinta;for(let x=(paso%per+per)%per-per-230;x<230;x+=per)c.fillText(txt,x,letra*.35)}c.restore()}
function cinta(tm,t){const [fondo,tinta,nombre]=TEMAS[tm].cinta,acabo=fin&&!(quedan.ai+quedan.dev+quedan.sec),giro=-.056+Math.sin(t*.5)*.006+vaiven.x*.0007;
 franja('',TEMAS[tm].h1,'',62,.034-Math.sin(t*.4)*.012-vaiven.x*.0005,26);
 franja(`${acabo?'Listo':nombre}  ///  `,fondo,tinta,60,giro,34,23,avance)}
// AI: burbujas y hexágonos que suben
function agua(t,T,cerca){if(!cerca)return;for(let i=0;i<9;i++){const r=[13,6,21,8,16,5,10,26,7][i],v=(t*(5+i%4*2.2)+i*61)%250,x=[36,96,176,226,262,140,330,372,204][i]+Math.sin(t*.5+i)*6+par*(.4+r/20),y=H+30-v,a=lim((y-alto(x,'ai',t)-22-r)/50,0,1)*.9;
  if(!a)continue;c.globalAlpha=a;c.fillStyle=T.m1;c.beginPath();if(i%3===2)for(let k=0;k<6;k++)c.lineTo(x+r*Math.cos(k*TAU/6+t*.12+i),y+r*Math.sin(k*TAU/6+t*.12+i));else c.arc(x,y,r,0,TAU);c.fill();
  c.fillStyle=T.m2;c.globalAlpha=a*.7;c.beginPath();c.arc(x+r*.16,y-r*.14,r*.5,0,TAU);c.fill()}c.globalAlpha=1}
// Dev: órbitas finas y estrellas
function estrella(x,y,r,g){c.beginPath();for(let k=0;k<10;k++){const a=g+k*TAU/10-TAU/4,s=k%2?r*.48:r;c.lineTo(x+s*Math.cos(a),y+s*Math.sin(a))}c.closePath();c.fill()}
function noche(t,T,cerca){
 if(!cerca){for(let i=0;i<46;i++){const x=(i*83.7+t*1.2)%W,y=(i*137.3)%700;c.globalAlpha=.25+.3*Math.sin(t*1.1+i*2);if(c.globalAlpha<=0)continue;c.fillStyle='#BFE9EE';c.fillRect(x,y,i%7?1.2:2,i%7?1.2:2)}
  c.strokeStyle=T.luz;c.lineWidth=1;for(let i=0;i<3;i++){c.globalAlpha=.26-i*.06;c.beginPath();c.ellipse(262+par,900,430+i*58,300+i*62,-.22+Math.sin(t*.12+i)*.035,0,TAU);c.stroke()}
  c.globalAlpha=1;return}
 // Flotan hacia arriba girando. Las brillantes van por carriles donde no hay texto
 [[8,15,1],[182,8,1],[376,20,1],[204,12,1],[120,16,0],[268,22,0],[60,10,0],[336,12,0],[194,5,1],[372,8,1],[12,7,1]].forEach(([x0,r,b],i)=>{
  const v=(t*(7+i%4*2.6)+i*47)%230,x=x0+Math.sin(t*.45+i*1.3)*(b?5:12)+par*(.4+r/20),y=H+26-v,a=lim((y-alto(x,'dev',t)-22-r)/40,0,1)*(b&&x0>150&&x0<250?lim((y-752)/22,0,1):1);if(!a)return;
  c.globalAlpha=a*(b?.95:.55);c.fillStyle=b?T.m1:'#7A5C10';estrella(x,y,r*(1+.08*Math.sin(t*1.6+i)),t*(i%2?.35:-.28)+i)});c.globalAlpha=1;
 [[300,20,9,1],[330,32,5,0],[372,14,15,0]].forEach(([x,y,r,b],i)=>{c.fillStyle=b?T.m1:T.m2;estrella(x+par*.5+Math.sin(t*.5+i*2)*7,y+Math.sin(t*.7+i)*5,r,t*(i%2?-.4:.3)+i)})}
// InfoSec: malla metálica que ondea; un sonar circular la recorre e ilumina los eslabones
function malla(t,T,cerca){const p=30;c.lineCap='round';
 const pt=(x,y)=>[x+Math.sin(y*.018+t*.9)*7+par*1.1,y+Math.sin(x*.02+t*.7)*8],[ox,oy]=cerca?[292,H-34]:[W,0],radio=(t*105)%430;
 const fuerza=(x,y)=>cerca?lim((y-alto(x,'sec',t)-20)/110,0,1)*.36:lim((130-y)/130,0,1)*lim((x-150)/200,0,1)*.3;
 const [a,b]=cerca?[660-alza,H+p]:[-p,140],apaga=lim((430-radio)/160,0,1);
 for(let y=Math.floor(a/p)*p;y<b;y+=p)for(let x=-p;x<W+p;x+=p){const f=fuerza(x+p/2,y+p/2);if(f<=.01)continue;
  const luz=Math.exp(-(((Math.hypot(x+p/2-ox,y+p/2-oy)-radio)/30)**2))*apaga,k=(Math.round(x/p)+Math.round(y/p))%2===0,A=pt(k?x:x+p,y),B=pt(k?x+p:x,y+p);
  c.strokeStyle=luz>.12?T.luz:T.m1;c.lineWidth=1.5+luz*1.3;c.globalAlpha=Math.min(1,f*(1+luz*2.2));c.beginPath();c.moveTo(...A);c.lineTo(...B);c.stroke();
  if(luz>.35){c.fillStyle='#FFD5DA';c.globalAlpha=f*luz*2;c.beginPath();c.arc(...A,2.4,0,TAU);c.fill()}}c.globalAlpha=1}
// Neutro: solo arcos
function arcos(t,T,cerca){if(!cerca)return;c.strokeStyle=T.m1;c.lineWidth=1.2;for(let i=1;i<5;i++){borde('neu',t,16+i*32+Math.sin(t*.4+i)*5);c.globalAlpha=.6-i*.1;c.stroke()}c.globalAlpha=1}
function pinta(t){capas.forEach(a=>{c.save();if(a.p<1){const s=1-(1-a.p)**3,r=s*960;c.beginPath();c.arc(a.x,a.y,r,0,TAU);c.clip();escena(a.t,t);c.restore();c.save();c.beginPath();c.arc(a.x,a.y,r,0,TAU);c.strokeStyle=TEMAS[a.t].luz;c.globalAlpha=(1-s);c.lineWidth=10;c.stroke()}else escena(a.t,t);c.restore()})}

let antes=0,vuelta=0,pintado='',letras=false;const esc=Math.min(2,devicePixelRatio||1);lienzo.width=W*esc;lienzo.height=H*esc;c.scale(esc,esc);
function cuadro(ms){const dt=Math.min(.032,(ms-antes)/1000||.016);antes=ms;const t=quieto?6:ms/1000+6;for(let i=0;i<2;i++)mueve(dt/2,t);const firma=[n,fin,par.toFixed(1),alza,capas.length,letras].join();if(quieto&&firma===pintado){requestAnimationFrame(cuadro);return}pintado=firma;
 pinta(t);if(!$('.mazos').hidden){const g=[par,alza,vaiven.y];minis.forEach(([k,x],i)=>{if(!quieto&&vuelta>3&&vuelta%3!==i)return;c=x;par=0;alza=0;vaiven.y=0;escena(k,t+i*9,true)});vuelta++;c=lz;[par,alza,vaiven.y]=g}requestAnimationFrame(cuadro)}
$('.ini').onclick=()=>cambia('neu',{x:122,y:776});$('.lu').onclick=()=>frente&&decide(frente,'despues');
document.querySelectorAll('.mazo').forEach(b=>b.onclick=v=>{const z=b.getBoundingClientRect(),m=main.getBoundingClientRect();cambia(b.dataset.m,{x:(v.clientX||z.x+z.width/2)-m.x,y:(v.clientY||z.y+z.height/2)-m.y,mazo:z.y+z.height/2-m.y-374})});
tema();if(q.get('vacio')){quedan.ai=quedan.dev=quedan.sec=0;termina()}else monta();
const g=q.get('g');if(g)congela={guardar:[128,0],eliminar:[-128,0],despues:[0,-130]}[g];
document.fonts.ready.then(()=>{letras=true;for(const k in anchos)delete anchos[k];[frente,detras].forEach(k=>k&&ajusta(k))});
requestAnimationFrame(cuadro);
