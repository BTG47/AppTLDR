// Captura el mazo, arma la versión interactiva de un solo archivo y prueba los gestos.
import {chromium} from 'playwright-core';
import {readFileSync as lee,writeFileSync,readdirSync,mkdirSync,existsSync} from 'node:fs';
import {execFileSync,spawn} from 'node:child_process';
import {homedir} from 'node:os';
process.chdir(import.meta.dirname);mkdirSync('capturas',{recursive:true});
const cache=homedir()+'/.cache/ms-playwright/';
const dir=readdirSync(cache).filter(d=>/^chromium_headless_shell-/.test(d)&&existsSync(`${cache}${d}/chrome-headless-shell-linux64`)).sort().at(-1);
if(!dir)throw Error('Falta Chromium: npx playwright install chromium-headless-shell');
// Sin parámetro se reparte en procesos, cada uno con su navegador: uno solo se satura y las pruebas fallan sin motivo
const parte=process.argv[2],sinFondo=/^gestos[123]/.test(parte||''); // pintar el fondo es lo caro; gestos4 y las capturas sí lo pintan
const b=parte&&await chromium.launch({executablePath:`${cache}${dir}/chrome-headless-shell-linux64/chrome-headless-shell`,args:['--allow-file-access-from-files']});
const url='file://'+process.cwd()+'/',errores=[];
const abre=async(ruta,escala=2)=>{const p=await b.newPage({viewport:{width:384,height:832},deviceScaleFactor:escala});if(sinFondo)await p.addInitScript(()=>window.SIN_FONDO=true);p.setDefaultTimeout(5000);p.on('pageerror',e=>errores.push(`${ruta}: ${e.message}`));await p.goto(url+ruta);await p.waitForTimeout(400);return p};
const vistas={mazo:['n=neu','n=ai','n=dev','n=sec'],estados:['n=ai&g=guardar','n=dev&g=eliminar','n=sec&g=despues','n=dev&foto=0','n=sec&foto=0','n=ai&vacio=1'],pantallas:['p=lista','p=lista&f=dev','p=lista&abre=1','p=guardado','p=guardado&f=ai&abre=1','p=config'],espera:['p=espera','p=espera&abre=1','n=neu'],hora:['p=config&hora=1'],faltantes:['pat=1&n=ai','pat=1&p=lista&f=dev','sesion=0','sesion=0&vacio=1','sesion=0&nl=5&p=config','nl=4','nl=5'],primera:['p=primera','p=primera&paso=2','p=primera&paso=3','p=primera&paso=4'],fondos:['n=neu','p=guardado'],llavero:['limpio=1','foco=ai','foco=dev','foco=sec','nl=5','nl=8&limpio=1'],
 'mazo-sin-foto':['n=neu','n=ai&foto=0','n=dev&foto=0','n=sec&foto=0']};
const hoja=async nombre=>{const fs=await Promise.all(vistas[nombre].map(async(v,i)=>{const p=await abre(`index.html?${v}&quieto=1`),f=`capturas/${nombre}-${i+1}.png`;await p.screenshot({path:f,timeout:20000});await p.close();return f}));
 execFileSync('montage',[...fs,'-tile',/^(mazo|espera|primera|fondos|faltantes)/.test(nombre)?'x1':'3x2','-geometry','+20+20','-background','#5a5a5a',`capturas/${nombre}.png`])};
