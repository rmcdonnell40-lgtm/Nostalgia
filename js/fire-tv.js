/* Fire TV: spatial navigation for the existing room and media menus. */
(()=>{
'use strict';
const $=id=>document.getElementById(id);
document.body.classList.add('fire-tv');
const style=document.createElement('style');
style.textContent=`
.fire-tv .tv-focus{outline:3px solid #f8f7ff!important;outline-offset:2px!important;box-shadow:0 0 0 5px #8274bd88!important;}
.fire-tv #themeCards{padding:6px;scroll-padding:8px;}
.fire-tv #themes{padding:clamp(12px,3vw,40px);}
.fire-tv #mediaPanel{padding:clamp(12px,3vw,40px);}
.fire-tv #scene.hide-ui #top:focus-within,.fire-tv #scene.hide-ui #controls:focus-within{opacity:1;pointer-events:auto;}
`;document.head.append(style);
function visible(e){if(!e||e.disabled||e.closest('[hidden]'))return false;const r=e.getBoundingClientRect(),s=getComputedStyle(e);return r.width>0&&r.height>0&&s.visibility!=='hidden'&&s.display!=='none';}
function scope(){for(const id of ['themes','mediaPanel','settings']){const e=$(id);if(visible(e))return e;}return $('scene');}
const selector='button,input:not([type=file]):not([type=hidden]),select,a[href],[tabindex="0"]';
function candidates(){return [...scope().querySelectorAll(selector)].filter(e=>visible(e)&&e.tabIndex>=0);}
let chosen=null;
function focus(e){if(!e)return;if(chosen)chosen.classList.remove('tv-focus');chosen=e;e.classList.add('tv-focus');e.focus({preventScroll:true});e.scrollIntoView({block:'nearest',inline:'nearest'});}
function ensure(){const a=candidates();if(!a.includes(chosen))focus(a.find(e=>e.classList.contains('themeCard')&&e.getAttribute('aria-pressed')==='true')||a[0]);return a;}
window.NostalgiaTvFocus=()=>ensure();
window.NostalgiaTvKey=key=>{
 const a=ensure();if(!chosen)return;
 if(key==='select'){
  if(chosen.tagName==='SELECT'){const idx=chosen.selectedIndex;chosen.selectedIndex=(idx+1)%chosen.options.length;chosen.dispatchEvent(new Event('change',{bubbles:true}));}
  else if(chosen.type==='range'){chosen.dispatchEvent(new Event('change',{bubbles:true}));}
  else chosen.click();
  setTimeout(ensure,40);return;
 }
 if((key==='left'||key==='right')&&chosen.tagName==='SELECT'){
  chosen.selectedIndex=Math.max(0,Math.min(chosen.options.length-1,chosen.selectedIndex+(key==='left'?-1:1)));chosen.dispatchEvent(new Event('change',{bubbles:true}));return;
 }
 if((key==='left'||key==='right')&&chosen.type==='range'){
  const step=chosen.step==='any'?1:Number(chosen.step||1);chosen.value=String(Math.max(Number(chosen.min||0),Math.min(Number(chosen.max||100),Number(chosen.value)+(key==='left'?-1:1)*step)));chosen.dispatchEvent(new Event('input',{bubbles:true}));chosen.dispatchEvent(new Event('change',{bubbles:true}));return;
 }
 const r=chosen.getBoundingClientRect(),x=r.left+r.width/2,y=r.top+r.height/2;let best=null,score=Infinity;
 for(const e of a){if(e===chosen)continue;const b=e.getBoundingClientRect(),dx=b.left+b.width/2-x,dy=b.top+b.height/2-y;
 const primary=key==='left'?-dx:key==='right'?dx:key==='up'?-dy:dy;
 const cross=Math.abs(key==='left'||key==='right'?dy:dx);
 if(primary<=2)continue;const cost=primary+cross*2.8+cross*cross/(primary+1);if(cost<score){score=cost;best=e;}}
 if(best)focus(best);
};
document.addEventListener('focusin',e=>{if(e.target.matches(selector)&&visible(e.target)){if(chosen&&chosen!==e.target)chosen.classList.remove('tv-focus');chosen=e.target;chosen.classList.add('tv-focus');}});
const observer=new MutationObserver(()=>{if(!document.body.classList.contains('exo-active')||['themes','mediaPanel'].some(id=>visible($(id))))requestAnimationFrame(ensure);});
for(const id of ['themes','mediaPanel','settings'])if($(id))observer.observe($(id),{attributes:true,attributeFilter:['hidden']});
setTimeout(ensure,150);
})();
