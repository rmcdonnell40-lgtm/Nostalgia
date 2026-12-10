
(()=>{'use strict';
const c=document.getElementById('snowlyFX'),ctx=c.getContext('2d'),scene=document.getElementById('scene'),thumb=document.getElementById('snowlyThumb');
const W=c.width,H=c.height, reduced=matchMedia('(prefers-reduced-motion:reduce)');
// The original artwork is 1648:928 in design coordinates; pane masks exclude mullions, furnishings and TV.
const panes=[[[109,134],[203,186],[203,534],[119,535]],[[214,194],[252,219],[252,507],[216,507]],[[264,227],[318,254],[318,502],[264,502]],[[1310,253],[1364,222],[1364,518],[1310,505]],[[1377,217],[1431,188],[1431,538],[1377,532]],[[1444,180],[1547,126],[1547,477],[1460,477],[1460,536],[1444,536]],[[112,123],[225,0],[269,0],[209,169]],[[223,177],[286,0],[453,0],[335,187],[274,214]],[[355,179],[478,0],[639,0],[469,179]],[[485,177],[653,0],[811,0],[811,177]],[[828,0],[981,0],[1174,177],[828,177]],[[1004,0],[1161,0],[1295,179],[1196,179]],[[1184,0],[1356,0],[1433,171],[1366,212],[1314,187]],[[1377,0],[1440,0],[1545,114],[1447,167]]];
const sky=[[[360,175],[481,0],[639,0],[468,175]],[[489,172],[654,0],[811,0],[811,172]],[[829,0],[981,0],[1119,125],[1020,112],[962,153],[829,172]],[[1008,0],[1159,0],[1290,173],[1210,160],[1130,113]],[[1190,0],[1353,0],[1426,168],[1368,205],[1318,178]]];
function path(polys){const p=new Path2D();for(const poly of polys){p.moveTo(poly[0][0]/2,poly[0][1]/2);for(const [x,y] of poly.slice(1))p.lineTo(x/2,y/2);p.closePath()}return p}
const windows=path(panes),auroraPath=path(sky);
const base=document.createElement('canvas'),warped=document.createElement('canvas'),mask=document.createElement('canvas');for(const a of [base,warped,mask]){a.width=W;a.height=H}const bx=base.getContext('2d'),wx=warped.getContext('2d'),mx=mask.getContext('2d');
// Feather the edges of the moving sky so the glass frames and mountain silhouettes stay fixed.
mx.filter='blur(2px)';mx.fillStyle='white';mx.fill(auroraPath);mx.filter='none';mx.globalCompositeOperation='destination-in';mx.fill(auroraPath);mx.globalCompositeOperation='source-over';
let ready=false;function prepare(){if(thumb.complete&&thumb.naturalWidth){bx.drawImage(thumb,0,0,W,H);ready=true}}thumb.addEventListener('load',prepare);prepare();
const rand=(a,b)=>a+Math.random()*(b-a);
const flakes=Array.from({length:740},()=>({x:rand(0,W),y:rand(0,305),r:rand(.32,1.42),speed:rand(11,55),wind:rand(5,22),a:rand(.22,.87),phase:rand(0,6.28)}));
let last=0,elapsed=0;
function frame(ms){requestAnimationFrame(frame);if(c.hidden||!scene.classList.contains('snowly')||document.hidden||reduced.matches){last=0;return}if(last&&ms-last<33)return;const dt=last?Math.min(.075,(ms-last)/1000):.033;last=ms;elapsed+=dt;const t=elapsed;ctx.clearRect(0,0,W,H);
if(ready){wx.clearRect(0,0,W,H);for(let y=0;y<112;y+=2){const dx=5*Math.sin(y*.071+t*.40)+2.7*Math.sin(y*.15-t*.28),sy=Math.max(0,Math.min(H-2,y+2.2*Math.sin(y*.047+t*.29)));wx.drawImage(base,0,sy,W,2,dx,y,W,2)}wx.globalCompositeOperation='destination-in';wx.drawImage(mask,0,0);wx.globalCompositeOperation='source-over';ctx.globalAlpha=.89;ctx.drawImage(warped,0,0);ctx.globalAlpha=1;ctx.save();ctx.clip(auroraPath);ctx.globalCompositeOperation='screen';const g=ctx.createRadialGradient(W*(.48+.12*Math.sin(t*.21)),35,0,W*(.48+.12*Math.sin(t*.21)),35,155);g.addColorStop(0,`rgba(33,236,155,${.055+.036*Math.sin(t*.52)})`);g.addColorStop(.6,'rgba(90,65,230,.035)');g.addColorStop(1,'rgba(0,0,0,0)');ctx.fillStyle=g;ctx.fillRect(0,0,W,112);ctx.restore()}
ctx.save();ctx.clip(windows);for(const f of flakes){f.y+=f.speed*dt;f.x+=(f.wind+7*Math.sin(t*.7+f.phase))*dt;if(f.y>305){f.y=-4;f.x=rand(0,W)}if(f.x>W+4)f.x=-4;ctx.fillStyle=`rgba(226,239,255,${f.a})`;ctx.beginPath();ctx.ellipse(f.x,f.y,f.r*.72,f.r,0,0,Math.PI*2);ctx.fill()}ctx.restore();}
requestAnimationFrame(frame);
})();