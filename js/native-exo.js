/* V27.1: keep native video visible beside the options drawer. */
(()=>{
'use strict';
const bridge=window.NostalgiaExo;if(!bridge||typeof bridge.postMessage!=='function')return;
const $=id=>document.getElementById(id),scene=$('scene'),screen=$('screen'),v=$('video');
if(!scene||!screen||!v)return;
const send=(action,data={})=>{try{bridge.postMessage(JSON.stringify({action,...data}));}catch{}};
let active=false,dragging=false,timer=0,lastRect='',name='';
const settings=$('settings'),settingsHome=settings.parentNode,settingsNext=settings.nextSibling;
const style=document.createElement('style');style.textContent=`
#exoDock{position:fixed;z-index:100000;left:8px;right:8px;bottom:8px;background:#10121af5;color:#eaeaf4;border:1px solid #77778970;border-radius:10px;padding:6px 8px;display:flex;flex-wrap:wrap;gap:6px;align-items:center;font:12px system-ui,sans-serif}
#exoDock[hidden]{display:none!important}
#exoDock button,#exoDock select{background:#252a3b;color:#fff;border:1px solid #59607a;border-radius:6px;padding:6px;min-height:32px;font:inherit}
#exoDock input{min-width:35px;accent-color:#b8abff}
#exoSeek{flex:1 1 95px}#exoVolume{width:60px}#exoName{flex:1 1 100px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;min-width:0}#exoInfo{color:#b8abff;font-size:11px}
body.exo-active #controls,body.exo-active #normalNav,body.exo-active #empty,body.exo-active #radioDisplay,body.exo-active #pauseFlash{display:none!important}
body.exo-active #video{visibility:hidden!important}
body.exo-active #scene #top{opacity:1!important;pointer-events:auto!important}
body.exo-active #settings{position:fixed!important;right:8px!important;left:auto!important;top:8px!important;width:min(310px,38vw)!important;max-height:calc(100dvh - 100px)!important;box-sizing:border-box;z-index:100001!important;background:#151322fa;overflow:auto;transform:none!important;}
body.exo-active #settings[hidden]{display:none!important}
#exoDone{width:100%;margin-bottom:7px;min-height:32px;}
#exoDone[hidden]{display:none!important}
body.exo-active #settings .dynamicSetting,body.exo-active #settings #dynamicStatus,body.exo-active #settings label:has(#effect){display:none!important}
`;document.head.append(style);
const dock=document.createElement('div');dock.id='exoDock';dock.hidden=true;
dock.innerHTML='<span id="exoInfo">ANDROID PLAYER</span><span id="exoName"></span><button id="exoPick">Open</button><button id="exoRooms">Rooms</button><button id="exoOptions">Options</button><select id="exoAspect" aria-label="Video aspect ratio"><option value="fit">Fit</option><option value="fill">Fill / crop</option><option value="stretch">Stretch</option></select><button id="exoClose">Exit</button><button id="exoToggle" aria-label="Play or pause">▶</button><button id="exoBack">−10</button><button id="exoForward">+10</button><input id="exoSeek" type="range" min="0" max="1000" value="0" aria-label="Seek"><span id="exoTime">0:00 / 0:00</span><input id="exoVolume" type="range" min="0" max="100" value="100" aria-label="Volume"><span id="exoState"></span>';
document.body.append(dock);
const done=document.createElement('button');done.id='exoDone';done.className='btn';done.type='button';done.textContent='Done — return to video';done.hidden=true;done.onclick=()=>{$('gear').click();geometry();};settings.prepend(done);
function restoreSettings(){if(settings.parentNode!==settingsHome)settingsHome.insertBefore(settings,settingsNext);settings.style.removeProperty('max-height');done.hidden=true;}
function pick(){send('pick');}
for(const parent of [$('mediaMain')?.querySelector('.mediaActions'),$('normalNav')]){if(!parent)continue;const b=document.createElement('button');b.type='button';b.className='btn';b.textContent='▶ Android player (test)';b.onclick=pick;parent.append(b);}
function visible(e){return !!e&&!e.hidden&&getComputedStyle(e).display!=='none'&&getComputedStyle(e).visibility!=='hidden'&&e.getBoundingClientRect().height>0;}
function geometry(){
 if(!active)return;
 const fullMenu=['themes','mediaPanel'].some(id=>visible($(id)));
 const options=visible(settings);
 dock.hidden=fullMenu;
 if(options&&!fullMenu){settings.style.setProperty('max-height',Math.max(80,dock.getBoundingClientRect().top-16)+'px','important');}
 const r=screen.getBoundingClientRect();
 let x=Math.max(0,r.left),y=Math.max(0,r.top),right=Math.min(innerWidth,r.right),bottom=Math.min(innerHeight,r.bottom);
 if(!scene.classList.contains('standard')){const i=Math.min(r.width,r.height)*.012;x+=i;y+=i;right-=i;bottom-=i;}else{const t=$('top')?.getBoundingClientRect();if(t)y=Math.max(y,t.bottom+4);}
 if(!dock.hidden)bottom=Math.min(bottom,dock.getBoundingClientRect().top-3);
 // A right-hand options drawer must never blank the video. Pick the largest
 // unobstructed rectangle within the screen, retaining the same decoder/texture.
 if(options&&!fullMenu){
   const p=settings.getBoundingClientRect();
   if(p.left<right&&p.right>x&&p.top<bottom&&p.bottom>y){
     const gap=5;
     const candidates=[
       {x,y,right:Math.min(right,p.left-gap),bottom},
       {x:Math.max(x,p.right+gap),y,right,bottom},
       {x,y,right,bottom:Math.min(bottom,p.top-gap)},
       {x,y:Math.max(y,p.bottom+gap),right,bottom}
     ].filter(c=>c.right-c.x>=24&&c.bottom-c.y>=24);
     candidates.sort((a,b)=>(b.right-b.x)*(b.bottom-b.y)-(a.right-a.x)*(a.bottom-a.y));
     if(candidates.length){({x,y,right,bottom}=candidates[0]);}
     else{
       // Extremely narrow room: show a temporary preview beside the drawer.
       x=8;y=Math.max(8,$('top')?.getBoundingClientRect().bottom||8);
       right=Math.max(x,Math.min(innerWidth,p.left-gap));
       bottom=Math.min(innerHeight,dock.getBoundingClientRect().top-4);
     }
   }
 }
 const d={x,y,width:Math.max(0,right-x),height:Math.max(0,bottom-y),viewportWidth:innerWidth,viewportHeight:innerHeight,aspect:$('exoAspect').value,visible:!fullMenu&&!document.hidden&&visible(screen)&&right-x>8&&bottom-y>8};
 const k=JSON.stringify(d);if(k!==lastRect){lastRect=k;send('rect',d);}
}
function leave(){if(!active)return;active=false;clearInterval(timer);dock.hidden=true;lastRect='';settings.hidden=true;$('gear').setAttribute('aria-expanded','false');restoreSettings();document.body.classList.remove('exo-active');}
function notice(s){const e=$('notice');if(!e)return;e.textContent=s;e.hidden=false;setTimeout(()=>{if(e.textContent===s)e.hidden=true;},5000);}
function fmt(ms){const n=Math.floor(Math.max(0,ms||0)/1000),h=Math.floor(n/3600),m=Math.floor(n%3600/60),s=String(n%60).padStart(2,'0');return h?h+':'+String(m).padStart(2,'0')+':'+s:m+':'+s;}
function aspect(mode){if(!['fit','fill','stretch'].includes(mode))mode='fit';$('exoAspect').value=mode;$('aspect').value=mode;lastRect='';geometry();}
window.NostalgiaExoEvent=d=>{
 if(d.type==='opened'){
  active=true;name=d.message||'Local media';v.pause();document.body.classList.add('exo-active');scene.classList.remove('hide-ui');
  document.body.append(settings);done.hidden=false;
  $('mediaPanel').hidden=true;$('settings').hidden=true;$('gear').setAttribute('aria-expanded','false');
  $('exoName').textContent=name;$('exoState').textContent='Opening';$('exoInfo').textContent='ANDROID PLAYER';$('exoVolume').value=100;
  $('exoAspect').value=$('aspect').value||'fit';dock.hidden=false;lastRect='';clearInterval(timer);timer=setInterval(geometry,100);geometry();
 }else if(d.type==='closed'){leave();}
 else if(d.type==='error'){notice(d.message||'Android playback failed.');}
 else if(d.type==='state'&&active){
  $('exoToggle').textContent=d.playing?'Ⅱ':'▶';$('exoTime').textContent=fmt(d.time)+' / '+fmt(d.length);$('exoState').textContent=d.state||'';
  $('exoInfo').textContent=d.width&&d.height?'ANDROID • '+d.width+'×'+d.height:'ANDROID PLAYER';
  if(d.codec)$('exoInfo').title=d.codec;
  const disabled=!d.seekable||!d.length;$('exoSeek').disabled=$('exoBack').disabled=$('exoForward').disabled=disabled;
  if(!dragging)$('exoSeek').value=d.length?Math.min(1000,Math.round(d.time/d.length*1000)):0;
 }
};
$('exoPick').onclick=pick;$('exoRooms').onclick=()=>{$('themeBack').click();geometry();};$('exoOptions').onclick=()=>{$('gear').click();geometry();};
$('exoClose').onclick=()=>{send('close');leave();};$('exoToggle').onclick=()=>send('toggle');$('exoBack').onclick=()=>send('skip',{ms:-10000});$('exoForward').onclick=()=>send('skip',{ms:10000});
$('exoAspect').onchange=()=>{aspect($('exoAspect').value);$('aspect').dispatchEvent(new Event('change'));};
$('aspect').addEventListener('change',()=>aspect($('aspect').value));
$('speed')?.addEventListener('change',()=>{if(active)send('speed',{value:Number($('speed').value)});});
$('exoSeek').addEventListener('input',()=>{dragging=true;});$('exoSeek').addEventListener('change',()=>{send('seek',{fraction:Number($('exoSeek').value)/1000});dragging=false;});
$('exoVolume').addEventListener('input',()=>send('volume',{value:Number($('exoVolume').value)}));
window.NostalgiaExoBeforeBrowserSource=()=>{if(active){send('close');leave();}};
window.NostalgiaExoCloseMenu=()=>{if(!active)return false;for(const [id,btn] of [['mediaPanel','closeMedia'],['themes','closeThemes'],['settings','gear']]){if(visible($(id))){$(btn).click();geometry();return true;}}return false;};
screen.addEventListener('click',e=>{if(active){e.stopImmediatePropagation();send('toggle');}},true);
document.addEventListener('keydown',e=>{if(!active||['INPUT','SELECT','BUTTON','TEXTAREA'].includes(e.target?.tagName))return;if(e.code==='Space'||e.key==='ArrowRight'||e.key==='ArrowLeft'){e.preventDefault();e.stopImmediatePropagation();if(e.code==='Space')send('toggle');else send('skip',{ms:e.key==='ArrowRight'?10000:-10000});}},true);
v.addEventListener('play',()=>{if(active)v.pause();});
document.addEventListener('visibilitychange',geometry);window.addEventListener('resize',geometry);
})();
