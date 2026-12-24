// Lista, Guardado y Config. Usa el estado, el lienzo y la física de mazo.js, que se carga antes.
const NOMBRE={inicio:'',lista:'Lista',guardado:'Guardado',config:'Config',espera:'En espera'};
const mundoDe=()=>pantalla==='espera'?'esp':pantalla==='guardado'&&filtro==='neu'?'gua':filtro;
const panel=document.createElement('section');panel.className='panel';panel.hidden=true;$('.relevo').before(panel);

/* ---------- Navegación ---------- */
// Los filtros de cada pantalla duran hasta cerrar la app
const memoria={lista:['neu',''],guardado:['neu','']};
const filtrables=()=>pantalla==='guardado'?ordenNl.filter(k=>!apagados.has(k)||guardadas.some(d=>d.nl===k)):activos();
function irA(p,o={}){
 if(p==='inicio'&&pantalla==='espera'&&!todas()&&esperan())p='espera'; // sin Nuevas, En espera es el inicio
 if(p===pantalla){if(detalle)return cierra();if(p==='inicio'&&n!=='neu')cambia('neu',o);return}
 if(engrane.hora){pantalla='';dejaHora()}
 salta();suelta();detalle=false;fin=false;$('.fin').hidden=true;$('.linea').classList.remove('solo');
 pantalla=p;[filtro,seccion]=memoria[p]||['neu',''];if(filtro!=='neu'&&!filtrables().includes(filtro))filtro='neu',seccion='';main.dataset.p=p;panel.classList.remove('atras');
 $('.ini').classList.toggle('on',p==='inicio'||p==='espera');$('.gdo').classList.toggle('on',p==='guardado');
 mundo(p==='config'?'cfg':mundoDe(),{...o,txt:NOMBRE[p]});boton('');
 if(p==='inicio'){panel.hidden=true;return todas()||!esperan()?(todas()?monta():termina()):irA('espera',o)}
 mesa(false);panel.hidden=false;p==='config'?pintaConfig():p==='espera'?pintaPila():pintaPanel()}

/* ---------- Lista y Guardado ---------- */
function pintaPanel(){
 panel.innerHTML=`<nav class="filtros" aria-label="Newsletter"><div class="barra"><i class="eco"></i><i class="cuerpo"></i></div>${['neu',...filtrables()].map(k=>`<button data-f="${k}">${NL[k]}</button>`).join('')}</nav><nav class="secs" aria-label="Sección"></nav><div class="filas"></div>`;
 panel.querySelectorAll('[data-f]').forEach(b=>b.onclick=()=>{if(filtro===b.dataset.f)return;filtro=b.dataset.f;seccion='';mundo(mundoDe(),{txt:NOMBRE[pantalla],x:b.offsetLeft+b.offsetWidth/2,y:118});pintaFiltros();pintaFilas()});
 $('.filas').onscroll=curva;pintaFiltros();pintaFilas()}
function pintaPila(){panel.innerHTML='<div class="filas pila"></div>';pintaFilas()}
function pintaFiltros(){if(pantalla==='espera')return;memoria[pantalla]=[filtro,seccion];panel.querySelectorAll('[data-f]').forEach(b=>{const si=b.dataset.f===filtro;b.classList.toggle('on',si);b.setAttribute('aria-pressed',si);if(si){$('.barra').style.width=b.offsetWidth+'px';$('.barra').style.transform=`translateX(${b.offsetLeft}px)`}});
 const base=fuente(),s=filtro==='neu'?[]:[...new Set(base.filter(d=>d.nl===filtro&&d.sec&&cuenta1(d)).map(d=>d.sec))],h=$('.secs');h.hidden=s.length<2;
 h.innerHTML=s.map(x=>`<button aria-pressed="${x===seccion}">${x}</button>`).join('');[...h.children].forEach((b,i)=>b.onclick=()=>{seccion=seccion===s[i]?'':s[i];pintaFiltros();pintaFilas()})}
function pintaFilas(vuelve){const f=$('.filas'),v=visibles(),y=f.scrollTop;f.innerHTML='';
 if(!v.length&&pantalla==='espera')return todas()?irA('inicio'):(pantalla='inicio',n='esp',panel.hidden=true,termina());
 if(!v.length){const g=pantalla==='guardado';f.innerHTML=`<div class="nada"><h1>${g?'Nada guardado':todas()?`Terminaste ${NL[filtro]}`:'Terminaste por hoy'}</h1><p>${g?'Desliza una noticia a la derecha y se queda aquí hasta que la borres.':todas()?`Te quedan ${todas()} noticias en los otros newsletters.`:'Las noticias de mañana llegan entre las 6:30 y las 9:00.'}</p>${ic(g?'guardar':'luna',54)}</div>`}
 v.forEach((d,i)=>{const e=fila(d);if(d.dias)e.style.setProperty('--z',20-i);e.style.setProperty('--i',Math.min(i,8));if(vuelve)e.classList.add(d===vuelve.d?(vuelve.que==='guardar'?'deDer':'deIzq'):'quieta');f.append(e)});
 if(vuelve)f.scrollTop=y;curva();cuenta()}
