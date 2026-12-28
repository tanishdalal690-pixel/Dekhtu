(() => {
  'use strict';
  if (window.__dpPC) return;
  window.__dpPC=true;
  const couch=window.__dpCouch;
  const reduce=matchMedia('(prefers-reduced-motion: reduce)');
  const css=document.createElement('style');
  css.id='dp-pc';
  css.textContent=`
    :root{--dp-red:#ff2448;--dp-x:0px;--dp-y:0px}
    html{color-scheme:dark;scroll-behavior:smooth}
    .dp-pc-card{transform:perspective(1000px) rotateX(var(--tilt-y,0deg)) rotateY(var(--tilt-x,0deg)) scale(var(--scale,1));
      transition:transform 210ms cubic-bezier(.2,.7,.2,1),box-shadow 210ms;transform-origin:center;isolation:isolate}
    .dp-pc-card:hover{--scale:1.045;box-shadow:0 10px 35px #0009;z-index:2}
    .dp-pc-card:focus-visible{outline:3px solid var(--dp-red);outline-offset:4px}
    #dp-pc-rail{position:fixed;left:12px;top:50%;transform:translateY(-50%);width:54px;border:1px solid #ffffff18;border-radius:18px;
      background:#121219ee;z-index:10000;display:grid;gap:5px;padding:8px;overflow:hidden;transition:width 180ms cubic-bezier(.2,.7,.2,1);box-shadow:0 15px 50px #0008}
    #dp-pc-rail:hover,#dp-pc-rail:focus-within{width:172px}
    #dp-pc-rail a{height:42px;display:flex;gap:14px;align-items:center;color:#eee;text-decoration:none;padding:0 8px;border-radius:10px;white-space:nowrap}
    #dp-pc-rail a:hover,#dp-pc-rail a:focus{background:#c00d32;color:white}
    #dp-pc-rail span:first-child{font-size:21px;min-width:23px;text-align:center}
    html.dp-desktop main{margin-left:76px!important;width:calc(100% - 76px)!important;max-width:none!important}
    #dp-pc-intro{position:fixed;inset:0;z-index:2147483000;background:radial-gradient(ellipse at 48% 55%,#430c18,#0a090d 55%);display:grid;place-items:center;pointer-events:none}
    #dp-pc-intro strong{font:900 clamp(40px,8vw,110px)/1 system-ui;letter-spacing:-.07em;color:white;text-shadow:0 0 42px #fd244999}
    #dp-pc-intro em{font-style:normal;color:#ff2448}
    #dp-pc-intro i{position:absolute;left:50%;top:50%;width:3px;height:3px;background:#ff4262;border-radius:50%;box-shadow:0 0 12px #f33}
    #hero{transition:background-position 110ms linear}
    .dp-pc-panel{animation:dp-enter .35s cubic-bezier(.2,.7,.2,1) both}
    @keyframes dp-enter{from{opacity:0;transform:translateY(12px)}to{opacity:1;transform:none}}
    @media(prefers-reduced-motion:reduce){*,*::before,*::after{scroll-behavior:auto!important}.dp-pc-panel{animation:none}.dp-pc-card{transform:none!important;transition:none}.dp-pc-card:hover{box-shadow:none}}
  `;
  document.head.append(css);
  const send=s=>window.chrome?.webview?.postMessage(s);
  window.addEventListener('keydown',e=>{
    if(e.repeat)return;
    if(['F11','F8','F9'].includes(e.key)){e.preventDefault();send(e.key==='F11'?'fullscreen':e.key==='F8'?'couch':'mini')}
    else if(e.altKey&&e.key==='ArrowLeft'){e.preventDefault();send('back')}
  },true);
  const catalogue=!!document.querySelector('main #hero,main #catalog,main .streamcard,main #rows') && !document.querySelector('input[type=password]');
  if(!couch && catalogue){
    document.documentElement.classList.add('dp-desktop');
    const nav=document.createElement('nav');
    nav.id='dp-pc-rail';nav.setAttribute('aria-label','Desktop navigation');
    for(const [icon,title,href] of [['⌂','Home','/'],['▦','Browse','/browse'],['◇','Anime','/browse?category=anime'],['⌕','Search','/browse#search'],['◷','Continue','/continue'],['＋','My list','/my-list'],['●','Profiles','/profiles']]){
      const a=document.createElement('a'),i=document.createElement('span'),label=document.createElement('span');i.textContent=icon;label.textContent=title;a.href=href;a.append(i,label);a.setAttribute('aria-label',title);nav.append(a);
    }
    document.body.append(nav);
    if(!reduce.matches)document.querySelector('main')?.classList.add('dp-pc-panel');
  }
  let showIntro=false;try{showIntro=!sessionStorage.getItem('dpPCIntro');sessionStorage.setItem('dpPCIntro','1')}catch{}
  if(!couch&&!reduce.matches&&showIntro){
    const intro=document.createElement('div');
    intro.id='dp-pc-intro';intro.setAttribute('aria-hidden','true');intro.innerHTML='<strong>Dekho<em>pur</em></strong>';
    document.body.append(intro);
    intro.querySelector('strong').animate([{opacity:0,transform:'scale(.82)'},{opacity:1,transform:'scale(1.03)'},{opacity:1,transform:'scale(1)'}],{duration:850,fill:'both'});
    for(let i=0;i<30;i++){const dot=document.createElement('i');intro.append(dot);const angle=Math.PI*2*i/30,dist=100+Math.random()*460;
      dot.animate([{transform:'translate(0,0)',opacity:0},{opacity:.9,offset:.25},{transform:'translate('+Math.cos(angle)*dist+'px,'+Math.sin(angle)*dist+'px)',opacity:0}],{duration:1150,fill:'both'});}
    setTimeout(()=>{const a=intro.animate([{opacity:1},{opacity:0}],{duration:260,fill:'forwards'});a.onfinish=()=>intro.remove();},930);
  }
  if(!couch){
    let card,frame=0,x=0,y=0;
    document.addEventListener('pointermove',e=>{
      if(reduce.matches||e.pointerType!=='mouse')return;
      const t=e.target.closest?.('.streamcard,.tile,.poster-card');
      if(t!==card){if(card){card.style.removeProperty('--tilt-x');card.style.removeProperty('--tilt-y')}card=t;if(t)t.classList.add('dp-pc-card')}
      if(!card)return;
      x=e.clientX;y=e.clientY;
      if(frame)return;
      frame=requestAnimationFrame(()=>{frame=0;if(!card)return;const b=card.getBoundingClientRect();card.style.setProperty('--tilt-x',((x-b.left)/b.width-.5)*9+'deg');card.style.setProperty('--tilt-y',(.5-(y-b.top)/b.height)*7+'deg')});
    },{passive:true});
    document.addEventListener('pointerout',e=>{if(card&&!card.contains(e.relatedTarget)){card.style.removeProperty('--tilt-x');card.style.removeProperty('--tilt-y');card=null}},{passive:true});
  }
  // Native video PiP when the current document exposes an HTML video; fallback to the desktop mini window.
  let pipButton;
  function refreshPip(){
    const video=[...document.querySelectorAll('video')].find(v=>v.readyState>=1 && v.clientWidth>120);
    if(!video){pipButton?.remove();pipButton=null;return}
    if(pipButton)return;
    pipButton=document.createElement('button');pipButton.textContent='Mini player';pipButton.title='Picture-in-picture';pipButton.setAttribute('aria-label','Picture-in-picture');
    Object.assign(pipButton.style,{position:'fixed',bottom:'18px',right:'18px',zIndex:'99999',background:'#15151c',color:'#fff',border:'1px solid #ffffff40',borderRadius:'8px',padding:'10px 15px',cursor:'pointer'});
    pipButton.onclick=async()=>{try{if(document.pictureInPictureElement){await document.exitPictureInPicture();return}if(document.pictureInPictureEnabled&&video.requestPictureInPicture){await video.requestPictureInPicture();return}}catch{}send('mini')};
    document.body.append(pipButton);
  }
  document.addEventListener('loadedmetadata',refreshPip,true);refreshPip();
  // Decode a small number of nearby images without forcing full catalogue downloads.
  const warm=new IntersectionObserver(entries=>{for(const {target,isIntersecting} of entries){if(!isIntersecting)continue;target.decode?.().catch(()=>{});warm.unobserve(target)}},{rootMargin:'240px'});
  const observeImages=()=>document.querySelectorAll('main img').forEach(img=>{if(!img.complete)warm.observe(img)});
  observeImages();let imageTimer;
  new MutationObserver(()=>{clearTimeout(imageTimer);imageTimer=setTimeout(()=>{observeImages();refreshPip()},160)}).observe(document.body,{childList:true,subtree:true});
  // Poll at each display frame only when using a controller. No artificial rendering cap.
  let last=0,buttons=[];
  function gamepad(time){
    const pad=[...navigator.getGamepads()].find(Boolean);
    if(!pad||!couch)return;
    const map=[[12,'up'],[13,'down'],[14,'left'],[15,'right'],[0,'ok'],[1,'back']];
    for(const [index,key] of map){
      if(pad.buttons[index]?.pressed&&(!buttons[index]||((index>=12)&&time-last>150))){
        last=time;
        if(key==='back'){if(!window.__dpCinemaKey?.('back'))send('back')}
        else if(key==='ok'){document.activeElement?.click()}
        else if(!window.__dpCinemaKey?.(key))window.__dpNativeRemote?.handle(key);
      }
    }
    buttons=pad.buttons.map(b=>b.pressed);
    requestAnimationFrame(gamepad);
  }
  if(couch){window.addEventListener('gamepadconnected',()=>requestAnimationFrame(gamepad),{once:true});if([...navigator.getGamepads()].some(Boolean))requestAnimationFrame(gamepad)}
})();
