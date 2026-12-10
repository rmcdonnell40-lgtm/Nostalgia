/* V26.1 persistent native playback. Ordinary browsers never see this UI. */
(() => {
  'use strict';
  const bridge=window.NostalgiaVLC;
  if(!bridge || typeof bridge.postMessage!=='function')return;
  const $=id=>document.getElementById(id), screen=$('screen'), scene=$('scene'), v=$('video');
  if(!screen||!scene||!v)return;
  const send=(action,data={})=>{try{bridge.postMessage(JSON.stringify({action,...data}));}catch{}};
  const style=document.createElement('style');
  style.textContent=`
    #vlcDock{position:fixed;z-index:100000;left:8px;right:8px;bottom:8px;background:#10121aee;color:#eaeaf4;border:1px solid #77778970;border-radius:12px;padding:7px 10px;display:flex;flex-wrap:wrap;gap:7px;align-items:center;font:13px system-ui,sans-serif;box-shadow:0 5px 30px #0008}
    #vlcDock[hidden]{display:none!important}
    #vlcDock button,#vlcDock select{background:#252a3b;color:#fff;border:1px solid #59607a;border-radius:7px;padding:7px 10px;min-height:34px;font:inherit}
    #vlcDock button:focus-visible{outline:2px solid #bdadff}
    #vlcDock input{min-width:40px;accent-color:#b8abff}
    #vlcSeek{flex:1 1 100px}
    #vlcVolume{width:65px}
    #vlcName{flex:1 1 140px;min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
    #vlcBadge{font-size:10px;letter-spacing:.08em;color:#b8abff}
    body.vlc-active #controls,body.vlc-active #normalNav,body.vlc-active #empty,body.vlc-active #radioDisplay,body.vlc-active #pauseFlash{display:none!important}
    body.vlc-active #video{visibility:hidden!important}
    body.vlc-active #scene #top{opacity:1!important;pointer-events:auto!important}
  `;
  document.head.append(style);
  const dock=document.createElement('div');dock.id='vlcDock';dock.hidden=true;
  dock.innerHTML='<span id="vlcBadge">NATIVE VLC • TEST</span><span id="vlcName"></span><button id="vlcPick">Open</button><button id="vlcClose">Exit VLC</button><button id="vlcRooms">Rooms</button><button id="vlcOptions">Options</button><select id="vlcAspect" aria-label="Video aspect ratio"><option value="fit">Fit</option><option value="fill">Fill / crop</option><option value="stretch">Stretch</option></select><button id="vlcToggle" aria-label="Play or pause">▶</button><button id="vlcBack" aria-label="Back 10 seconds">−10</button><button id="vlcForward" aria-label="Forward 10 seconds">+10</button><input id="vlcSeek" type="range" min="0" max="1000" value="0" aria-label="Seek"><span id="vlcTime">0:00 / 0:00</span><input id="vlcVolume" type="range" min="0" max="100" value="100" aria-label="Native volume"><span id="vlcState"></span>';
  document.body.append(dock);
  let active=false,dragging=false,lastRect='',name='',timer=0;
  const buttons=[];
  function add(parent){if(!parent)return;const b=document.createElement('button');b.type='button';b.className='btn';b.textContent='▶ Native VLC (test)';b.addEventListener('click',pick);parent.append(b);buttons.push(b);}
  add($('mediaMain')?.querySelector('.mediaActions'));add($('normalNav'));
  function pick(){send('pick');}
  function visible(el){return !!el&&!el.hidden&&getComputedStyle(el).display!=='none'&&getComputedStyle(el).visibility!=='hidden'&&el.getBoundingClientRect().height>0;}
  function updateRect(){
    if(!active)return;
    const fullMenu=['mediaPanel','themes'].some(id=>visible($(id)));
    const options=visible($('settings'));
    dock.hidden=fullMenu;
    const r=screen.getBoundingClientRect();
    let x=Math.max(0,r.left),y=Math.max(0,r.top),right=Math.min(innerWidth,r.right),bottom=Math.min(innerHeight,r.bottom);
    if(!scene.classList.contains('standard')){const inset=Math.min(r.width,r.height)*.018;x+=inset;y+=inset;right-=inset;bottom-=inset;}
    else {const top=$('top')?.getBoundingClientRect();if(top)y=Math.max(y,top.bottom+4);}
    if(!dock.hidden)bottom=Math.min(bottom,dock.getBoundingClientRect().top-4);
    // Keep the same decoder and texture alive behind menus. When possible, keep a preview to the left of settings.
    if(options){const p=$('settings').getBoundingClientRect();if(p.left<right&&p.right>x&&p.top<bottom&&p.bottom>y){right=Math.min(right,p.left-4);}}
    const data={x,y,width:Math.max(0,right-x),height:Math.max(0,bottom-y),viewportWidth:innerWidth,viewportHeight:innerHeight,visible:!fullMenu&&!document.hidden&&visible(screen)&&right-x>=80&&bottom-y>=50,aspect:$('vlcAspect').value};
    const key=JSON.stringify(data);
    if(key!==lastRect){lastRect=key;send('rect',data);}
  }
  function leave(){if(!active)return;active=false;clearInterval(timer);dock.hidden=true;document.body.classList.remove('vlc-active');lastRect='';}
  function notice(message){const e=$('notice');if(e){e.textContent=message;e.hidden=false;setTimeout(()=>{if(e.textContent===message)e.hidden=true;},5000);}}
  function fmt(ms){const sec=Math.floor(Math.max(0,ms||0)/1000),m=Math.floor(sec/60),s=String(sec%60).padStart(2,'0');return m+':'+s;}
  window.NostalgiaVLCEvent=(d)=>{
    if(d.type==='opened'){
      $('vlcAspect').value=$('aspect')?.value||'fit';
      active=true;name=d.message||'Local video';v.pause();
      document.body.classList.add('vlc-active');scene.classList.remove('hide-ui');
      if($('mediaPanel'))$('mediaPanel').hidden=true;
      if($('settings'))$('settings').hidden=true;
      $('vlcName').textContent=name;$('vlcState').textContent='Opening';
      dock.hidden=false;lastRect='';clearInterval(timer);timer=setInterval(updateRect,120);updateRect();
      notice('Native VLC: dynamic lighting and CRT glass are not applied to native video yet.');
    } else if(d.type==='closed'){leave();}
    else if(d.type==='error'){leave();notice(d.message||'Native playback failed.');}
    else if(d.type==='state'&&active){
      $('vlcToggle').textContent=d.playing?'Ⅱ':'▶';
      $('vlcTime').textContent=fmt(d.time)+' / '+fmt(d.length);
      $('vlcState').textContent=d.state||'';
      $('vlcSeek').disabled=!d.seekable||!d.length;
      $('vlcBack').disabled=$('vlcForward').disabled=$('vlcSeek').disabled;
      if(!dragging)$('vlcSeek').value=d.length?Math.min(1000,Math.round(d.time/d.length*1000)):0;
    }
  };
  $('vlcPick').onclick=pick;
  $('vlcRooms').onclick=()=>$('themeBack').click();
  $('vlcOptions').onclick=()=>$('gear').click();
  function setAspect(value){if(!['fit','fill','stretch'].includes(value))value='fit';$('vlcAspect').value=value;if($('aspect'))$('aspect').value=value;lastRect='';updateRect();}
  $('vlcAspect').onchange=()=>{setAspect($('vlcAspect').value);$('aspect')?.dispatchEvent(new Event('change'));};
  $('aspect')?.addEventListener('change',()=>setAspect($('aspect').value));
  $('vlcAspect').value=$('aspect')?.value||'fit';
  window.NostalgiaVLCBeforeBrowserSource=()=>{if(active){send('close');leave();}};
  window.NostalgiaVLCCloseMenu=()=>{if(!active)return false;for(const id of ['mediaPanel','themes','settings']){if(visible($(id))){if(id==='mediaPanel')$('closeMedia').click();else if(id==='themes')$('closeThemes').click();else $('gear').click();return true;}}return false;};
  screen.addEventListener('click',e=>{if(active){e.stopImmediatePropagation();send('toggle');}},true);
  document.addEventListener('keydown',e=>{if(!active||['INPUT','SELECT','BUTTON','TEXTAREA'].includes(e.target?.tagName))return;if(e.code==='Space'||e.key==='ArrowRight'||e.key==='ArrowLeft'){e.preventDefault();e.stopImmediatePropagation();if(e.code==='Space')send('toggle');else send('skip',{ms:e.key==='ArrowRight'?10000:-10000});}},true);
  $('vlcClose').onclick=()=>{send('close');leave();};
  $('vlcToggle').onclick=()=>send('toggle');
  $('vlcBack').onclick=()=>send('skip',{ms:-10000});
  $('vlcForward').onclick=()=>send('skip',{ms:10000});
  $('vlcSeek').addEventListener('input',()=>{dragging=true;});
  $('vlcSeek').addEventListener('change',()=>{send('seek',{fraction:Number($('vlcSeek').value)/1000});dragging=false;});
  $('vlcVolume').addEventListener('input',()=>send('volume',{value:Number($('vlcVolume').value)}));
  // A stray browser media event must never tear down the native session.
  v.addEventListener('play',()=>{if(active)v.pause();});
  document.addEventListener('visibilitychange',updateRect);
  window.addEventListener('resize',updateRect);
})();