// Las filas siguen la curva del horizonte
function curva(){const f=$('.filas');if(!f||pantalla==='espera')return;for(const e of f.children){if(!e.classList.contains('fila'))continue;const u=(e.offsetTop-f.scrollTop+43-f.clientHeight*.4)/f.clientHeight;e.style.translate=`${(46*u*u).toFixed(1)}px 0`}}
function fila(d){const e=document.createElement('div'),solo=pantalla==='guardado';e.className=`fila t-${d.nl} ${d.pat?'ad':''}`;e.tabIndex=0;e.role='button';
 e.innerHTML=`<div class="tras tg">${ic('guardar',24)}</div><div class="tras te">${ic('basura',24)}</div><div class="cuerpo"><div class="mini">${d.img&&q.get('foto')!=='0'?`<img src="${d.img}" alt="" draggable="false">`:`<b aria-hidden="true">${palabra(d)}</b>`}</div><div class="dato"><p><b>${NL[d.nl]}</b> ${marca(d)}${d.sec}<em>${d.et}</em></p><h3>${d.t}</h3></div></div>`;
 if(d.dias&&pantalla==='espera'){e.classList.add('esp',d.dias<2?'urge':d.dias<4?'pronto':'calma');$('.cuerpo',e).innerHTML=`<div class="dias"><b>${d.dias}</b><small>${d.dias===1?'día':'días'}</small></div><div class="dato"><p><b>${NL[d.nl]}</b> ${d.sec}</p><h3>${d.t}</h3></div>`}
 const im=$('img',e);if(im)im.onerror=()=>im.outerHTML=`<b aria-hidden="true">${palabra(d)}</b>`;
 let t=null,movio=false;const pone=x=>e.style.setProperty('--x',x+'px');
 e.onpointerdown=v=>{t={x:v.clientX,y:v.clientY,m:[[v.timeStamp,0]],eje:false};movio=false;e.classList.remove('suelta')};
 e.onpointermove=v=>{if(!t)return;let x=v.clientX-t.x;if(!t.eje){if(Math.abs(x)<9||Math.abs(x)<Math.abs(v.clientY-t.y))return;t.eje=movio=true;e.setPointerCapture(v.pointerId);e.classList.add('corre')}
  if(solo&&x>0)x*=.15;t.dx=x;t.m.push([v.timeStamp,x]);if(t.m.length>5)t.m.shift();pone(x);const l=Math.abs(x)>90;if(l!==!!t.paso){t.paso=l;if(l)navigator.vibrate?.(12)}e.classList.toggle('lista',l)};
 const acaba=v=>{if(!t)return;const a=t;t=null;e.classList.remove('corre','lista');if(!a.eje)return;
  const vx=(a.dx-a.m[0][1])/Math.max(8,v.timeStamp-a.m[0][0])*1000,px=a.dx+(quieta(a.m,v.timeStamp)?0:vx*.12);e.classList.add('suelta');
  if(v.type==='pointerup'&&Math.abs(px)>90&&px*a.dx>0&&!(solo&&px>0))decideFila(d,e,px>0?'guardar':'eliminar');else pone(0)};
 e.onpointerup=e.onpointercancel=acaba;
 e.onclick=v=>{if(!movio&&!e.classList.contains('va'))detalla(d,e,v)};e.onkeydown=v=>{if(v.key==='Enter'||v.key===' '){v.preventDefault();detalla(d,e,v)}};return e}
function decideFila(d,e,que){e.classList.add('va');e.style.setProperty('--x',(que==='guardar'?1:-1)*440+'px');resuelve(d,que);cuenta();
 const fin=()=>{e.remove();if(!visibles().length)pintaFilas();curva();if(filtro!=='neu')pintaFiltros()};
 if(quieto)return fin();const a=e.animate([{height:e.offsetHeight+'px'},{height:'0px',marginBottom:0}],{duration:240,delay:150,easing:'cubic-bezier(.2,1,.3,1)',fill:'forwards'});a.onfinish=fin}