const b64=f=>lee(f).toString('base64');
const css=lee('fuentes.css','utf8').replace(/url\("(fuentes\/[^"]+)"\)/g,(_,f)=>`url(data:font/woff2;base64,${b64(f)})`)+lee('mazo.css','utf8')+lee('llavero.css','utf8');
const datos=lee('datos.js','utf8').replace(/img\/[\w-]+\.jpg/g,f=>existsSync(f)?'data:image/jpeg;base64,'+b64(f):f);
const pagina=inicio=>`<!doctype html><html lang="es"><meta charset="utf-8"><meta name="viewport" content="width=384"><title>Prototipo TLDR</title><style>${css}</style><body><script>${inicio?`window.INICIO='${inicio}';`:''}${datos}${lee('mazo.js','utf8')}${lee('pantallas.js','utf8')}${lee('primera.js','utf8')}${lee('llavero.js','utf8')}</script></body></html>`;
if(!parte){writeFileSync('capturas/prototipo-interactivo.html',pagina());writeFileSync('capturas/llavero.html',pagina('nl=8'));
 // Las pruebas de tarjetas, listas y Config entran por la mesa anterior, que se queda quieta y se puede tocar por selector
 writeFileSync('capturas/mesa-anterior.html',pagina('aro=0'));writeFileSync('capturas/primera-vez.html',pagina('p=primera&aro=0'));writeFileSync('capturas/ronda-m.html',pagina('sesion=0&pat=1&nl=5&aro=0'));
 const letras=css.slice(0,css.indexOf('@property'));writeFileSync('capturas/widget.html',lee('widget.html','utf8').replace('<link rel="stylesheet" href="fuentes.css">',`<meta name="viewport" content="width=412"><style>${letras}</style>`).replace(/img\/[\w-]+\.jpg/g,f=>existsSync(f)?'data:image/jpeg;base64,'+b64(f):f))}
const widget=async()=>{const p=await b.newPage({viewport:{width:412,height:960},deviceScaleFactor:2});p.on('pageerror',e=>errores.push('widget: '+e.message));await p.goto(url+'capturas/widget.html');await p.waitForTimeout(400);await p.screenshot({path:'capturas/widget.png',timeout:20000});await p.close()};
// Cada grupo de pruebas usa su propia página, así corren a la vez
const grupo=async prueba=>{const p=await abre(prueba.desde||'capturas/mesa-anterior.html',1);
 // Las animaciones tardan distinto según la carga: insiste hasta 3 s antes de dar un fallo
 const hasta=async(lee,espera)=>{let a;for(let i=0;i<30;i++){a=await lee();if(a===espera)break;await p.waitForTimeout(100)}return a};
 const estado=()=>p.evaluate(()=>[n,total(),frente?.d.t.slice(0,8),cola.filter(cuenta1).length].join('|'));
 const paso=async(nombre,accion,espera,pausa=650)=>{try{await accion()}catch(e){errores.push(`${nombre}: ${e.message.split('\n')[0]}`);return}await p.waitForTimeout(pausa);const a=await hasta(estado,espera);if(a!==espera)errores.push(`${nombre}: esperaba ${espera} y quedó ${a}`)};
 const desliza=(x,y)=>async()=>{await p.waitForFunction(()=>Math.abs(frente.x)<1&&Math.abs(frente.vx)<5); // la carta puede venir en vuelo
  await p.mouse.move(190,480);await p.mouse.down();await p.mouse.move(190+x,480+y,{steps:6});await p.waitForTimeout(80);await p.mouse.up()};
 const tarjetas=(k=2)=>p.waitForFunction(k=>document.querySelectorAll('.carta').length===k,k).catch(async()=>errores.push(`Quedaron ${await p.evaluate(()=>document.querySelectorAll('.carta').length)} tarjetas en pantalla, no ${k}`));
 const igual=async(nombre,f,espera)=>{const a=await hasta(async()=>JSON.stringify(await p.evaluate(f)),JSON.stringify(espera));if(a!==JSON.stringify(espera))errores.push(`${nombre}: esperaba ${JSON.stringify(espera)} y quedó ${a}`)};
 const fila=(i,x)=>async()=>{const z=await p.locator('.fila').nth(i).boundingBox();await p.mouse.move(200,z.y+40);await p.mouse.down();await p.mouse.move(200+x,z.y+42,{steps:6});await p.waitForTimeout(80);await p.mouse.up()};
 if(!prueba.desde)await paso('empieza en la mesa, sin tarjeta',async()=>{},'neu|9||9');
 await prueba({p,paso,desliza,tarjetas,igual,fila})};
