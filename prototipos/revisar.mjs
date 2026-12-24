// Captura el mazo, arma la versión interactiva de un solo archivo y prueba los gestos.
import {chromium} from 'playwright-core';
import {readFileSync as lee,writeFileSync,readdirSync,mkdirSync,existsSync} from 'node:fs';
import {execFileSync} from 'node:child_process';
import {homedir} from 'node:os';
process.chdir(import.meta.dirname);mkdirSync('capturas',{recursive:true});
const cache=homedir()+'/.cache/ms-playwright/';
const dir=readdirSync(cache).filter(d=>/^chromium_headless_shell-/.test(d)&&existsSync(`${cache}${d}/chrome-headless-shell-linux64`)).sort().at(-1);
if(!dir)throw Error('Falta Chromium: npx playwright install chromium-headless-shell');
const b=await chromium.launch({executablePath:`${cache}${dir}/chrome-headless-shell-linux64/chrome-headless-shell`,args:['--allow-file-access-from-files']});
const url='file://'+process.cwd()+'/',errores=[];
const abre=async(ruta,escala=2)=>{const p=await b.newPage({viewport:{width:384,height:832},deviceScaleFactor:escala});p.setDefaultTimeout(5000);p.on('pageerror',e=>errores.push(`${ruta}: ${e.message}`));await p.goto(url+ruta);await p.waitForTimeout(400);return p};
const vistas={mazo:['n=neu','n=ai','n=dev','n=sec'],estados:['n=ai&g=guardar','n=dev&g=eliminar','n=sec&g=despues','n=dev&foto=0','n=sec&foto=0','n=ai&vacio=1'],pantallas:['p=lista','p=lista&f=dev','p=lista&abre=1','p=guardado','p=guardado&f=ai&abre=1','p=config'],espera:['p=espera','p=espera&abre=1','n=neu'],hora:['p=config&hora=1'],
 'mazo-sin-foto':['n=neu','n=ai&foto=0','n=dev&foto=0','n=sec&foto=0']};
const hoja=async nombre=>{const fs=await Promise.all(vistas[nombre].map(async(v,i)=>{const p=await abre(`index.html?${v}&quieto=1`),f=`capturas/${nombre}-${i+1}.png`;await p.screenshot({path:f,timeout:20000});await p.close();return f}));
 execFileSync('montage',[...fs,'-tile',/^(mazo|espera)/.test(nombre)?'x1':'3x2','-geometry','+20+20','-background','#5a5a5a',`capturas/${nombre}.png`])};
const b64=f=>lee(f).toString('base64');
const css=lee('fuentes.css','utf8').replace(/url\("(fuentes\/[^"]+)"\)/g,(_,f)=>`url(data:font/woff2;base64,${b64(f)})`)+lee('mazo.css','utf8');
const datos=lee('datos.js','utf8').replace(/img\/[\w-]+\.jpg/g,f=>existsSync(f)?'data:image/jpeg;base64,'+b64(f):f);
writeFileSync('capturas/prototipo-interactivo.html',`<!doctype html><html lang="es"><meta charset="utf-8"><meta name="viewport" content="width=384"><title>Prototipo TLDR</title><style>${css}</style><body><script>${datos}${lee('mazo.js','utf8')}${lee('pantallas.js','utf8')}</script></body></html>`);
// Cada grupo de pruebas usa su propia página, así corren a la vez
const grupo=async prueba=>{const p=await abre('capturas/prototipo-interactivo.html',1);
 const estado=()=>p.evaluate(()=>[n,total(),frente?.d.t.slice(0,8),cola.length].join('|'));
 const paso=async(nombre,accion,espera,pausa=650)=>{try{await accion()}catch(e){errores.push(`${nombre}: ${e.message.split('\n')[0]}`);return}await p.waitForTimeout(pausa);const a=await estado();if(a!==espera)errores.push(`${nombre}: esperaba ${espera} y quedó ${a}`)};
 const desliza=(x,y)=>async()=>{await p.waitForFunction(()=>Math.abs(frente.x)<1&&Math.abs(frente.vx)<5); // la carta puede venir en vuelo
  await p.mouse.move(190,480);await p.mouse.down();await p.mouse.move(190+x,480+y,{steps:6});await p.waitForTimeout(80);await p.mouse.up()};
 const tarjetas=(k=2)=>p.waitForFunction(k=>document.querySelectorAll('.carta').length===k,k).catch(async()=>errores.push(`Quedaron ${await p.evaluate(()=>document.querySelectorAll('.carta').length)} tarjetas en pantalla, no ${k}`));
 const igual=async(nombre,f,espera)=>{const a=JSON.stringify(await p.evaluate(f));if(a!==JSON.stringify(espera))errores.push(`${nombre}: esperaba ${JSON.stringify(espera)} y quedó ${a}`)};
 const fila=(i,x)=>async()=>{const z=await p.locator('.fila').nth(i).boundingBox();await p.mouse.move(200,z.y+40);await p.mouse.down();await p.mouse.move(200+x,z.y+42,{steps:6});await p.waitForTimeout(80);await p.mouse.up()};
 await paso('empieza en la mesa, sin tarjeta',async()=>{},'neu|9||9');
 await prueba({p,paso,desliza,tarjetas,igual,fila})};