/* ---------- Una noticia de la lista se abre como tarjeta, en su propio mundo ---------- */
function detalla(d,e,v){if(detalle)return;const z=e.getBoundingClientRect(),m=main.getBoundingClientRect();detalle=true;
 mundo(d.nl,{txt:NOMBRE[pantalla],x:(v.clientX||z.x+z.width/2)-m.x,y:(v.clientY||z.y+43)-m.y});panel.classList.add('atras');
 frente=pon(crea(d,pantalla==='guardado'));if(!$('.mas',frente.e).hidden)abre(frente);if(!quieto){frente.y=z.y+43-m.y-374;frente.g=0;frente.e.classList.add('entra')}boton('cerrar')}
function cierra(){suelta();finDetalle()}
function finDetalle(){detalle=false;boton('');panel.classList.remove('atras');mundo(mundoDe(),{txt:NOMBRE[pantalla],x:W/2,y:690});pintaFiltros();pintaFilas()}

/* ---------- Config ---------- */
const horaTexto=m=>`${Math.floor(m/60)}:${String(m%60).padStart(2,'0')}`;
const ajustes={patrocinios:verPat,aviso:true,hora:600,error:true};
const llave=(k,si,txt)=>`<button class="llave" role="switch" aria-checked="${si}" aria-label="${txt}" data-k="${k}"><i></i></button>`;
function pintaConfig(){
 panel.innerHTML=`<div class="ajustes"><div class="aj"><div><b>Outlook</b><small>${sesion===true?'Conectado como usuario@example.com':'Se desconectó. Lo que ya tienes sigue aquí'}</small></div>${sesion===true?'':`<button class="rec2">${sesion?'Conectando…':'Volver a conectar'}</button>`}</div>
 <div class="nls ${ordenNl.length>3?'bajos':''}">${ordenNl.map((k,i)=>`<div class="aj nl t-${k} ${apagados.has(k)?'off':''}" data-nl="${k}"><b>${NL[k]}</b>${i?`<button class="i" data-sube="${k}" aria-label="Subir ${NL[k]}">${ic('luego',20)}</button>`:''}${llave(k,!apagados.has(k),NL[k])}</div>`).join('')}</div>
 <div class="aj"><div><b>Patrocinios</b><small>${ajustes.patrocinios?'Se muestran con su marca':'Ocultos'}</small></div>${llave('patrocinios',ajustes.patrocinios,'Mostrar patrocinios')}</div>
 <div class="aj"><div><b>Aviso diario</b><small>${ajustes.aviso?'Toca la hora para cambiarla':'Apagado'}</small></div><button class="vh" aria-label="Cambiar la hora del aviso, ${horaTexto(ajustes.hora)}" ${ajustes.aviso?'':'hidden'}>${horaTexto(ajustes.hora)}</button>${llave('aviso',ajustes.aviso,'Aviso diario')}</div>
 ${ajustes.error?`<div class="aj falla"><div><b>Dev, 22 de diciembre</b><small>No se pudo leer el correo</small></div><button class="ree">Reintentar</button></div>`:''}</div>`;
 panel.querySelectorAll('.llave').forEach(b=>b.onclick=()=>{const k=b.dataset.k;if(k in ajustes)ajustes[k]=!ajustes[k];else apagados.has(k)?apagados.delete(k):apagados.add(k);
  const si=b.getAttribute('aria-checked')!=='true';b.setAttribute('aria-checked',si);b.closest('.nl')?.classList.toggle('off',!si);if(k==='patrocinios')verPat=si;if(k==='patrocinios')$('small',b.parentNode).textContent=si?'Se muestran con su marca':'Ocultos';if(k==='aviso'){$('.vh').hidden=!si;$('small',b.parentNode).textContent=si?'Toca la hora para cambiarla':'Apagado'}corre+=si?260:-260});
 panel.querySelectorAll('[data-sube]').forEach(b=>b.onclick=()=>sube(b.dataset.sube));
 if($('.rec2'))$('.rec2').onclick=()=>{conectaSesion();$('.rec2').textContent='Conectando…'};
 $('.vh').onclick=eligeHora;
 const r=$('.ree');if(r)r.onclick=()=>{r.disabled=true;r.textContent='Leyendo…';corre+=700;setTimeout(()=>{ajustes.error=false;const f=$('.falla');if(f){f.classList.add('ida');setTimeout(()=>f.remove(),quieto?0:260)}},quieto?0:900)}}