const abreAI=({paso,p})=>paso('abrir el mazo AI',()=>p.click('[data-m=ai]'),'ai|3|A Langua|9');
const pruebas=[
 async h=>{const {paso,p,desliza,igual}=h;await abreAI(h);
  await paso('gesto corto',desliza(50,0),'ai|3|A Langua|9');
  await paso('derecha guarda',desliza(170,0),'ai|2|Laptop-s|8');await igual('queda en Guardado',()=>guardadas.length,5);
  await paso('deshacer',()=>p.click('.des'),'ai|3|A Langua|9');await igual('sale de Guardado',()=>guardadas.length,4);
  await paso('izquierda elimina',desliza(-170,0),'ai|2|Laptop-s|8');
  await paso('arriba es Después y no descuenta',desliza(0,-200),'ai|2|Hardenin|8')},
 async h=>{const {paso,p,tarjetas,igual}=h;await abreAI(h);
  await paso('decisiones seguidas sin esperar',()=>p.evaluate(()=>{for(let i=0;i<2;i++)frente.e.querySelector('.gu').click()}),'ai|1|Hardenin|7');await tarjetas(1);
  await paso('Después con una sola noticia la repite',()=>p.evaluate(()=>decide(frente,'despues')),'ai|1|Hardenin|7');await tarjetas(1);
  await paso('cambio interrumpido',()=>p.evaluate(()=>['dev','neu','sec'].forEach(k=>cambia(k))),'sec|3|Dirty Wr|7');await tarjetas();
  await paso('Leer más',()=>p.click('.carta:last-child .mas'),'sec|3|Dirty Wr|7');
  if(!await p.evaluate(()=>frente.e.classList.contains('abierta')))errores.push('Leer más no expandió la tarjeta');
  await paso('Inicio regresa a la mesa y suma los tres',()=>p.click('.ini'),'neu|7||7');await tarjetas(0);
  await p.mouse.click(120,690);await igual('tocar el globo llama una carta',()=>lluvia.some(m=>Math.abs(m.x-120)<1),true);
  await paso('abrir InfoSec desde la mesa',()=>p.click('[data-m=sec]'),'sec|3|Dirty Wr|7');await tarjetas()},
 async h=>{const {paso,p,tarjetas,fila}=h;await abreAI(h);
  await p.evaluate(()=>{for(let i=0;i<2;i++)decide(frente,'eliminar')});
  await paso('al acabar un mazo sigue el siguiente',()=>p.evaluate(()=>decide(frente,'eliminar')),'dev|3|Ruby 4.1|6');await tarjetas();
  await paso('deshacer regresa al mazo anterior',()=>p.click('.des'),'ai|1|Hardenin|7');await tarjetas(1);
  const animado=await p.evaluate(()=>{decide(frente,'eliminar');return getComputedStyle(document.querySelector('.mano')).transform!=='none'});if(!animado)errores.push('El relevo no se animó');
  await paso('un toque salta el relevo',()=>p.mouse.click(190,330),'dev|3|Ruby 4.1|6',100);
  if(await p.evaluate(()=>main.classList.contains('relevando')))errores.push('El toque no saltó el relevo');
  await paso('sin Nuevas aparece En espera',()=>p.evaluate(()=>{for(let i=0;i<6;i++)decide(frente,'guardar')}),'esp|5||0');await tarjetas(0);
  await paso('deshacer regresa de la pila al mazo',()=>p.click('.des'),'sec|1|Percival|1');await tarjetas(1);
  await paso('y vuelve a la pila',()=>p.evaluate(()=>decide(frente,'eliminar')),'esp|5||0');
  await paso('Inicio se queda en la pila si no hay Nuevas',()=>p.click('.ini'),'esp|5||0');
  await p.waitForTimeout(400);await paso('eliminar de la pila',fila(0,-170),'esp|4||0');
  await paso('abrir una en espera',()=>p.click('.fila'),'ai|4|China\'s |0');await tarjetas(1);
  await paso('guardarla',()=>p.click('.gu'),'esp|3||0');
  await paso('al acabar todo',()=>p.evaluate(()=>{enEspera.splice(1);pintaFilas();document.querySelector('.fila').click();decide(frente,'guardar')}),'esp|0||0');
  if(await p.textContent('.fin h1')!=='Terminaste por hoy')errores.push('Falta el mensaje final');
  await paso('deshacer desde el final',()=>p.click('.des'),'esp|1||0')},
 async({paso,p,igual,fila,tarjetas})=>{
  await paso('abrir la lista',()=>p.click('.verLista'),'neu|9||9');await igual('nueve filas',()=>document.querySelectorAll('.fila').length,9);
  await paso('fila a la derecha guarda',fila(0,160),'neu|8||8');await igual('fila guardada',()=>[guardadas[0].t.slice(0,8),document.querySelectorAll('.fila').length],['A Langua',8]);
  await paso('deshacer en la lista la regresa a su lugar',()=>p.click('.des'),'neu|9||9');await igual('primera fila',()=>document.querySelector('.fila h3').textContent.slice(0,8),'A Langua');
  await paso('fila a la izquierda elimina',fila(1,-160),'neu|8||8');
  await paso('filtrar por Dev',()=>p.click('[data-f=dev]'),'dev|3||8');
  await paso('filtrar por sección',()=>p.click('.secs button:last-child'),'dev|1||8');
  await paso('abrir una fila',()=>p.click('.fila'),'dev|1|Introduc|8');await tarjetas(1);
  await paso('cerrar regresa a la lista con su filtro',()=>p.click('.lu'),'dev|1||8');await tarjetas(0);
  await paso('abrir y guardar desde la tarjeta',async()=>{await p.click('.fila');await p.waitForTimeout(500);await p.click('.gu')},'dev|0||7');await tarjetas(0);
  await paso('Inicio regresa a la mesa',()=>p.click('.ini'),'neu|7||7');
  await paso('la lista recuerda su filtro',()=>p.click('.verLista'),'dev|0||7')},
 async({paso,p,igual,fila})=>{
  await paso('abrir Guardado',()=>p.click('.gdo'),'gua|4||9');
  await paso('en Guardado la derecha no hace nada',fila(0,170),'gua|4||9');
  await paso('la izquierda elimina',fila(0,-170),'gua|3||9');await paso('deshacer en Guardado',()=>p.click('.des'),'gua|4||9');
  await paso('una guardada no ofrece Guardar',()=>p.click('.fila'),'dev|4|I Audite|9');await igual('sin botón',()=>!!document.querySelector('.carta .gu'),false);
  await p.click('.ini');await p.waitForTimeout(500);await p.click('.verConfig');await p.waitForTimeout(500);
  await p.click('[data-sube=dev]');await p.waitForTimeout(450);await p.click('[data-k=sec]');await p.waitForTimeout(200);
  await paso('Config cambia la mesa',()=>p.click('.ini'),'neu|6||9');await igual('orden y apagados',()=>[...document.querySelectorAll('.mazo:not([hidden])')].map(b=>b.dataset.m),['dev','ai']);
  await p.click('.gdo');await igual('una guardada de un newsletter apagado se puede filtrar',()=>[...document.querySelectorAll('[data-f]')].map(b=>b.dataset.f),['neu','dev','ai','sec'])},
 async({paso,p,igual})=>{const hora=(t,h)=>igual(t,()=>document.querySelector('.num,.vh').textContent,h);
  await p.click('.verConfig');await p.waitForTimeout(500);await hora('hora inicial','10:00');await p.click('.vh');await p.waitForTimeout(300);
  for(let i=0;i<2;i++){await p.click('.mm button:last-child');await p.waitForTimeout(500)}await igual('dos dientes más',()=>document.querySelector('.num').textContent,'10:30');
  await p.mouse.move(200,680);await p.mouse.down();await p.mouse.move(200-44*4,680,{steps:8});await p.waitForTimeout(120);await p.mouse.up();await p.waitForTimeout(700);
  await igual('girar cuatro dientes a la izquierda',()=>document.querySelector('.num').textContent,'9:30');
  await p.click('.mm .ab');await p.waitForTimeout(200);await igual('se guarda la hora',()=>[ajustes.hora,document.querySelector('.vh').textContent,engrane.hora],[570,'9:30',false]);
  await p.click('.vh');await paso('Inicio cierra el selector',()=>p.click('.ini'),'neu|9||9');await igual('sin restos',()=>document.querySelectorAll('.dial,.hora').length,0)}];
