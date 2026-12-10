(()=>{'use strict';
const c=document.getElementById('zenFX'),ctx=c.getContext('2d'),scene=document.getElementById('scene'),art=document.getElementById('zenThumb'),reduced=matchMedia('(prefers-reduced-motion:reduce)');
const rand=(a,b)=>a+Math.random()*(b-a),W=c.width,H=c.height;
function poly(points){const p=new Path2D();p.moveTo(...points[0]);for(const q of points.slice(1))p.lineTo(...q);p.closePath();return p}
// Match the waterfall silhouette and keep rock edges stationary.
const fall=poly([[707,247],[716,244],[730,245],[731,253],[729,269],[731,281],[736,291],[744,296],[737,301],[708,301],[699,298],[704,289],[705,274]]);
const pond=poly([[659,300],[704,299],[745,301],[769,306],[773,327],[763,349],[680,355],[680,333],[659,329]]);
const texture=document.createElement('canvas');texture.width=44;texture.height=58;const tx=texture.getContext('2d');let ready=false;
function prepare(){if(art.naturalWidth){tx.drawImage(art,697/836*art.naturalWidth,244/470*art.naturalHeight,44/836*art.naturalWidth,58/470*art.naturalHeight,0,0,44,58);ready=true}}art.addEventListener('load',prepare);prepare();
const drops=Array.from({length:48},()=>({x:rand(707,731),y:rand(245,300),speed:rand(45,125),len:rand(3,14),a:rand(.12,.47),w:rand(.35,1.05)}));
const petals=Array.from({length:32},()=>({x:rand(0,210),y:rand(-60,H),speed:rand(9,25),drift:rand(4,13),r:rand(1.5,3.8),phase:rand(0,6.28),a:rand(.45,.88)}));
let last=0,t=0;function frame(ms){requestAnimationFrame(frame);if(c.hidden||!scene.classList.contains('zen')||document.hidden||reduced.matches){last=0;return}if(last&&ms-last<32)return;const dt=last?Math.min(.07,(ms-last)/1000):.033;last=ms;t+=dt;ctx.clearRect(0,0,W,H);
ctx.save();ctx.clip(fall);
// Two downward-scrolling texture layers crossfade at their loop points.
if(ready){ctx.globalAlpha=.50;for(let k=0;k<2;k++){const phase=(t*23+k*29)%58;ctx.globalAlpha=.38*Math.sin(Math.PI*phase/58);ctx.drawImage(texture,697,244+phase,44,58);ctx.drawImage(texture,697,244+phase-58,44,58)}ctx.globalAlpha=1;}
for(const d of drops){d.y+=d.speed*dt;if(d.y>302){d.y=244-rand(0,10);d.x=rand(707,731)}const x=d.x+Math.sin(t*4+d.x)*.55,g=ctx.createLinearGradient(x,d.y-d.len,x,d.y);g.addColorStop(0,'rgba(205,226,244,0)');g.addColorStop(1,`rgba(223,238,255,${d.a})`);ctx.strokeStyle=g;ctx.lineWidth=d.w;ctx.beginPath();ctx.moveTo(x,d.y-d.len);ctx.lineTo(x-.45,d.y);ctx.stroke()}ctx.restore();
ctx.save();ctx.clip(pond);for(let i=0;i<5;i++){const p=(t*.62+i*.20)%1;ctx.strokeStyle=`rgba(190,218,239,${.15*(1-p)})`;ctx.lineWidth=.65;ctx.beginPath();ctx.ellipse(720,300+p*12,4+p*29,1+p*5,0,0,Math.PI*2);ctx.stroke()}const mist=ctx.createRadialGradient(720,298,0,720,298,17);mist.addColorStop(0,`rgba(205,228,245,${.16+.04*Math.sin(t*5)})`);mist.addColorStop(1,'rgba(205,228,245,0)');ctx.fillStyle=mist;ctx.fillRect(701,292,40,15);ctx.restore();
for(const p of petals){p.y+=p.speed*dt;p.x+=(p.drift+8*Math.sin(t*.9+p.phase))*dt;if(p.y>H+8||p.x>W+8){p.y=-8;p.x=rand(-35,220);if(Math.random()<.19)p.x=rand(655,800)}if(p.x>199&&p.x<630&&p.y>66&&p.y<290)continue;ctx.save();ctx.translate(p.x,p.y);ctx.rotate(p.phase+t*.65+Math.sin(t+p.phase));ctx.scale(1,.45+.5*Math.abs(Math.cos(t*1.1+p.phase)));ctx.globalAlpha=p.a;ctx.fillStyle='#edafc4';ctx.beginPath();ctx.moveTo(-p.r,0);ctx.quadraticCurveTo(-p.r*.6,-p.r,p.r,0);ctx.quadraticCurveTo(p.r*.25,p.r,-p.r,0);ctx.fill();ctx.restore()} }requestAnimationFrame(frame);
})();