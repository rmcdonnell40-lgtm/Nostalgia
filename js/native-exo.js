/* V28.3: native options above a stable video surface. */
(()=>{
'use strict';
const bridge=window.NostalgiaExo;if(!bridge||typeof bridge.postMessage!=='function')return;
const $=id=>document.getElementById(id),scene=$('scene'),screen=$('screen'),v=$('video');
if(!scene||!screen||!v)return;
const send=(action,data={})=>{try{bridge.postMessage(JSON.stringify({action,...data}));}catch{}};
let active=false,dragging=false,timer=0,lastRect='',name='';
const settings=$('settings');
let nativeOptions=false;
const style=document.createElement('style');style.textContent=`
#exoDock{position:fixed;z-index:100000;left:8px;right:8px;bottom:8px;background:#10121af5;color:#eaeaf4;border:1px solid #77778970;border-radius:10px;padding:6px 8px;display:flex;flex-wrap:wrap;gap:6px;align-items:center;font:12px system-ui,sans-serif}
#exoDock[hidden]{display:none!important}
#exoDock button,#exoDock select{background:#252a3b;color:#fff;border:1px solid #59607a;border-radius:6px;padding:6px;min-height:32px;font:inherit}
#exoDock input{min-width:35px;accent-color:#b8abff}
#exoSeek{flex:1 1 95px}#exoVolume{width:60px}#exoName{flex:1 1 100px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;min-width:0}#exoInfo{color:#b8abff;font-size:11px}
body.exo-active #controls,body.exo-active #normalNav,body.exo-active #empty,body.exo-active #radioDisplay,body.exo-active #pauseFlash{display:none!important}
body.exo-active #video{visibility:hidden!important}
body.exo-active #scene #top{opacity:1!important;pointer-events:auto!important}
body.exo-active #screen,body.exo-active #screen *{-webkit-tap-highlight-color:transparent!important;user-select:none;-webkit-user-select:none;}
body.exo-active #screen:focus:not(:focus-visible){outline:none!important;}
`;document.head.append(style);
const dock=document.createElement('div');dock.id='exoDock';dock.hidden=true;
dock.innerHTML='<span id="exoInfo">ANDROID PLAYER</span><span id="exoName"></span><button id="exoPick">Open</button><button id="exoRooms">Rooms</button><button id="exoOptions">Options</button><select id="exoAspect" aria-label="Video aspect ratio"><option value="fit">Fit</option><option value="fill">Fill / crop</option><option value="stretch">Stretch</option></select><button id="exoClose">Exit</button><button id="exoToggle" aria-label="Play or pause">▶</button><button id="exoBack">−10</button><button id="exoForward">+10</button><input id="exoSeek" type="range" min="0" max="1000" value="0" aria-label="Seek"><span id="exoTime">0:00 / 0:00</span><input id="exoVolume" type="range" min="0" max="100" value="100" aria-label="Volume"><span id="exoState"></span>';
document.body.append(dock);
function pick(){send('pick');}
for(const parent of [$('mediaMain')?.querySelector('.mediaActions'),$('normalNav')]){if(!parent)continue;const b=document.createElement('button');b.type='button';b.className='btn';b.textContent='▶ Android player V28.3';b.onclick=pick;parent.append(b);}
function visible(e){return !!e&&!e.hidden&&getComputedStyle(e).display!=='none'&&getComputedStyle(e).visibility!=='hidden'&&e.getBoundingClientRect().height>0;}
function geometry(){
 if(!active)return;
 const fullMenu=['themes','mediaPanel'].some(id=>visible($(id)));
 dock.hidden=fullMenu;
 if(fullMenu&&nativeOptions){send('dismissOptions');nativeOptions=false;}
 const r=screen.getBoundingClientRect();
 const standard=scene.classList.contains('standard');
 // Use the complete TV rectangle, even if a room is cropped at the device edge.
 // This keeps the original mask and aspect ratio aligned with the artwork.
 let x=r.left,y=r.top,right=r.right,bottom=r.bottom;
 let mask='crtMask';
 if(standard){mask='rect';x=Math.max(0,x);y=Math.max(0,y);right=Math.min(innerWidth,right);bottom=Math.min(innerHeight,bottom);const t=$('top')?.getBoundingClientRect();if(t)y=Math.max(y,t.bottom+4);if(!dock.hidden)bottom=Math.min(bottom,dock.getBoundingClientRect().top-3);}
 else if(scene.classList.contains('sakura'))mask='sakuraMask';
 else if(scene.classList.contains('cabin'))mask='cabinMask';
 else if(scene.classList.contains('bunker'))mask='bunkerMask';
 else if(scene.classList.contains('caravan'))mask='caravanMask';
 else if(scene.classList.contains('cosy'))mask='cosy';
 else if(scene.classList.contains('horror'))mask='horror';
 else if(scene.classList.contains('rainglass'))mask='rainglass';
 else if(scene.classList.contains('zen'))mask='zen';
 else if(['snowly','orbital','classicCinema','neon'].some(c=>scene.classList.contains(c)))mask='rect';
 const radius=mask==='rainglass'?scene.getBoundingClientRect().width*.0018:0;
 const d={x,y,width:Math.max(0,right-x),height:Math.max(0,bottom-y),viewportWidth:innerWidth,viewportHeight:innerHeight,mask,radius,aspect:$('exoAspect').value,visible:!fullMenu&&!document.hidden&&right-x>8&&bottom-y>8&&right>0&&bottom>0&&x<innerWidth&&y<innerHeight};
 const k=JSON.stringify(d);if(k!==lastRect){lastRect=k;send('rect',d);}
}
function leave(){if(!active)return;active=false;nativeOptions=false;clearInterval(timer);dock.hidden=true;lastRect='';settings.hidden=true;$('gear').setAttribute('aria-expanded','false');document.body.classList.remove('exo-active');}
function openOptions(){
 if(!active)return;
 if(nativeOptions){send('dismissOptions');return;}
 settings.hidden=true;
 const values={};
 for(const id of ['aspect','roomAspect','speed','rainToggle','rainDayNight','lightningToggle','scareToggle','thunderToggle']){
   const el=$(id);if(el)values[id]=el.type==='checkbox'?el.checked:el.value;
 }
 const flags={standard:scene.classList.contains('standard'),dayNight:scene.classList.contains('rainglass'),lightning:scene.classList.contains('cabin')||scene.classList.contains('horror'),horror:scene.classList.contains('horror')};
 send('options',{values,flags,weatherLabel:$('weatherLabel')?.textContent||'Room animation'});
}
function setNativeOption(id,value){
 if(!['aspect','roomAspect','speed','rainToggle','rainDayNight','lightningToggle','scareToggle','thunderToggle'].includes(id))return;
 const el=$(id);if(!el)return;if(el.type==='checkbox')el.checked=Boolean(value);else el.value=String(value);
 el.dispatchEvent(new Event('change',{bubbles:true}));geometry();
}
function notice(s){const e=$('notice');if(!e)return;e.textContent=s;e.hidden=false;setTimeout(()=>{if(e.textContent===s)e.hidden=true;},5000);}
function fmt(ms){const n=Math.floor(Math.max(0,ms||0)/1000),h=Math.floor(n/3600),m=Math.floor(n%3600/60),s=String(n%60).padStart(2,'0');return h?h+':'+String(m).padStart(2,'0')+':'+s:m+':'+s;}
function aspect(mode){if(!['fit','fill','stretch'].includes(mode))mode='fit';$('exoAspect').value=mode;$('aspect').value=mode;lastRect='';geometry();}
window.NostalgiaExoEvent=d=>{
 if(d.type==='opened'){
  active=true;nativeOptions=false;name=d.message||'Local media';v.pause();document.body.classList.add('exo-active');scene.classList.remove('hide-ui');
  $('mediaPanel').hidden=true;$('settings').hidden=true;$('gear').setAttribute('aria-expanded','false');
  $('exoName').textContent=name;$('exoState').textContent='Opening';$('exoInfo').textContent='V28.3 • ANDROID';$('exoVolume').value=100;
  $('exoAspect').value=$('aspect').value||'fit';dock.hidden=false;lastRect='';clearInterval(timer);timer=setInterval(geometry,100);geometry();
 }else if(d.type==='optionsOpened'){nativeOptions=true;$('gear').setAttribute('aria-expanded','true');}
 else if(d.type==='optionsClosed'){nativeOptions=false;$('gear').setAttribute('aria-expanded','false');}
 else if(d.type==='option'){setNativeOption(d.id,d.value);}
 else if(d.type==='closed'){leave();}
 else if(d.type==='error'){notice(d.message||'Android playback failed.');}
 else if(d.type==='state'&&active){
  $('exoToggle').textContent=d.playing?'Ⅱ':'▶';$('exoTime').textContent=fmt(d.time)+' / '+fmt(d.length);$('exoState').textContent=d.state||'';
  $('exoInfo').textContent=d.width&&d.height?'V28.3 • '+d.width+'×'+d.height:'V28.3 • ANDROID';
  if(d.codec)$('exoInfo').title=d.codec;
  const disabled=!d.seekable||!d.length;$('exoSeek').disabled=$('exoBack').disabled=$('exoForward').disabled=disabled;
  if(!dragging)$('exoSeek').value=d.length?Math.min(1000,Math.round(d.time/d.length*1000)):0;
 }
};
$('exoPick').onclick=pick;$('exoRooms').onclick=()=>{$('themeBack').click();geometry();};$('exoOptions').onclick=openOptions;
$('gear').addEventListener('click',e=>{if(active){e.preventDefault();e.stopImmediatePropagation();openOptions();}},true);
$('exoClose').onclick=()=>{send('close');leave();};$('exoToggle').onclick=()=>send('toggle');$('exoBack').onclick=()=>send('skip',{ms:-10000});$('exoForward').onclick=()=>send('skip',{ms:10000});
$('exoAspect').onchange=()=>{aspect($('exoAspect').value);$('aspect').dispatchEvent(new Event('change'));};
$('aspect').addEventListener('change',()=>aspect($('aspect').value));
$('speed')?.addEventListener('change',()=>{if(active)send('speed',{value:Number($('speed').value)});});
$('exoSeek').addEventListener('input',()=>{dragging=true;});$('exoSeek').addEventListener('change',()=>{send('seek',{fraction:Number($('exoSeek').value)/1000});dragging=false;});
$('exoVolume').addEventListener('input',()=>send('volume',{value:Number($('exoVolume').value)}));
window.NostalgiaExoBeforeBrowserSource=()=>{if(active){send('close');leave();}};
window.NostalgiaExoCloseMenu=()=>{if(!active)return false;if(nativeOptions){send('dismissOptions');return true;}for(const [id,btn] of [['mediaPanel','closeMedia'],['themes','closeThemes'],['settings','gear']]){if(visible($(id))){$(btn).click();geometry();return true;}}return false;};
screen.addEventListener('click',e=>{if(active){e.preventDefault();e.stopImmediatePropagation();window.getSelection()?.removeAllRanges();send('toggle');}},true);
document.addEventListener('keydown',e=>{if(!active||['INPUT','SELECT','BUTTON','TEXTAREA'].includes(e.target?.tagName))return;if(e.code==='Space'||e.key==='ArrowRight'||e.key==='ArrowLeft'){e.preventDefault();e.stopImmediatePropagation();if(e.code==='Space')send('toggle');else send('skip',{ms:e.key==='ArrowRight'?10000:-10000});}},true);
v.addEventListener('play',()=>{if(active)v.pause();});
document.addEventListener('visibilitychange',geometry);window.addEventListener('resize',geometry);
// Update the native rectangle and shape after room layout changes.
new MutationObserver(()=>requestAnimationFrame(geometry)).observe(scene,{attributes:true,attributeFilter:['class']});
if(window.ResizeObserver)new ResizeObserver(()=>requestAnimationFrame(geometry)).observe(screen);
})();