const primera=async({p,igual,paso,desliza})=>{const dice=()=>[frente?.paso||0,frente?.e.querySelector('h2').textContent||''];
  await desliza(180,0)();await p.waitForTimeout(500);await igual('sin conectar no avanza',dice,[1,'Conecta tu Outlook']);
  await p.click('.mano .carta:last-child .ab');await p.waitForTimeout(1500);await igual('conecta',dice,[1,'Outlook conectado']);
  await desliza(-180,0)();await p.waitForTimeout(500);await igual('la izquierda no salta Outlook',dice,[1,'Outlook conectado']);
  await desliza(180,0)();await p.waitForTimeout(600);await igual('derecha sigue',dice,[2,'Un aviso al día']);
  await desliza(-180,0)();await p.waitForTimeout(600);await igual('izquierda es Ahora no',dice,[3,'Que no se duerma']);
  await p.click('.mano .carta:last-child .gu');await p.waitForTimeout(600);await p.click('[data-o=sec] button');await p.waitForTimeout(450);
  await p.click('.mano .carta:last-child .ab');await p.waitForTimeout(700);await igual('termina en la mesa con mi orden',()=>[pantalla,[...document.querySelectorAll('.mazo')].map(b=>b.dataset.m).join(),document.querySelector('.cu.guardar b').textContent],['inicio','ai,sec,dev','Guardar']);
  await paso('entra a En espera desde su botón',()=>p.click('.aEspera'),'esp|5||9')};
