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
const vistas={mazo:['n=neu','n=ai','n=dev','n=sec'],estados:['n=ai&g=guardar','n=dev&g=eliminar','n=sec&g=despues','n=dev&foto=0','n=sec&foto=0','n=ai&vacio=1'],
 'mazo-sin-foto':['n=neu','n=ai&foto=0','n=dev&foto=0','n=sec&foto=0']};
const hoja=async nombre=>{const fs=await Promise.all(vistas[nombre].map(async(v,i)=>{const p=await abre(`index.html?${v}&quieto=1`),f=`capturas/${nombre}-${i+1}.png`;await p.screenshot({path:f,timeout:20000});await p.close();return f}));
 execFileSync('montage',[...fs,'-tile',nombre.startsWith('mazo')?'4x1':'3x2','-geometry','+20+20','-background','#5a5a5a',`capturas/${nombre}.png`])};
const b64=f=>lee(f).toString('base64');
const css=lee('fuentes.css','utf8').replace(/url\("(fuentes\/[^"]+)"\)/g,(_,f)=>`url(data:font/woff2;base64,${b64(f)})`)+lee('mazo.css','utf8');
const datos=lee('datos.js','utf8').replace(/img\/[\w-]+\.jpg/g,f=>existsSync(f)?'data:image/jpeg;base64,'+b64(f):f);
writeFileSync('capturas/prototipo-interactivo.html',`<!doctype html><html lang="es"><meta charset="utf-8"><meta name="viewport" content="width=384"><title>Prototipo TLDR</title><style>${css}</style><body><script>${datos}${lee('mazo.js','utf8')}</script></body></html>`);
// Cada grupo de pruebas usa su propia página, así corren a la vez
const grupo=async prueba=>{const p=await abre('capturas/prototipo-interactivo.html',1);
 const estado=()=>p.evaluate(()=>[n,total(),frente?.d.t.slice(0,8),cola.length].join('|'));
 const paso=async(nombre,accion,espera,pausa=650)=>{try{await accion()}catch(e){errores.push(`${nombre}: ${e.message.split('\n')[0]}`);return}await p.waitForTimeout(pausa);const a=await estado();if(a!==espera)errores.push(`${nombre}: esperaba ${espera} y quedó ${a}`)};
 const desliza=(x,y)=>async()=>{await p.waitForFunction(()=>Math.abs(frente.x)<1&&Math.abs(frente.vx)<5); // la carta puede venir en vuelo
  await p.mouse.move(190,480);await p.mouse.down();await p.mouse.move(190+x,480+y,{steps:6});await p.waitForTimeout(80);await p.mouse.up()};
 const tarjetas=()=>p.waitForFunction(()=>document.querySelectorAll('.carta').length===2).catch(async()=>errores.push(`Quedaron ${await p.evaluate(()=>document.querySelectorAll('.carta').length)} tarjetas en pantalla`));
 await paso('empieza en Todo, sin tarjeta',async()=>{},'neu|47||9');
 await paso('abrir el mazo AI',()=>p.click('[data-m=ai]'),'ai|16|A Langua|9');
 await prueba({p,paso,desliza,tarjetas})};
const pruebas=[
 async({paso,p,desliza})=>{
  await paso('gesto corto',desliza(50,0),'ai|16|A Langua|9');
  await paso('derecha guarda',desliza(170,0),'ai|15|Laptop-s|9');
  await paso('deshacer',()=>p.click('.des'),'ai|16|A Langua|9');
  await paso('izquierda elimina',desliza(-170,0),'ai|15|Laptop-s|9');
  await paso('arriba es Después y no descuenta',desliza(0,-200),'ai|15|Hardenin|9')},
 async({paso,p,tarjetas})=>{
  await paso('decisiones seguidas sin esperar',()=>p.evaluate(()=>{for(let i=0;i<3;i++)frente.e.querySelector('.gu').click()}),'ai|13|A Langua|9');await tarjetas();
  await paso('cambio interrumpido',()=>p.evaluate(()=>['dev','neu','sec'].forEach(k=>cambia(k))),'sec|15|Dirty Wr|9');await tarjetas();
  await paso('Leer más',()=>p.click('.carta:last-child .mas'),'sec|15|Dirty Wr|9');
  if(!await p.evaluate(()=>frente.e.classList.contains('abierta')))errores.push('Leer más no expandió la tarjeta');
  await paso('Inicio regresa a la mesa y suma los tres',()=>p.click('.ini'),'neu|44||9');
  await paso('abrir InfoSec desde la mesa',()=>p.click('[data-m=sec]'),'sec|15|Dirty Wr|9');await tarjetas()},
 async({paso,p,tarjetas})=>{
  await paso('al acabar un mazo sigue el siguiente',()=>p.evaluate(()=>{quedan.ai=1;decide(frente,'eliminar')}),'dev|16|Ruby 4.1|9');await tarjetas();
  await paso('deshacer regresa al mazo anterior',()=>p.click('.des'),'ai|1|A Langua|9');await tarjetas();
  const animado=await p.evaluate(()=>{decide(frente,'eliminar');return getComputedStyle(document.querySelector('.mano')).transform!=='none'});if(!animado)errores.push('El relevo no se animó');
  await paso('un toque salta el relevo',()=>p.mouse.click(190,330),'dev|16|Ruby 4.1|9',100);
  if(await p.evaluate(()=>main.classList.contains('relevando')))errores.push('El toque no saltó el relevo');
  await paso('deshacer otra vez',()=>p.click('.des'),'ai|1|A Langua|9');await tarjetas();
  await paso('al acabar todo',()=>p.evaluate(()=>{quedan.dev=quedan.sec=0;decide(frente,'guardar')}),'ai|0||9');
  if(await p.textContent('.fin h1')!=='Terminaste por hoy')errores.push('Falta el mensaje final');
  await paso('deshacer desde el final',()=>p.click('.des'),'ai|1|A Langua|9');await tarjetas()}];
// Por etapas: con todo a la vez el navegador no alcanza a responder y las pruebas fallan sin motivo
await Promise.all([hoja('mazo'),hoja('estados'),hoja('mazo-sin-foto')]);await Promise.all(pruebas.map(grupo));await b.close();
console.log(errores.length?'Errores:\n'+errores.join('\n'):'Gestos correctos. Resultados en prototipos/capturas/');process.exit(errores.length?1:0);
