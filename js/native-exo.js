/* V29: native playback chrome above the masked video, default local playback. */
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
body.exo-active #controls,body.exo-active #normalNav,body.exo-active #empty,body.exo-active #radioDisplay,body.exo-active #pauseFlash,body.exo-active #top{display:none!important}
body.exo-active #video{visibility:hidden!important}
body.exo-active #screen,body.exo-active #screen *{-webkit-tap-highlight-color:transparent!important;user-select:none;-webkit-user-select:none;}
body.exo-active #screen:focus:not(:focus-visible){outline:none!important;}
`;document.head.append(style);
function pick(){send('pick');}
const local=$('localVideo'),originalLocal=local.onclick;
local.onclick=pick;
$('navVideo').onclick=pick;
// Keep the existing label and first position. The original engine remains an
// explicit fallback, rather than a competing Android-test button.
const fallback=document.createElement('button');fallback.type='button';fallback.className='btn';
fallback.textContent='Open with original player';
fallback.onclick=()=>originalLocal.call(local);
local.parentNode.append(fallback);
function visible(e){return !!e&&!e.hidden&&getComputedStyle(e).display!=='none'&&getComputedStyle(e).visibility!=='hidden'&&e.getBoundingClientRect().height>0;}
function geometry(){
 if(!active)return;
 const fullMenu=['themes','mediaPanel'].some(id=>visible($(id)));
 if(fullMenu&&nativeOptions){send('dismissOptions');nativeOptions=false;}
 const r=screen.getBoundingClientRect();
 const standard=scene.classList.contains('standard');
 // Use the complete TV rectangle, even if a room is cropped at the device edge.
 // This keeps the original mask and aspect ratio aligned with the artwork.
 let x=r.left,y=r.top,right=r.right,bottom=r.bottom;
 let mask='crtMask';
 if(standard){mask='rect';x=Math.max(0,x);y=Math.max(0,y);right=Math.min(innerWidth,right);bottom=Math.min(innerHeight,bottom);}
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
 const d={x,y,width:Math.max(0,right-x),height:Math.max(0,bottom-y),viewportWidth:innerWidth,viewportHeight:innerHeight,mask,radius,aspect:$('aspect').value,menu:fullMenu||document.hidden,visible:!fullMenu&&!document.hidden&&right-x>8&&bottom-y>8&&right>0&&bottom>0&&x<innerWidth&&y<innerHeight};
 const k=JSON.stringify(d);if(k!==lastRect){lastRect=k;send('rect',d);}
}
function leave(){if(!active)return;active=false;nativeOptions=false;clearInterval(timer);lastRect='';settings.hidden=true;$('gear').setAttribute('aria-expanded','false');document.body.classList.remove('exo-active');}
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
function aspect(mode){if(!['fit','fill','stretch'].includes(mode))mode='fit';$('aspect').value=mode;lastRect='';geometry();}
window.NostalgiaExoEvent=d=>{
 if(d.type==='opened'){
  active=true;nativeOptions=false;name=d.message||'Local media';v.pause();document.body.classList.add('exo-active');scene.classList.remove('hide-ui');
  $('mediaPanel').hidden=true;$('settings').hidden=true;$('gear').setAttribute('aria-expanded','false');
  lastRect='';clearInterval(timer);timer=setInterval(geometry,100);geometry();
  send('speed',{value:Number($('speed').value)||1});
 }else if(d.type==='optionsOpened'){nativeOptions=true;$('gear').setAttribute('aria-expanded','true');}
 else if(d.type==='optionsClosed'){nativeOptions=false;$('gear').setAttribute('aria-expanded','false');}
 else if(d.type==='option'){setNativeOption(d.id,d.value);}
 else if(d.type==='closed'){leave();}
 else if(d.type==='error'){notice(d.message||'Android playback failed.');}
};
window.NostalgiaExoAction=action=>{
 if(!active)return;
 if(action==='rooms'){$('themeBack').click();geometry();}
 else if(action==='media'){$('open').click();geometry();}
 else if(action==='options'){openOptions();}
 else if(action==='full'){$('full').click();}
};
$('gear').addEventListener('click',e=>{if(active){e.preventDefault();e.stopImmediatePropagation();openOptions();}},true);
$('aspect').addEventListener('change',()=>aspect($('aspect').value));
$('speed')?.addEventListener('change',()=>{if(active)send('speed',{value:Number($('speed').value)});});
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
