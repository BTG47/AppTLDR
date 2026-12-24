// Primera vez: cada paso es una carta con los mismos gestos del mazo. Derecha acepta, izquierda es "Ahora no"
const PASOS=[
 {nl:'ai',g:'Hola',t:'Conecta tu Outlook',r:'La app lee solo los correos de TLDR. Cuando ya sacó sus noticias, los mueve a Elementos eliminados.',b:'Conectar Outlook',si:'Seguir'},
 {nl:'dev',g:'Avisos',t:'Un aviso al día',r:'Te dice cuántas noticias nuevas hay. Sale a las 10:00 y puedes cambiar la hora en Config.',b:'Permitir avisos',si:'Permitir',no:'Ahora no'},
 {nl:'sec',g:'Batería',t:'Que no se duerma',r:'Samsung puede pausar la app para ahorrar batería. Sin ese límite, tus noticias están listas al despertar.',b:'Quitar el límite',si:'Quitar',no:'Ahora no'},
 {nl:'neu',g:'Orden',t:'¿Qué lees primero?',r:'',b:'Empezar',si:'Empezar'}];
let paso=0;
function creaPaso(i){const p=PASOS[i],e=document.createElement('div');e.className=`carta paso t-${p.nl}`;
 e.innerHTML=`<div class="eco"></div><article><div class="img sin"><b aria-hidden="true">${p.g}</b></div><div class="txt"><h2>${p.t}</h2><p class="r">${p.r}</p><button class="mas" hidden></button>${i===3?'<div class="ord"></div>':''}</div>
 <div class="pie">${p.no?`<button class="a el">${ic('no',20)}<small>← ${p.no}</small></button>`:''}<button class="ab">${p.b}</button>${p.no?`<button class="a gu">${ic('si',20)}<small>${p.si} →</small></button>`:''}</div><div class="velo"></div></article>`;
 const k={e,paso:i+1,solo:!p.no,traba:!i,x:0,y:0,vx:0,vy:0,g:0,vg:0};
 if(p.no){$('.el',e).onclick=()=>decidePaso(k,'eliminar');$('.gu',e).onclick=()=>decidePaso(k,'guardar')}
 $('.ab',e).onclick=()=>i?decidePaso(k,'guardar'):conecta(k);if(i===3)pintaOrden(e);arrastre(k);return k}
function conecta(k){const b=$('.ab',k.e);if(!k.traba)return decidePaso(k,'guardar');b.disabled=true;b.textContent='Conectando…';corre+=700;
 setTimeout(()=>{k.traba=false;b.disabled=false;b.innerHTML=`Listo, desliza ${ic('sigue',18)}`;$('h2',k.e).textContent='Outlook conectado';$('.r',k.e).textContent='Desliza la carta a la derecha para seguir. Así vas a guardar tus noticias.';k.e.classList.add('entra');empuja('despues');if(!quieto)k.vx=620},quieto?0:900)}
function pintaOrden(e){$('.ord',e).innerHTML=ordenNl.map((k,i)=>`<div class="t-${k}" data-o="${k}"><em>${i+1}</em><b>${NL[k]}</b>${i?`<button class="i" aria-label="Subir ${NL[k]}">${ic('luego',20)}</button>`:''}</div>`).join('');
 $('.ord',e).querySelectorAll('button').forEach((b,j)=>b.onclick=()=>{const y={};$('.ord',e).querySelectorAll('[data-o]').forEach(f=>y[f.dataset.o]=f.offsetTop);[ordenNl[j],ordenNl[j+1]]=[ordenNl[j+1],ordenNl[j]];pintaOrden(e);corre+=300;
  if(!quieto)$('.ord',e).querySelectorAll('[data-o]').forEach(f=>{const d=y[f.dataset.o]-f.offsetTop;if(d)f.animate([{transform:`translateY(${d}px)`},{transform:'none'}],{duration:340,easing:'cubic-bezier(.2,1.3,.35,1)'})})})}
const cunas=(si,no)=>{$('.cu.guardar>div').innerHTML=ic(si?'si':'guardar',40)+`<b>${si||'Guardar'}</b>`;$('.cu.eliminar>div').innerHTML=ic(no?'no':'basura',40)+`<b>${no||'Eliminar'}</b>`};
const etiqueta=()=>({txt:`Paso ${paso+1} de ${PASOS.length}`});
function decidePaso(k,que){if(k!==frente||k.traba||que==='despues')return;lanza(k,que);empuja(que);navigator.vibrate?.(12);paso++;
 if(paso>=PASOS.length){$('.vuelo').append(k.e);frente=null;return acabaPrimera()}
 frente=detras;frente.vg=2;detras=PASOS[paso+1]?ponPaso(paso+1):null;const p=PASOS[paso];cunas(p.si,p.no);mundo(p.nl,{...etiqueta(),x:que==='guardar'?W:0,y:420})}
function ponPaso(i){const k=creaPaso(i);tab.prepend(k.e);return k}
function empiezaPrimera(){pantalla='primera';main.dataset.p='primera';mesa(false);$('.mazos').hidden=true;paso=0;frente=ponPaso(0);frente.g=1;detras=ponPaso(1);cunas(PASOS[0].si);n='ai';tema();capas.splice(0,9,{t:'ai',p:1,...etiqueta()})}
function acabaPrimera(){cunas();irA('inicio',{x:W,y:420})}
if(q.get('p')==='primera'){empiezaPrimera();for(let i=1;i<+(q.get('paso')||1);i++){frente.traba=false;decidePaso(frente,'guardar')}}