// Elegir la hora: cada diente del engranaje son 15 minutos; a la derecha es más tarde
let base=0;
function eligeHora(){base=ajustes.hora;engrane.cero=-TAU/4-(Math.round((-TAU/4-engrane.a)/DIENTE-.5)+.5)*DIENTE; // un diente justo bajo la flecha
 engrane.va=0;engrane.hora=true;$('.ajustes').classList.add('fuera');
 const e=document.createElement('div');e.className='hora';e.innerHTML=`<h1>Aviso diario</h1><p class="num" role="status"></p><p>Gira el engranaje</p><div class="mm"><button aria-label="15 minutos antes">−</button><button class="ab">Listo</button><button aria-label="15 minutos después">+</button></div>`;
 panel.append(e);const z=document.createElement('div');z.className='dial';z.innerHTML='<i></i>';main.append(z);
 const [a,l,b]=e.querySelectorAll('button');a.onclick=()=>pasa(-1);b.onclick=()=>pasa(1);l.onclick=dejaHora;l.focus({preventScroll:true});
 let t=null;z.onpointerdown=v=>{t={x:v.clientX,a:engrane.a,m:[[v.timeStamp,v.clientX]]};engrane.dedo=true;engrane.va=0;z.setPointerCapture(v.pointerId)};
 z.onpointermove=v=>{if(!t)return;engrane.a=t.a+(v.clientX-t.x)/336;t.m.push([v.timeStamp,v.clientX]);if(t.m.length>5)t.m.shift()};
 z.onpointerup=z.onpointercancel=v=>{if(!t)return;const [o,x]=t.m[0];engrane.va=quieta(t.m,v.timeStamp)?0:(v.clientX-x)/Math.max(8,v.timeStamp-o)*1000/336;t=null;engrane.dedo=false};lee()}
function pasa(d){const m=Math.round((engrane.a-engrane.cero)/DIENTE)+d;if(quieto){engrane.a=engrane.cero+m*DIENTE;return lee()}engrane.va=0;engrane.a=engrane.cero+(m-d*.45)*DIENTE;lee()}
// Traduce el giro a la hora
function lee(){const h=$('.hora .num');if(!h)return;const m=((base+Math.round((engrane.a-engrane.cero)/DIENTE)*15)%1440+1440)%1440;if(ajustes.hora!==m||!h.textContent){if(h.textContent)navigator.vibrate?.(6);ajustes.hora=m;h.textContent=horaTexto(m)}}
function dejaHora(){engrane.hora=false;engrane.dedo=false;$('.hora')?.remove();$('.dial')?.remove();if(pantalla==='config'){pintaConfig();$('.vh').focus({preventScroll:true})}}

// Al subir uno, los dos cambian de lugar a la vista
function sube(k){const i=ordenNl.indexOf(k),y={};panel.querySelectorAll('.nl').forEach(e=>y[e.dataset.nl]=e.offsetTop);[ordenNl[i-1],ordenNl[i]]=[k,ordenNl[i-1]];pintaConfig();corre+=300;$('.ajustes').classList.add('ya');
 if(!quieto)panel.querySelectorAll('.nl').forEach(e=>{const dy=y[e.dataset.nl]-e.offsetTop;if(dy)e.animate([{transform:`translateY(${dy}px)`},{transform:'none'}],{duration:340,easing:'cubic-bezier(.2,1.3,.35,1)'})});$(`[data-k=${k}]`).focus({preventScroll:true})}

// El adorno del horizonte se toca: en la mesa llama cartas del cielo, en Guardado mece los listones
const borde0=document.createElement('div');borde0.className='orilla';$('.linea').before(borde0);let ox=0;
const rueda0=v=>{const x=v.clientX-main.getBoundingClientRect().left;if(pantalla==='guardado')cuelga.forEach((s,i)=>{const d=Math.abs(132+i*21.5-x);if(d<34)s.v+=lim((ox-x)*.09,-1.6,1.6)*(1-d/34)});else if(!ox||Math.abs(ox-x)>38)cae(x,true);else return;ox=x};
borde0.onpointerdown=v=>{ox=pantalla==='guardado'?v.clientX-main.getBoundingClientRect().left:0;borde0.setPointerCapture(v.pointerId);rueda0(v)};borde0.onpointermove=v=>{if(v.buttons)rueda0(v)};
$('.ini').onclick=()=>irA('inicio',{x:122,y:776});$('.gdo').onclick=()=>irA('guardado',{x:276,y:776});
$('.verLista').onclick=()=>irA('lista',{x:310,y:116});$('.verConfig').onclick=()=>irA('config',{x:354,y:116});
addEventListener('keydown',v=>{if(v.key==='Escape')engrane.hora?dejaHora():detalle?cierra():irA('inicio',{x:122,y:776})});
document.fonts.ready.then(()=>panel.hidden||pantalla==='config'||pintaFiltros());
if(NOMBRE[q.get('p')]){irA(q.get('p'));const f=q.get('f');if(f)$(`[data-f=${f}]`).click();if(q.get('abre'))$('.fila').click();if(q.get('hora'))eligeHora()}
