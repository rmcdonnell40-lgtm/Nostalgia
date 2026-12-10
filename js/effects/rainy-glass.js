(()=>{
'use strict';
const scene=document.getElementById('scene'),c=document.getElementById('glassRainFX'),ctx=c.getContext('2d');if(!ctx)return;
const W=c.width,H=c.height, reduced=matchMedia('(prefers-reduced-motion: reduce)');
let raf=0,last=0,drawTime=0;
const rnd=(a,b)=>a+Math.random()*(b-a);
// Concentrate moving drops on the glass, never on the television or bezel.
const tv={x:143,y:83,w:714,h:386};
function drop(kind,initial){const long=kind===1;const x=Math.random()<.64?(Math.random()<.5?rnd(0,tv.x):rnd(tv.x+tv.w,W)):rnd(0,W);return {kind,x,y:initial?rnd(-50,H):rnd(-160,-8),r:long?rnd(.9,2.2):rnd(.6,2.4),length:long?rnd(22,115):rnd(4,23),speed:long?rnd(35,112):rnd(46,157),alpha:rnd(.30,.82),phase:rnd(0,6.28),drift:rnd(.15,2.6)};}
const drops=Array.from({length:310},(_,i)=>drop(i<95?1:0,true));
function paint(t,dt){ctx.clearRect(0,0,W,H);ctx.save();ctx.beginPath();ctx.rect(0,0,W,H);ctx.rect(tv.x,tv.y,tv.w,tv.h);ctx.clip('evenodd');const night=scene.classList.contains('rain-night');
for(let i=0;i<drops.length;i++){let d=drops[i];d.y+=dt*d.speed*(.82+.18*Math.sin(t*.0015+d.phase));if(d.y-d.length>H+12){d=drops[i]=drop(d.kind,false);}const x=d.x+Math.sin(d.y*.025+d.phase)*d.drift,y=d.y,L=d.length,r=d.r,a=d.alpha*(night?.85:1);
// A dark refracted edge, a thin highlight and a rounded water bead at the lower end.
const trail=ctx.createLinearGradient(x,y-L,x,y);trail.addColorStop(0,'rgba(140,190,215,0)');trail.addColorStop(.68,`rgba(12,35,49,${a*.48})`);trail.addColorStop(1,`rgba(9,25,35,${a*.8})`);ctx.lineCap='round';ctx.strokeStyle=trail;ctx.lineWidth=r*1.65;ctx.beginPath();ctx.moveTo(x,y-L);ctx.quadraticCurveTo(x+d.drift*.7,y-L*.5,x,y);ctx.stroke();
const hi=ctx.createLinearGradient(x,y-L,x,y);hi.addColorStop(0,'rgba(210,240,255,0)');hi.addColorStop(.7,`rgba(205,235,250,${a*.32})`);hi.addColorStop(1,`rgba(228,248,255,${a*.77})`);ctx.strokeStyle=hi;ctx.lineWidth=Math.max(.45,r*.55);ctx.beginPath();ctx.moveTo(x-r*.65,y-L);ctx.quadraticCurveTo(x+d.drift*.7-r*.65,y-L*.5,x-r*.65,y);ctx.stroke();
ctx.fillStyle=`rgba(7,23,34,${a*.65})`;ctx.beginPath();ctx.ellipse(x,y,r*1.15,r*1.7,0,0,Math.PI*2);ctx.fill();ctx.fillStyle=`rgba(170,211,231,${a*.50})`;ctx.beginPath();ctx.ellipse(x+.2,y+.4,r*.84,r*1.27,0,0,Math.PI*2);ctx.fill();ctx.fillStyle=`rgba(240,251,255,${a*.86})`;ctx.beginPath();ctx.ellipse(x-r*.40,y-r*.55,Math.max(.35,r*.34),Math.max(.4,r*.6),-.25,0,Math.PI*2);ctx.fill();}
ctx.restore();}
function visible(){return !c.hidden&&scene.classList.contains('rainglass')&&!document.hidden;}
function loop(t){raf=0;if(!visible())return;if(!last)last=t;if(t-drawTime>=32){paint(t,Math.min(.07,(t-last)/1000));last=t;drawTime=t;}if(!reduced.matches)raf=requestAnimationFrame(loop);}
function sync(){if(visible()){if(reduced.matches){if(raf)cancelAnimationFrame(raf);raf=0;paint(0,0);}else if(!raf){last=0;drawTime=0;raf=requestAnimationFrame(loop);}}else{if(raf)cancelAnimationFrame(raf);raf=0;last=0;}}
new MutationObserver(sync).observe(c,{attributes:true,attributeFilter:['hidden']});new MutationObserver(sync).observe(scene,{attributes:true,attributeFilter:['class']});document.addEventListener('visibilitychange',sync);if(reduced.addEventListener)reduced.addEventListener('change',sync);sync();
})();