primera.desde='capturas/primera-vez.html';pruebas.push(primera);
const faltantes=async({p,igual,paso})=>{
  await paso('cinco mazos con patrocinios',async()=>{},'neu|14||14');await igual('cinta de sesión visible',()=>!document.querySelector('.reco').hidden,true);
  await p.click('[data-m=ai]');await p.waitForTimeout(500);await igual('el patrocinio va marcado y la cinta vuelve al mazo',()=>[document.querySelector('.mano .carta:last-child .pat')?.textContent,document.querySelector('.reco').hidden],['Patrocinio',true]);
  await p.click('.ini');await p.waitForTimeout(500);await p.click('.reco');await igual('reconecta desde la cinta',()=>[sesion,document.querySelector('.reco').hidden],[true,true]);
  await p.click('.verConfig');await p.waitForTimeout(500);await p.click('[data-k=patrocinios]');await p.waitForTimeout(200);
  await paso('ocultos no cuentan',()=>p.click('.ini'),'neu|12||12');
  await p.locator('[data-m=fou]').scrollIntoViewIfNeeded();await paso('el quinto mazo se alcanza y abre en neutro',()=>p.click('[data-m=fou]'),'fou|1|Why smal|12')};
faltantes.desde='capturas/ronda-m.html';pruebas.push(faltantes);
// Las etiquetas nunca dejan de mecerse: se tocan por coordenadas, sin esperar a que se detengan
const conLlavero=prueba=>{const f=async h=>{const {p,igual}=h;await p.setViewportSize({width:384,height:880});await p.waitForTimeout(900);
  const centro=async k=>{const z=await p.locator(`[data-e=${k}]`).boundingBox();return [z.x+z.width/2,z.y+z.height/2]},toca=async k=>p.mouse.click(...await centro(k));
  const mesaLista=()=>igual('llavero en la mesa',()=>[n,/fuera|vuela/.test(document.querySelector('.llavero').className)],['neu',false]);
  // Enfocada: crece y saca su sombra. Solo puede haber una
  const enfocada=(t,k)=>igual(t,()=>[...document.querySelectorAll('.et')].filter(e=>+e.querySelector('.sombra').style.opacity===1&&+e.style.transform.match(/scale\(([\d.]+)/)[1]>1.12).map(e=>e.dataset.e).join(),k);
  await prueba({...h,centro,toca,mesaLista,enfocada})};f.desde='capturas/llavero.html';return f};
const llaveros=[...[['ai','A Langua'],['sec','Dirty Wr'],['dev','Ruby 4.1']].map(([k,t])=>conLlavero(async({p,igual,paso,tarjetas,toca,mesaLista})=>{
  await mesaLista();await paso(`tocar abre ${k}`,()=>toca(k),`${k}|3|${t}|15`,900);await tarjetas();
   await igual(`${k}: el llavero se aparta`,()=>[document.querySelector('.llavero').classList.contains('fuera'),document.querySelector('.mano').style.visibility],[true,'']);
   await paso(`${k}: Inicio regresa`,()=>p.click('.ini'),'neu|9||15',900);await tarjetas(0);await mesaLista()})),
 conLlavero(async({p,paso,centro,enfocada,tarjetas,mesaLista})=>{const [a,d,s]=[await centro('ai'),await centro('dev'),await centro('sec')];
  await p.mouse.move(...a);await enfocada('el ratón enfoca AI','ai');await p.mouse.move(...d);await enfocada('y pasa a Dev','dev');await p.mouse.move(200,760);await enfocada('al salir se suelta','');
  await p.mouse.move(...a);await p.mouse.down();await p.waitForTimeout(260);await enfocada('presionar enfoca','ai');await p.mouse.move(...s,{steps:5});await enfocada('correr el dedo cambia de etiqueta','sec');
  await p.mouse.move(200,760,{steps:5});await enfocada('fuera no hay ninguna','');await paso('soltar fuera cancela',()=>p.mouse.up(),'neu|9||15');
  await p.mouse.move(...a);await p.mouse.down();await p.mouse.move(...d,{steps:5});await p.waitForTimeout(250);await paso('soltar encima abre',()=>p.mouse.up(),'dev|3|Ruby 4.1|15',900);await tarjetas();
  await p.click('.ini');await p.waitForTimeout(900);await mesaLista();
  await paso('arrepentirse a medio viaje',()=>p.evaluate(async()=>{document.querySelector('[data-e=ai]').click();await new Promise(r=>setTimeout(r,250));document.querySelector('.ini').click()}),'neu|9||15',900);await tarjetas(0);await mesaLista()}),
 conLlavero(async({p,igual,paso,centro,toca,mesaLista})=>{await p.click('[data-v="8"]');await p.waitForTimeout(1000);await igual('ocho etiquetas',()=>document.querySelectorAll('.et:not([hidden])').length,8);
  const [x,y]=await centro('sec');await paso('girar el globo no abre nada',async()=>{await p.mouse.move(x,y);await p.mouse.down();for(let i=1;i<=6;i++)await p.mouse.move(x,y-60*i);await p.mouse.up()},'neu|15||15');await p.waitForTimeout(700);
  await paso('la octava se alcanza',()=>toca('cry'),'cry|1|A plain |15',900);await paso('y regresa a su lugar',()=>p.click('.ini'),'neu|15||15',900);await mesaLista();
  await igual('la octava sigue a la vista',()=>{const z=document.querySelector('[data-e=cry]').getBoundingClientRect(),m=main.getBoundingClientRect();return z.bottom-m.top<700&&z.x+z.width/2<m.right},true);
  await paso('la etiqueta que asoma no tapa En espera',()=>p.click('.aEspera'),'esp|5||15');await igual('oculto en En espera',()=>document.querySelector('.llavero').classList.contains('fuera'),true)}),
 conLlavero(async({p,igual})=>{await p.mouse.click(22,44+330);await igual('tocar el globo llama una estrella ahí',()=>lluvia.some(m=>{const [x,y]=piso(m.x,0);return Math.hypot(x-40,y-330)<30}),true)}),
 conLlavero(async({p,igual,paso,toca,mesaLista})=>{
  await paso('abrir y decidir',async()=>{await toca('ai');await p.waitForTimeout(1000);await p.evaluate(()=>{for(let i=0;i<3;i++)decide(frente,'guardar')})},'dev|3|Ruby 4.1|12',1500);
  await paso('regresar tras un relevo',()=>p.click('.ini'),'neu|6||12',900);await mesaLista();await igual('AI queda en Listo',()=>document.querySelector('[data-e=ai] em').textContent,'Listo');
  await paso('un mazo terminado avisa',()=>toca('ai'),'ai|0||12',900);await igual('mensaje',()=>document.querySelector('.fin').hidden,false);await paso('y se regresa',()=>p.click('.ini'),'neu|6||12',900);await mesaLista()})];
const partes={llavero:()=>hoja('llavero'),gestos5:()=>Promise.all(llaveros.slice(0,3).map(grupo)),gestos6:()=>Promise.all(llaveros.slice(3).map(grupo)),
 mazo:()=>Promise.all([hoja('mazo'),hoja('mazo-sin-foto'),hoja('estados')]),
 pantallas:()=>Promise.all([hoja('pantallas'),hoja('hora'),hoja('espera'),hoja('primera'),hoja('faltantes'),hoja('fondos'),widget()]),
 gestos1:()=>Promise.all(pruebas.slice(0,2).map(grupo)),gestos2:()=>Promise.all(pruebas.slice(2,4).map(grupo)),gestos3:()=>Promise.all(pruebas.slice(4,6).map(grupo)),gestos4:()=>Promise.all(pruebas.slice(6).map(grupo))};
// Herramientas para juzgar el movimiento. No entran en la revisión completa: se piden por nombre
const sueltas={
 // Tira de la mesa a un mazo y de regreso, con el reloj congelado para que cada cuadro salga en el mismo instante
 viaje:async(k='ai')=>{const p=await abre('index.html?limpio=1',1);await p.waitForTimeout(900);const fs=[];
  await p.evaluate(()=>{let T=performance.now();window.requestAnimationFrame=f=>{window.sigue=f;return 0};window.avanza=ms=>{for(let i=0;i<ms/16;i++){T+=16;const f=window.sigue;f(T)}}});await p.waitForTimeout(100);
  const toma=async ms=>{await p.evaluate(ms=>avanza(ms),ms);const f=`capturas/viaje-${k}-${fs.length+1}.png`;await p.screenshot({path:f});fs.push(f)};
  const z=await p.locator(`[data-e=${k}]`).boundingBox(),dedo=tipo=>p.evaluate(([tipo,x,y])=>document.elementFromPoint(x,y).dispatchEvent(new PointerEvent(tipo,{bubbles:true,clientX:x,clientY:y,pointerId:1,pointerType:'touch'})),[tipo,z.x+100,z.y+z.height/2]);
  await dedo('pointerdown');await toma(80);await toma(250);await dedo('pointerup');for(let i=0;i<8;i++)await toma(96);await p.evaluate(()=>document.querySelector('.ini').click());for(let i=0;i<4;i++)await toma(208);
  execFileSync('montage',[...fs,'-tile','7x','-resize','70%','-geometry','+6+6','-background','#555',`capturas/viaje-${k}.png`]);console.log(`prototipos/capturas/viaje-${k}.png`)},
 // Milisegundos por cuadro del fondo, sin tarjeta gráfica: sirven para comparar estados, no para predecir el teléfono
 costo:async()=>{for(const [nombre,v] of [['mesa anterior','aro=0'],['reposo','limpio=1'],...['ai','dev','sec'].map(k=>['foco '+k,'foco='+k])]){const p=await abre(`index.html?quieto=1&${v}`);
  const ms=await p.evaluate(()=>{window.requestAnimationFrame=()=>0;const mide=()=>{const a=performance.now();for(let i=0;i<60;i++){pinta(9+i*.1);if(i%5===4)lz.getImageData(0,0,1,1)}return (performance.now()-a)/60};mide();return Math.min(mide(),mide(),mide())});console.log(nombre.padEnd(14),ms.toFixed(1),'ms');await p.close()}}};
if(parte){try{await (partes[parte]||sueltas[parte])(process.argv[3])}catch(e){errores.push(`${parte}: ${e.message.split('\n')[0]}`)}await b.close();errores.forEach(e=>console.log(e));process.exit(errores.length?1:0)}
// Máximo tres a la vez: con más, los cuadros se atrasan y caducan cosas con tiempo, como Deshacer
const cola=Object.keys(partes),malas=[];
await Promise.all([1,2,3].map(async()=>{while(cola.length){const k=cola.shift();if(await new Promise(ok=>spawn(process.execPath,['revisar.mjs',k],{stdio:'inherit'}).on('exit',ok)))malas.push(k)}}));
console.log(malas.length?'Con errores: '+malas.join(', '):'Gestos correctos. Resultados en prototipos/capturas/');process.exit(malas.length?1:0);
