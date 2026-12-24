// Parámetros: n=ai|dev|sec, f=mate|amoled, g=guardar|eliminar (gesto congelado), quieto=1, foto=0 (respaldo visual)
const q=new URLSearchParams(location.search),orden=['ai','dev','sec'];
let n=q.get('n')||'ai';const fondo=q.get('f')||'mate',foto=q.get('foto')!=='0';
const I={basura:'<path d="M4 6h16M9 6V3h6v3M6 6l1 15h10l1-15"/>',guardar:'<path d="M6 3h12v18l-6-5-6 5z"/>',luego:'<path d="M12 20V5M5 12l7-7 7 7"/>',
 abrir:'<path d="M7 17L18 6M9 6h9v9"/>',lista:'<path d="M4 6h16M4 12h16M4 18h16"/>',config:'<path d="M4 7h9M19 7h1M4 17h1M11 17h9"/><path d="M13 4h6v6h-6zM5 14h6v6H5z"/>',inicio:'<path d="M4 11l8-7 8 7v9H4z"/>'};
const ic=(k,s=22)=>`<svg class="ic" width="${s}" height="${s}" viewBox="0 0 24 24" aria-hidden="true">${I[k]}</svg>`;
const recorte=t=>`<span class="rec" aria-label="${t}">`+[...t].map((c,i)=>`<i aria-hidden="true" class="r${i%4}">${c}</i>`).join('')+'</span>';
const deco=`<svg class="deco" viewBox="0 0 384 832" preserveAspectRatio="xMidYMid slice" aria-hidden="true"><defs><pattern id="pt" width="14" height="14" patternUnits="userSpaceOnUse" patternTransform="rotate(30)"><circle cx="7" cy="7" r="2.1" class="punto"/></pattern><linearGradient id="gr" x1="0" y1="1" x2=".5" y2="0"><stop offset="0" stop-color="#fff"/><stop offset="1" stop-color="#000"/></linearGradient><mask id="mk"><rect x="-60" y="500" width="520" height="400" fill="url(#gr)"/></mask></defs>
<path class="b1" d="M-80 330L470 90v190L-80 520z"/><path class="b2" d="M-80 760L470 520v70L-80 830z"/><g mask="url(#mk)"><rect class="pts" x="-80" y="480" width="560" height="420" fill="url(#pt)"/></g></svg>`;
const respaldo=`<svg viewBox="0 0 336 190" preserveAspectRatio="none"><path d="M0 0h336v190H0z" class="s0"/><path d="M0 190L210 0h126v40L170 190z" class="s1"/><path d="M230 190L336 95v95z" class="s1"/></svg>`;
function pinta(){const d=NOTICIAS[n];
 document.body.className=`n-${n} f-${fondo}`+(q.get('quieto')?' quieto':'');
 const pal=['Todo','AI','Dev','InfoSec'].map(c=>`<button data-c="${c}" class="${c===d.nl?'on':''}"><span>${c===d.nl&&n==='sec'?recorte(c):c}</span></button>`).join('');
 document.body.innerHTML=`<main>${deco}<div class="sig"></div><header><div class="pal">${pal}</div><button class="i" aria-label="Ver como lista">${ic('lista')}</button><button class="i" aria-label="Config">${ic('config')}</button></header>
 <div class="rev guardar">${ic('guardar',40)}<b>Guardar</b></div><div class="rev eliminar">${ic('basura',40)}<b>Eliminar</b></div>
 <article><div class="img">${foto?`<img src="${d.img}" alt="" draggable="false" onerror="this.outerHTML=respaldo">`:respaldo}</div>
 <div class="txt"><p class="sec">${d.sec}<em>${d.et}</em></p><h2>${d.t}</h2><p class="r">${d.r}</p><button class="mas">Leer más</button></div>
 <div class="pie"><button class="a el">${ic('basura',20)}<small>← Eliminar</small></button><button class="ab">Abrir artículo ${ic('abrir',18)}</button><button class="a gu">${ic('guardar',20)}<small>Guardar →</small></button></div></article>
 <div class="linea"><p><strong>${d.n}</strong> por ver</p><button class="lu">${ic('luego',15)}Después</button></div>
 <footer><button class="on">${ic('inicio',20)}Inicio</button><button>${ic('guardar',20)}Guardado</button></footer></main>`;
 document.fonts.ready.then(ajusta);eventos();if(q.get('g'))mueve(q.get('g')==='guardar'?150:-150,0)}
const $=s=>document.querySelector(s);
function ajusta(){const r=$('.r'),m=$('.mas');r.style.webkitLineClamp='unset';m.hidden=true;
 const alto=$('.pie').offsetTop-r.offsetTop-8,lin=parseFloat(getComputedStyle(r).lineHeight);
 if(r.scrollHeight>alto){m.hidden=false;r.style.webkitLineClamp=Math.floor((alto-34)/lin)}}
function mueve(x,y){const a=$('article');a.style.transform=`translate(${x}px,${Math.min(0,y)}px) rotate(${x/22}deg)`;
 $('.rev.guardar').style.setProperty('--p',Math.max(0,Math.min(1,x/110)));$('.rev.eliminar').style.setProperty('--p',Math.max(0,Math.min(1,-x/110)))}
function sale(x,y){const a=$('article');a.style.transition='transform .22s ease-in';mueve(x,y);
 setTimeout(()=>{n=orden[(orden.indexOf(n)+1)%3];pinta();$('article').classList.add('entra')},220)}
function eventos(){const a=$('article');let x0,y0,dx=0,dy=0,on=false;
 a.onpointerdown=e=>{if(e.target.closest('button'))return;on=true;x0=e.clientX;y0=e.clientY;a.setPointerCapture(e.pointerId);a.style.transition='none'};
 a.onpointermove=e=>{if(!on)return;dx=e.clientX-x0;dy=e.clientY-y0;mueve(dx,a.classList.contains('abierta')||Math.abs(dx)>-dy?0:dy)};
 a.onpointerup=a.onpointercancel=()=>{if(!on)return;on=false;if(dx>110)sale(460,0);else if(dx<-110)sale(-460,0);else if(dy<-110&&Math.abs(dx)<60&&!a.classList.contains('abierta'))sale(0,-800);
  else{a.style.transition='transform .32s cubic-bezier(.2,1.5,.4,1)';mueve(0,0)}dx=dy=0};
 $('.el').onclick=()=>sale(-460,0);$('.gu').onclick=()=>sale(460,0);$('.lu').onclick=()=>sale(0,-800);
 $('.mas').onclick=()=>{a.classList.add('abierta');$('.r').style.webkitLineClamp='unset';$('.mas').hidden=true};
 document.querySelectorAll('.pal button').forEach(b=>b.onclick=()=>{const k={AI:'ai',Dev:'dev',InfoSec:'sec'}[b.dataset.c];if(k){n=k;pinta()}})}
pinta();
