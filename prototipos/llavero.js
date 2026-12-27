// Mesa aprobada: un llavero (Wireframes1.png), la que se abre siempre. Con ?aro=0 se ve la anterior.
// El aro es el globo donde chocan las estrellas y las etiquetas van a la izquierda, unidas a su borde con un listón. Al abrir un mazo, el globo
// rueda hasta quedar abajo, como en las demás pantallas, y la etiqueta elegida sube con él.
// Todo sale de un avance p (0 mesa, 1 mazo), así que se puede regresar a medio camino sin saltos.
// &foco=ai deja una etiqueta enfocada en las capturas; &nl=8 muestra los controles del prototipo.
if(q.get('aro')!=='0'){
const G=Math.PI/180,mez=(a,b,k)=>a+(b-a)*k,tramo=(v,a,b)=>lim((v-a)/(b-a),0,1),suave=k=>k*k*(3-2*k),sale=k=>1-(1-k)**3;
let p=0,meta=0,sel=null,llega=false,fantasma=null,conSuelta=false,foco=null;
const fuera={v:0,vv:0,meta:0},rollo={v:0,vv:0,dedo:false};
const DUR=.82; // segundos de la mesa al mazo
main.classList.add('conAro');minis.length=0;calma=1.9;
const caja=document.createElement('div');caja.className='llavero';
caja.innerHTML='<canvas class="cadena" aria-hidden="true"></canvas>'+ordenNl.map(k=>`<button class="et t-${k}" data-e="${k}"><i class="eco"></i><i class="sombra"></i><i class="hoja0"></i><span class="frente"><canvas width="576" height="900"></canvas><b>${NL[k]}</b><u></u><em></em><s></s></span></button>`).join('');
$('.mano').after(caja);
const la=$('.cadena',caja);la.width=W*esc;la.height=H*esc;const ca=la.getContext('2d');ca.scale(esc,esc);
// a: cuánto se mece · f: cuánto está enfocada · y: empujón de sus vecinas
const ets=Object.fromEntries([...caja.querySelectorAll('.et')].map(e=>{const x=$('canvas',e).getContext('2d');x.scale(1.5,1.5);x.translate(0,-232);const o={e,x,a:0,v:0,f:0,vf:0,y:0,vy:0,g:0,vg:0,lz:$('canvas',e)};for(const c of ['eco','sombra','hoja0','frente'])o[c]=$('.'+c,e);for(const c of ['b','u','em','s'])o[c]=$(c,e);return [e.dataset.e,o]}));
const anchoDe={};function mide(k){lz.save();lz.font='italic 900 100px "Barlow Condensed"';const w=lz.measureText(NL[k]).width*.98/100;lz.restore();return w}
document.fonts.ready.then(()=>ordenNl.forEach(k=>anchoDe[k]=mide(k)));
const poli=l=>`polygon(${l.map(([x,y])=>`${x.toFixed(1)}px ${y.toFixed(1)}px`).join()})`;
function textos(){const l=activos();ordenNl.forEach(k=>{const o=ets[k],c=quedan(k);o.e.hidden=!l.includes(k);o.e.classList.toggle('listo',!c);o.em.textContent=c||'Listo';o.e.setAttribute('aria-label',`${NL[k]}, ${c} por ver`)});rollo.v=lim(rollo.v,-tope(),0)}

/* ---------- Se engancha al prototipo aprobado ---------- */
const mesa0=mesa,cambia0=cambia,suelta0=suelta,mueve0=mueve,pinta0=pinta,delante0=pintaDelante;
mesa=(si,elegido)=>{mesa0(si,elegido);textos();if(!si)foco=null;
 if(si){meta=0;fuera.meta=0;if(p===1){p=0;sel=null;fuera.v=1}}
 else if(elegido){if(ets[elegido]){sel=elegido;meta=1;fuera.meta=0;if(quieto)p=1}}
 else{fuera.meta=1;if(p===1){p=0;fuera.v=1}}
 if(quieto){fuera.v=fuera.meta;p=meta}};
suelta=()=>{if(!conSuelta)return suelta0();
 // De regreso a la mesa la tarjeta no cae: la etiqueta la vuelve a cubrir
 fantasma?.remove();fantasma=frente.e;fantasma.style.pointerEvents='none';$('.vuelo').append(fantasma);detras?.e.remove();frente=detras=toca=null};
cambia=(a,o={})=>{if(a===n)return;const antes=n;
 if(o.mazo!==undefined&&!quieto){cambia0(a,{...o,mazo:0});if(frente){frente.y=0;frente.g=1;frente.e.classList.remove('entra');llega=true;const u=capas.at(-1);if(u.t===a)u.p=-.62}return}
 if(a==='neu'&&frente&&!quieto&&ets[antes]){sel=antes;if(p===1||!meta){p=.999;fuera.v=0;fuera.vv=0;aLaVista(antes)}for(let i=capas.length;i--;)if(capas[i].p<0)capas.splice(i,1);
  if(p<.6){frente.e.remove();detras?.e.remove();frente=detras=null}
  conSuelta=true;cambia0(a,o);conSuelta=false;return}
 cambia0(a,o)};
pinta=t=>{const todo=[...capas];if(todo.some(a=>a.p<0)){capas.splice(0,capas.length,...todo.filter(a=>a.p>=0));pinta0(t);capas.splice(0,capas.length,...todo)}else pinta0(t)};
let vez=0;
pintaDelante=t=>{delante0(t);if(p===1||fuera.v>.98)return;const l=activos(),g=[par,alza,vaiven.y];par=0;alza=0;vaiven.y=0;
 l.forEach((k,i)=>{if(!quieto&&vez>l.length&&vez%l.length!==i&&!(k===sel&&p>0)&&k!==foco)return;c=ets[k].x;escena(k,t+i*9,true)});vez++;c=lz;[par,alza,vaiven.y]=g};

/* ---------- El globo y el lugar de cada etiqueta ---------- */
// Más etiquetas de las que caben se alcanzan girando el globo
const CABE=5,tope=()=>{const N=activos().length;return Math.max(0,(N-CABE)*medidas(N).s)};
function medidas(N=activos().length){return N<=3?{a:116,s:146}:N===4?{a:98,s:116}:{a:80,s:92}}
const largo=()=>268;
function aLaVista(k){const m=medidas(),i=activos().indexOf(k);rollo.v=lim(rollo.v,-Math.max(0,i*m.s),-Math.max(0,(i-CABE+1)*m.s));rollo.vv=0}
// w=1 es el horizonte de siempre: centro (262, 1864) y radio 1200
let w=1;const globo={x:262,y:1864,r:1200,g:-90*G};
function ponGlobo(){const g=mez(0,-90,w)*G,r=mez(560,1200,w),px=mez(42,262+par*.6,w)+(1-w)*par*.12,py=mez(402,664,w)-(alza+vaiven.y)*w-Math.sin(w*Math.PI)*30;Object.assign(globo,{g,r,x:px-r*Math.cos(g),y:py-r*Math.sin(g)})}
const enBorde=(d,h=0)=>[globo.x+(globo.r+h)*Math.cos(globo.g+d),globo.y+(globo.r+h)*Math.sin(globo.g+d)];
piso=x=>{const d=mez(((x-24)/340-.5)*.74,Math.asin(lim((x-262)/1200,-1,1)),w);return [...enBorde(d),globo.g+d+Math.PI/2,(1-w)*210]};
const escena0=escena;
escena=(tm,t,mini,txt)=>{if(tm!=='neu'||mini)return escena0(tm,t,mini,txt);const T=TEMAS.neu;
 let g=c.createLinearGradient(0,0,0,H);g.addColorStop(0,'#000');g.addColorStop(.45,'#000');g.addColorStop(1,T.h2);c.fillStyle=g;c.fillRect(0,0,W,H);
 const ve=1-lim(fuera.v,0,1);estrellas(t,.6);polvo(t,ve);T.adorno(t,T,false);luna(t,ve);const sube=Math.sin(t*.23)*5,{x,y,r}=globo,aro=(rr)=>{c.beginPath();c.arc(x,y,rr,0,TAU)};
 aro(r+34+sube);c.globalAlpha=.32;c.fillStyle=T.h1;c.fill();c.globalAlpha=1;
 g=c.createRadialGradient(x,y,r-mez(120,176,w),x,y,r);g.addColorStop(0,T.h2);g.addColorStop(1,T.h1);aro(r);c.fillStyle=g;c.fill();
 c.strokeStyle=T.luz;for(const [a,o] of [[14,.07],[6,.13],[1.6+1.2*(1-w),.85]]){c.lineWidth=a;c.globalAlpha=o;c.stroke()}
 c.strokeStyle=T.m1;c.lineWidth=1.2;const paso=mez(13,32,w);for(let i=1;i<5;i++){aro(r-paso*(i-.5)-Math.sin(t*.4+i)*mez(1.5,5,w));c.globalAlpha=.6-i*.1;c.stroke()}c.globalAlpha=1;
pintaOndas(T.luz);chispas(t);cinta(tm,t,txt)};
let golpesAntes=0;
mueve=(dt,t)=>{mueve0(dt,t);
 if(quieto){p=meta;fuera.v=fuera.meta}else{p=lim(p+(meta?1:-1)*dt/DUR,0,1);resorte(fuera,'v','vv',fuera.meta,fuera.meta?240:120,fuera.meta?30:15,dt);
  if(!rollo.dedo){const b=lim(rollo.v,-tope(),0);if(b!==rollo.v)resorte(rollo,'v','vv',b,190,24,dt);else{rollo.v+=rollo.vv*dt;rollo.vv*=Math.exp(-dt*3.6)}}}
 if(llega&&p>=.62){llega=false;frente?.e.classList.add('entra')}
 if(fantasma&&(p<.62||meta)){fantasma.remove();fantasma=null}
 if(p===0&&!meta&&sel)sel=null;
 $('.mano').style.visibility=meta&&sel&&p<.62?'hidden':'';
 // Una estrella que choca con el globo sacude la cadena: más a las etiquetas de abajo
 if(golpes.length>golpesAntes&&!quieto){const l=activos();l.forEach((k,i)=>ets[k].v+=(i%2?-1:1)*.42*(i+1)/l.length*golpes.at(-1).tam)}golpesAntes=golpes.length;
 coloca(dt,t)};
function coloca(dt,t){
 const viaje=suave(tramo(p,0,.56)),fu=lim(fuera.v,0,1);w=1-(1-viaje)*(1-fu);ponGlobo();
 const oculto=p===1||(fuera.v>.985&&fuera.meta===1);caja.classList.toggle('fuera',oculto);caja.classList.toggle('vuela',p>0||fuera.meta===1);caja.classList.toggle('larga',p===0&&tope()>0);if(oculto)return;
 const l=activos(),N=l.length,m=medidas(N),mira=foco?l.indexOf(foco)-(Math.min(N,CABE)-1)/2:0;if(quieto)camara.y=mira;else resorte(camara,'y','vy',mira,46,12,dt);
 const crece=suave(tramo(p,.12,.62)),tapa=sale(tramo(p,.64,.9)),F=l.indexOf(foco),iS=l.indexOf(sel),ganchos=[],LARGO=largo();
 l.forEach((k,i)=>{const o=ets[k],es=k===sel&&p>0,e=o.e.style,mf=k===foco?1:0;
  // Enfocar: brinca con un poco de rebote y hace a un lado a sus vecinas
  const my=F<0||F===i?0:Math.sign(i-F)*(Math.abs(i-F)===1?m.a*.1:m.a*.05);
  o.py=o.hy||400;if(quieto){o.f=o.g=mf;o.y=my}else{resorte(o,'g','vg',mf||(es&&meta?1:0),70,mf?12:15,dt);resorte(o,'f','vf',mf,mf?520:330,mf?25:30,dt);resorte(o,'y','vy',my,380,28,dt);o.v+=Math.sin(t*.9+i*1.7)*.5*dt;resorte(o,'a','v',0,80,5,dt);o.a=lim(o.a,-.3,.3)}
  const f=o.f,q1=es?viaje:0,q2=es?crece:0,k3=es?tapa:0;
  // d: lugar sobre el borde, en radianes desde donde apunta el globo. Al abrir, la elegida va al centro y las demás se van con el giro
  const r0=560,d0=((i-(Math.min(N,CABE)-1)/2)*m.s+rollo.v+o.y+Math.sin(t*.8+i)*1.2)/r0,aparta=!es&&p>0?Math.sign(i-iS)*viaje*.6:0;
  const d=mez(d0+fu*.95+aparta,-3.241*G,q1),alza2=mez(23+f*4,38,q1),[hx,hy]=enBorde(d,alza2);o.hy=hy;
  const kt=.32,tuerce=mez(d0*kt+(i%2?1:-1)*.9*G+o.a-f*2.6*G,0,q1),g0=d0*kt+o.a,giro=mez(globo.g+tuerce+(d-d0)*(1-q1),-90*G,q1),esc0=mez(1+.17*f-(F>=0&&!mf?.05:0),1,q1);
  const L=mez(LARGO,540,q2),B=mez(m.a,344,q2),y0=hy,vis=es?1-tramo(p,.9,1):p>0?1-tramo(p,.3,.5):1;
  e.pointerEvents=y0>660||y0<140?'none':'';e.width=L+'px';e.height=B+'px';e.zIndex=es?50:mf?40:f>.05?30:1;e.opacity=vis;e.visibility=vis<.01?'hidden':'';
  e.transform=`translate3d(${hx}px,${hy}px,0) rotate(${giro}rad) scale(${esc0}) translate(-16px,${-B/2}px)`;
  // Orden: base arriba, base abajo, punta abajo, punta arriba (x a lo largo, y a lo ancho)
  const rep=[[0,B*.05],[L*.006,B*.97],[L*.975,B],[L,0]],car=[[0,0],[12,B],[540,B],[527,0]],img=[[352,0],[386,B],[540,B],[527,0]];
  o.frente.style.clipPath=poli(rep.map((z,j)=>[0,1].map(c=>mez(mez(z[c],car[j][c],q2),img[j][c],k3))));
  const w0=es?1-tramo(p,.5,.62):1,F1=lim(f,0,1.2),tem=(z,v)=>Math.sin(t*z+v)*3*F1;
  o.hoja0.style.clipPath=poli(rep);o.hoja0.style.opacity=w0*(1-lim(f,0,1));o.hoja0.style.transform=`translate(4px,5px) rotate(${1.3+Math.sin(t*.4+i*2)*.4}deg)`;
  // Sombra del color del newsletter: una forma dura que sale por detrás y un eco más grande
  o.sombra.style.opacity=w0*lim(f*3,0,1);o.sombra.style.transform=`translate(${11*F1}px,${14*F1}px)`;
  o.sombra.style.clipPath=poli([[-2+tem(2.1,0),B*.02],[4,B+tem(1.7,1)],[L*.985+tem(2.3,2),B+3],[L+3,-2+tem(1.9,3)]]);
  o.eco.style.opacity=w0*lim(f*2,0,1)*.5;o.eco.style.transform=`translate(${15*F1}px,${25*F1}px) rotate(${1.6*F1}deg)`;
  o.eco.style.clipPath=poli([[-14+2*tem(1.6,4),-8],[-4,B+9+tem(2.2,5)],[L-4+2*tem(1.8,6),B+5],[L+9,-9+tem(2.5,7)]]);
  o.s.style.opacity=es?0:mf||F<0?0:.42;
  o.lz.style.transform=`rotate(${-giro}rad) translateY(${mez(-165,-30,q2)}px)`;
  // El nombre se endereza mientras la etiqueta crece
  const w=anchoDe[k]||.42*NL[k].length,corte=B*.5,ti=Math.min(m.a*.84,(LARGO-44-m.a*.5-32)/w),t1=Math.min(170,296/w),tam=mez(ti,t1,q2),loc=es?mez(g0,0,q2)-giro:0;
  o.b.style.fontSize=t1+'px';o.b.style.transform=`translate(${mez(44+w*ti/2,270,q2)}px,${B/2}px) rotate(${loc}rad) scale(${tam/t1}) translate(-50%,-50%)`;o.b.style.opacity=1-k3;
  const c0=L-corte-18+q2*160;o.u.style.clipPath=`polygon(${c0+B*.36}px 0,${L}px 0,${L}px ${B}px,${c0}px ${B}px)`;
  o.em.style.transform=`translate(${L-corte/2-2+q2*160}px,${B*.54}px) rotate(${-q2*giro}rad) scale(${Math.min(1,m.a/92)}) translate(-50%,-50%)`;
  ganchos.push({x:hx,y:hy,giro,k,d,f,e:esc0,b:Math.min(B,m.a*1.25),h:alza2/esc0,a:vis*(es?1-tramo(p,.6,.72):1),apaga:F>=0&&!mf&&!es?.42:0,z:es||mf?1:0})});
 pintaUniones(ganchos)}

/* ---------- Unión: un listón por etiqueta ---------- */
// Sale por la ranura de la etiqueta y rodea el globo. Un solo color plano y, debajo, su sombra en un tono más oscuro
const oscuro={'#1F35FF':'#101C96','#FFD21F':'#8F7208','#E80626':'#7C0415'};
function pintaUniones(l){const c=ca;c.clearRect(0,0,W,H);l.sort((a,b)=>a.z-b.z);
 for(const u of l){if(u.a<=0)continue;const listo=!quedan(u.k),ac=listo?'#565967':TEMAS[u.k].cinta[0],os=oscuro[ac]||(listo?'#33353E':'#8C8E9A'),b=u.b/2,f=lim(u.f,0,1.2),bo=-u.h; // bo: dónde queda el borde, en coordenadas de la etiqueta
  c.save();c.globalAlpha=u.a;
  // El borde del globo se enciende donde está cada etiqueta, más al enfocarla
  const mitad=b*(.42+.4*f)/globo.r;c.beginPath();c.arc(globo.x,globo.y,globo.r,globo.g+u.d-mitad,globo.g+u.d+mitad);c.lineCap='butt';c.lineWidth=3.5+4*f;c.strokeStyle=ac;c.stroke();
  c.translate(u.x,u.y);c.rotate(u.giro);c.scale(u.e,u.e);
  const forma=(pts,col,dx=0,dy=0)=>{c.beginPath();pts.forEach(([x,y])=>c.lineTo(x+dx,y+dy));c.closePath();c.fillStyle=col;c.fill();if(u.apaga){c.fillStyle=`rgba(0,0,0,${u.apaga})`;c.fill()}};
  const y=b*.36,fin=bo-62,o=Math.sin(u.d*40+avance*.02)*2,baja=5+2*f,cinta=[[3,-y],[0,y],[bo-4,y+1],[fin,y+3+o],[fin+13,o+1],[fin,-y+1+o],[bo-4,-y-1]];
  forma([[-3,-y-6],[11,-y-6],[8,y+6],[-6,y+6]],'#F4F4F6');forma([[0,-y-3],[8,-y-3],[5,y+3],[-3,y+3]],'#000');
  forma(cinta,os,Math.sin(u.giro)*baja,Math.cos(u.giro)*baja); // la sombra siempre cae hacia abajo de la pantalla
  forma(cinta,ac);c.restore()}}

/* ---------- Fondo: la luna ---------- */
// Estrellas y polvo al fondo y, delante, una luna gigante. En reposo es una imagen fija; al enfocar una etiqueta se eclipsa y se
// llena con el océano de ese mundo. Lo caro solo se dibuja mientras hay una etiqueta enfocada o se abre un mazo.
const camara={y:0,vy:0};
// Luna gigante: imagen fija con trama de puntos. Al enfocar, un disco negro la eclipsa y su borde se enciende en el color de la etiqueta
const RL=222;let lunaImg=null;
function hazLuna(){if(lunaImg)return lunaImg;const e=document.createElement('canvas'),z=RL*2+8;e.width=e.height=z*2;const x=e.getContext('2d');x.scale(2,2);x.translate(z/2,z/2);x.beginPath();x.arc(0,0,RL,0,TAU);x.clip();x.fillStyle='#15171D';x.fillRect(-RL,-RL,z,z);
 const crater=[[-70,-90,46],[60,-30,30],[96,86,52],[-40,60,62],[10,-150,24],[-140,10,28],[40,160,26],[150,-60,34],[-96,140,22]];
 x.fillStyle='#0E0F14';for(const [a,b,r] of crater){x.beginPath();x.arc(a,b,r,0,TAU);x.fill()}
 x.fillStyle='#4A4D59';const P=9;for(let i=-32;i<=32;i++)for(let j=-32;j<=32;j++){const X=(i+(j&1)/2)*P,Y=j*P*.87,d=Math.hypot(X,Y)/RL;if(d>1.02)continue;let luz=(X*.74-Y*.67)/RL+.12-(1-d)*.1;for(const [a,b,r] of crater){const q=Math.hypot(X-a,Y-b)/r;if(q<1)luz*=.5;else if(q<1.18&&X-a<Y-b)luz+=.16}if(luz<=0)continue;x.beginPath();x.arc(X,Y,Math.min(5.4,luz*6.4),0,TAU);x.fill()}
 x.strokeStyle='#8C8E9A';x.lineWidth=3;x.beginPath();x.arc(0,0,RL-1.5,-1.7,.25);x.stroke();return lunaImg=e}
// Océanos: suben al enfocar y se vacían al soltar. fo: fondo · on: ola de atrás · cr: cresta · ad: adorno
const MAR={ai:{fo:['#0B1C7A','#050A34'],on:'#0A1458',cr:'#59C8FF',ad:'#2A4BE0'},dev:{fo:['#0C3A44','#03141A'],on:'#08272F',cr:'#CFF5C4',ad:'#B08F14'},sec:{fo:['#5A0412','#1A0207'],on:'#33030C',cr:'#FF4A5E',ad:'#B30A24'},otro:{fo:['#2A2C34','#0B0C0F'],on:'#1B1D24',cr:'#D5D6DD',ad:'#6A6D7B'}};
function mar(k,g,t,X,Y,R,alfa){const M=MAR[k],nivel=Y+R-g*R*1.62,ola=(x,d)=>nivel+d+Math.sin(x*.026+t*.95+d)*7+Math.sin(x*.055-t*.7+d*.5)*3.5,llena=(d,col)=>{c.beginPath();for(let x=X-R-6;x<=X+R+6;x+=6)c.lineTo(x,ola(x,d));c.lineTo(X+R+6,Y+R+6);c.lineTo(X-R-6,Y+R+6);c.closePath();c.fillStyle=col;c.fill()};
 c.globalAlpha=alfa;llena(-15,M.on);const f=c.createLinearGradient(0,nivel,0,Y+R);f.addColorStop(0,M.fo[0]);f.addColorStop(1,M.fo[1]);llena(0,f);
 c.save();c.beginPath();for(let x=X-R-6;x<=X+R+6;x+=6)c.lineTo(x,ola(x,3));c.lineTo(X+R+6,Y+R+6);c.lineTo(X-R-6,Y+R+6);c.closePath();c.clip();
 const alto2=R*1.62+30;
 if(k==='ai')for(let i=0;i<26;i++){const r=[5,11,3.5,7,15,4,9][i%7],v=(t*(13+i%5*5)+i*67)%alto2,x=X-R+((i*83.7)%(R*2))+Math.sin(t*.8+i)*7,y=Y+R+14-v;c.globalAlpha=alfa*.75;c.fillStyle=M.ad;c.beginPath();c.arc(x,y,r,0,TAU);c.fill();c.globalAlpha=alfa*.55;c.fillStyle='#0B1C7A';c.beginPath();c.arc(x-r*.12,y+r*.12,r*.74,0,TAU);c.fill();c.globalAlpha=alfa*.7;c.fillStyle=M.cr;c.beginPath();c.arc(x+r*.38,y-r*.42,r*.17+.4,0,TAU);c.fill()}
 else if(k==='dev')for(let i=0;i<30;i++){const r=[5,11,4,7,14,3.5,8][i%7],v=(t*(9+i%5*3.4)+i*59)%alto2,x=X-R+((i*97.3)%(R*2))+Math.sin(t*.5+i*1.3)*10,y=Y+R+14-v;c.globalAlpha=alfa*(i%3?.85:.5);c.fillStyle=i%3?M.ad:'#6B5708';estrella(x,y,r,t*(i%2?.4:-.32)+i)}
 else if(k==='sec'){const P=25,pt=(x,y)=>[x+Math.sin(y*.026+t*1.05)*9,y+Math.sin(x*.024+t*.85)*10],radio=(t*95)%(R*2.6),lin=[[],[]];
  for(let y=Y-R-P;y<Y+R+P;y+=P)for(let x=X-R-P;x<X+R+P;x+=P){const luz=Math.abs(Math.hypot(x-X-R*.55,y-Y-R*.7)-radio)<20?1:0;lin[luz].push([pt(x,y),pt(x+P,y+P)],[pt(x+P,y),pt(x,y+P)])}
  for(const q of [0,1]){c.beginPath();for(const [a,b] of lin[q]){c.moveTo(...a);c.lineTo(...b)}c.strokeStyle=q?M.cr:M.ad;c.lineWidth=q?2.2:1.4;c.globalAlpha=alfa*(q?.75:.62);c.stroke()}}
 else for(let i=1;i<9;i++){c.beginPath();for(let x=X-R;x<=X+R;x+=8)c.lineTo(x,ola(x,i*30));c.globalAlpha=alfa*.6;c.strokeStyle=M.ad;c.lineWidth=1.4;c.stroke()}
 c.restore();
 c.globalAlpha=alfa*.75;c.strokeStyle=M.cr;c.lineWidth=1.8;c.beginPath();for(let x=X-R-6;x<=X+R+6;x+=6)c.lineTo(x,ola(x,0));c.stroke()}
function luna(t,alfa){if(alfa<=0)return;c.save();const l=activos(),todo=lim(l.reduce((s,k)=>s+Math.max(0,ets[k].g),0),0,1),k0=mez(1,1.25,w),X=mez(280,300,w)+par*.2,Y=mez(398,250,w)-camara.y*7,z=(RL*2+8)*k0;
 const color=k=>quedan(k)?TEMAS[k].cinta[0]:'#8C8E9A';
 // Corona por detrás: halo de puntos que se achican al alejarse
 for(const k of l){const g=lim(ets[k].g,0,1);if(g<.02)continue;c.fillStyle=color(k);for(let a=0;a<4;a++){c.globalAlpha=alfa*g*(.85-a*.17);const R=(RL+9+a*11*g)*k0,n=96;c.beginPath();for(let i=0;i<n;i++){const q=(i+(a&1)/2)*TAU/n,x=X+R*Math.cos(q),y=Y+R*Math.sin(q),r=(4.4-a*1.05)*(.75+.25*Math.sin(i*1.7));c.moveTo(x+r,y);c.arc(x,y,r,0,TAU)}c.fill()}}
 c.globalAlpha=alfa;c.drawImage(hazLuna(),X-z/2,Y-z/2,z,z);
 if(todo>.01){c.save();c.beginPath();c.arc(X,Y,RL*k0,0,TAU);c.clip();c.fillStyle='#030305';c.beginPath();c.arc(X+(1-todo)*RL*2.05,Y-(1-todo)*RL*.7,RL*k0*1.01,0,TAU);c.fill();c.clip();
  // Al pasar de una etiqueta a otra, un océano cubre al anterior
  for(const k of [...l].sort((a,b)=>ets[a].g-ets[b].g)){const g=lim(ets[k].g,0,1.06);if(g>.02)mar(!quedan(k)||!MAR[k]?'otro':k,g,t,X,Y,RL*k0,alfa*lim(g*2.2,0,1))}c.restore()}
 for(const k of l){const g=lim(ets[k].g,0,1);if(g<.02)continue;c.strokeStyle=color(k);for(const [a,b] of [[16,.16],[8,.3],[3,1]]){c.lineWidth=a;c.globalAlpha=alfa*g*b;c.beginPath();c.arc(X,Y,RL*k0,0,TAU);c.stroke()}}
 c.restore()}
// Estrellas tenues y quietas en tres profundidades. Muy de vez en cuando una parpadea: hay un destello cada dos segundos, más o menos
function estrellas(t,alfa){c.save();c.globalAlpha=alfa;for(let i=0;i<170;i++){const prof=i%3,x=((i*97.3-t*(.4+prof*.5))%(W+20)+W+20)%(W+20)-10,y=((i*173.9+rollo.v*(.05+prof*.06))%H+H)%H-camara.y*(1.5+prof*1.8),z=.9+prof*.5;
  c.globalAlpha=alfa*(.16+.13*prof);c.fillStyle='#fff';c.fillRect(x-z/2,y-z/2,z,z);if(i%12)continue;
  const s=(t+i*5.7)%(22+i%5*4);if(s>1.1)continue;const k=Math.sin(s/1.1*Math.PI),l=2+5*k;c.globalAlpha=alfa*k*.9;c.beginPath();for(let q=0;q<8;q++){const a=q*TAU/8,d=q%2?.9:l;c.lineTo(x+d*Math.cos(a),y+d*Math.sin(a))}c.closePath();c.fill()}c.restore()}
function polvo(t,alfa){c.save();for(let i=0;i<13;i++){const v=9+i%4*4,x=((i*131.7-t*v)%(W+60)+W+60)%(W+60)-30,y=((i*211.3+t*v*.35+rollo.v*.5)%(H+40)+H+40)%(H+40)-20-camara.y*17,r=1.4+i%3*.9;c.globalAlpha=alfa*(.13+.05*(i%3));c.fillStyle='#C9D3FF';c.beginPath();c.arc(x,y,r,0,TAU);c.fill()}c.restore()}

/* ---------- Enfocar y elegir ---------- */
// Ratón: enfoca al pasar. Dedo: enfoca al presionar, se puede correr a otra etiqueta y se elige al soltar; soltar fuera cancela.
// Con más de cinco, mover el dedo antes de 180 ms recorre la cadena
const bajo=v=>document.elementFromPoint(v.clientX,v.clientY)?.closest?.('.et')?.dataset.e||null;
function enfoca(k,vibra){if(k===foco)return;foco=k;if(k&&vibra)navigator.vibrate?.(8)}
function elige(k){if(p>0||n!=='neu')return;navigator.vibrate?.(14);cambia(k,{x:192,y:690,mazo:0})}
let ded=null;
main.addEventListener('pointerdown',v=>{const k=v.target.closest?.('.et')?.dataset.e;if(p>0||ded)return;
 if(!k){// Tocar el globo a la izquierda hace caer una estrella ahí
  if(n==='neu'&&pantalla==='inicio'&&w<.05){const z=main.getBoundingClientRect(),x=v.clientX-z.x-globo.x,y=v.clientY-z.y-globo.y;if(Math.hypot(x,y)<globo.r+14&&v.clientY-z.y>150&&v.clientY-z.y<690){cae(lim((Math.atan2(y,x)/.74+.5)*340+24,0,384));lluvia.at(-1).s=.4}}return}
 v.target.releasePointerCapture?.(v.pointerId);ded={id:v.pointerId,y:v.clientY,x:v.clientX,t:v.timeStamp,r:rollo.v,modo:'',m:[]};rollo.vv=0;enfoca(k,false)});
addEventListener('pointermove',v=>{
 if(!ded){if(v.pointerType==='mouse'&&!v.buttons&&p===0&&n==='neu'&&!fuera.meta)enfoca(bajo(v),false);return}
 if(ded.id!==v.pointerId)return;const dy=v.clientY-ded.y;
 if(!ded.modo){if(v.timeStamp-ded.t>180)ded.modo='elige';else if(Math.hypot(v.clientX-ded.x,dy)>9)ded.modo=tope()?'rueda':'elige'}
 if(ded.modo==='elige')enfoca(bajo(v),true);
 if(ded.modo==='rueda'){enfoca(null);rollo.dedo=true;const z=ded.r+dy,b=lim(z,-tope(),0);rollo.v=b+(z-b)*.3;ded.m.push([v.timeStamp,rollo.v]);if(ded.m.length>5)ded.m.shift()}});
const alza0=v=>{if(ded?.id!==v.pointerId)return;const d=ded;ded=null;rollo.dedo=false;
 if(d.modo==='rueda'){if(d.m.length>1&&!quieta(d.m,v.timeStamp)){const [a,z]=[d.m[0],d.m.at(-1)];rollo.vv=(z[1]-a[1])/Math.max(8,z[0]-a[0])*1000}return}
 const k=foco;if(v.type==='pointerup'&&k&&bajo(v)===k)elige(k);else enfoca(null)};
addEventListener('pointerup',alza0);addEventListener('pointercancel',alza0);
main.addEventListener('wheel',v=>{if(p===0&&n==='neu'&&tope()){v.preventDefault();rollo.v=lim(rollo.v-v.deltaY*.6,-tope(),0)}},{passive:false});
main.addEventListener('contextmenu',v=>v.target.closest('.et')&&v.preventDefault()); // presionar largo no abre el menú
document.documentElement.addEventListener('pointerleave',()=>!ded&&enfoca(null));
for(const k in ets){const e=ets[k].e;e.onclick=v=>{if(!v.detail)elige(k)};e.onfocus=()=>{if(e.matches(':focus-visible')&&!ded){aLaVista(k);enfoca(k)}};e.onblur=()=>{if(foco===k&&!ded)enfoca(null)}}

/* ---------- Controles del prototipo ---------- */
function cuantos(c){ordenNl.forEach((k,i)=>i<c?apagados.delete(k):apagados.add(k));rollo.v=rollo.vv=0;marca2();textos();cuenta()}
main.classList.add('globoIzq');
function marca2(){const N=activos().length;document.querySelectorAll('.prueba button').forEach(b=>b.setAttribute('aria-pressed',b.dataset.v===''+N))}
if(q.get('nl')==='8'&&!q.get('limpio')){const b=document.createElement('nav');b.className='prueba';b.setAttribute('aria-label','Controles del prototipo');b.innerHTML=[3,5,8].map(c=>`<button data-v="${c}">${c} newsletters</button>`).join('');main.before(b);
 b.onclick=v=>{const d=v.target.dataset;if(!d.v)return;if(pantalla!=='inicio')irA('inicio');else if(n!=='neu')$('.ini').click();cuantos(+d.v)};cuantos(3)}
textos();foco=ets[q.get('foco')]?q.get('foco'):null;if(n!=='neu'||fin||pantalla!=='inicio'){fuera.v=fuera.meta=1}else if(!quieto)fuera.v=1;
}