const abreAI=({paso,p})=>paso('abrir el mazo AI',()=>p.click('[data-m=ai]'),'ai|3|A Langua|9');
const pruebas=[
 async h=>{const {paso,p,desliza,igual}=h;await abreAI(h);
  await paso('gesto corto',desliza(50,0),'ai|3|A Langua|9');
  await paso('derecha guarda',desliza(170,0),'ai|2|Laptop-s|8');await igual('queda en Guardado',()=>guardadas.length,5);
  await paso('deshacer',()=>p.click('.des'),'ai|3|A Langua|9');await igual('sale de Guardado',()=>guardadas.length,4);
  await paso('izquierda elimina',desliza(-170,0),'ai|2|Laptop-s|8');
  await paso('arriba es Después y no descuenta',desliza(0,-200),'ai|2|Hardenin|8')},
 async h=>{const {paso,p,tarjetas}=h;await abreAI(h);
  await paso('decisiones seguidas sin esperar',()=>p.evaluate(()=>{for(let i=0;i<2;i++)frente.e.querySelector('.gu').click()}),'ai|1|Hardenin|7');await tarjetas(1);
  await paso('Después con una sola noticia la repite',()=>p.evaluate(()=>decide(frente,'despues')),'ai|1|Hardenin|7');await tarjetas(1);
  await paso('cambio interrumpido',()=>p.evaluate(()=>['dev','neu','sec'].forEach(k=>cambia(k))),'sec|3|Dirty Wr|7');await tarjetas();
  await paso('Leer más',()=>p.click('.carta:last-child .mas'),'sec|3|Dirty Wr|7');
  if(!await p.evaluate(()=>frente.e.classList.contains('abierta')))errores.push('Leer más no expandió la tarjeta');
  await paso('Inicio regresa a la mesa y suma los tres',()=>p.click('.ini'),'neu|7||7');await tarjetas(0);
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
  await paso('Inicio regresa a la mesa',()=>p.click('.ini'),'neu|7||7')},
 async({paso,p,igual,fila})=>{
  await paso('abrir Guardado',()=>p.click('.gdo'),'neu|4||9');
  await paso('en Guardado la derecha no hace nada',fila(0,170),'neu|4||9');
  await paso('la izquierda elimina',fila(0,-170),'neu|3||9');await paso('deshacer en Guardado',()=>p.click('.des'),'neu|4||9');
  await paso('una guardada no ofrece Guardar',()=>p.click('.fila'),'dev|4|I Audite|9');await igual('sin botón',()=>!!document.querySelector('.carta .gu'),false);
  await p.click('.ini');await p.waitForTimeout(500);await p.click('.verConfig');await p.waitForTimeout(500);
  await p.click('[data-sube=dev]');await p.waitForTimeout(450);await p.click('[data-k=sec]');await p.waitForTimeout(200);
  await paso('Config cambia la mesa',()=>p.click('.ini'),'neu|6||9');await igual('orden y apagados',()=>[...document.querySelectorAll('.mazo:not([hidden])')].map(b=>b.dataset.m),['dev','ai'])},
 async({paso,p,igual})=>{const hora=(t,h)=>igual(t,()=>document.querySelector('.num,.vh').textContent,h);
  await p.click('.verConfig');await p.waitForTimeout(500);await hora('hora inicial','10:00');await p.click('.vh');await p.waitForTimeout(300);
  for(let i=0;i<2;i++){await p.click('.mm button:last-child');await p.waitForTimeout(500)}await igual('dos dientes más',()=>document.querySelector('.num').textContent,'10:30');
  await p.mouse.move(200,680);await p.mouse.down();await p.mouse.move(200-44*4,680,{steps:8});await p.waitForTimeout(120);await p.mouse.up();await p.waitForTimeout(700);
  await igual('girar cuatro dientes a la izquierda',()=>document.querySelector('.num').textContent,'9:30');
  await p.click('.mm .ab');await p.waitForTimeout(200);await igual('se guarda la hora',()=>[ajustes.hora,document.querySelector('.vh').textContent,engrane.hora],[570,'9:30',false]);
  await p.click('.vh');await paso('Inicio cierra el selector',()=>p.click('.ini'),'neu|9||9');await igual('sin restos',()=>document.querySelectorAll('.dial,.hora').length,0)}];
// Por etapas: con todo a la vez el navegador no alcanza a responder y las pruebas fallan sin motivo
await Promise.all([hoja('mazo'),hoja('estados'),hoja('pantallas'),hoja('hora'),hoja('espera'),hoja('mazo-sin-foto')]);await Promise.all(pruebas.slice(0,3).map(grupo));await Promise.all(pruebas.slice(3).map(grupo));await b.close();
console.log(errores.length?'Errores:\n'+errores.join('\n'):'Gestos correctos. Resultados en prototipos/capturas/');process.exit(errores.length?1:0);
