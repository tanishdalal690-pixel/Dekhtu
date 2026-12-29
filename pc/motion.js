(() => {
  'use strict';
  if (window.__dpPC) return;
  window.__dpPC=true;
  const couch=window.__dpCouch;
  const reduce=matchMedia('(prefers-reduced-motion: reduce)');
  const css=document.createElement('style');
  css.id='dp-pc';
  css.textContent=`
    :root{--dp-pc-accent:var(--accent,#f33c61);--dp-pc-rail-w:186px;--dp-pc-surface:#101015;--dp-pc-border:#ffffff15}
    html.dp-desktop{color-scheme:dark}
    html.dp-desktop body{overflow-x:hidden}
    html.dp-desktop #dp-pc-rail{position:fixed;left:0;top:0;bottom:0;width:var(--dp-pc-rail-w);background:linear-gradient(180deg,#17171df5,#0c0c10fa 85%);border-right:1px solid var(--dp-pc-border);z-index:9999;display:flex;flex-direction:column;gap:4px;padding:24px 12px;overflow-y:auto;overscroll-behavior:contain}
    #dp-pc-rail .dp-pc-brand{display:flex;align-items:center;gap:10px;padding:0 10px 22px;margin-bottom:10px;border-bottom:1px solid var(--dp-pc-border);font-size:17px;font-weight:850;color:#f5f4f7;letter-spacing:-.055em;white-space:nowrap}
    #dp-pc-rail .dp-pc-brand-mark{display:grid;place-items:center;background:var(--dp-pc-accent);color:white;border-radius:9px;width:35px;height:35px;font-size:22px;flex:none;box-shadow:0 5px 18px #0005}
    #dp-pc-rail a{position:relative;flex:none;display:flex;gap:13px;align-items:center;height:48px;color:#b2b0bb;text-decoration:none;padding:0 11px;border-radius:10px;white-space:nowrap;font-weight:650;font-size:14px;transition:background .18s,color .18s}
    #dp-pc-rail a span:first-child{font-size:20px;min-width:22px;text-align:center;line-height:1}
    #dp-pc-rail a:hover,#dp-pc-rail a:focus-visible{background:#ffffff12;color:#fff}
    #dp-pc-rail a[aria-current=page]{background:color-mix(in srgb,var(--dp-pc-accent) 18%,#16161d);color:#fff}
    #dp-pc-rail a[aria-current=page]:before{content:"";width:3px;position:absolute;left:0;top:10px;bottom:10px;border-radius:4px;background:var(--dp-pc-accent)}
    #dp-pc-rail .dp-pc-bottom{margin-top:auto;border-top:1px solid var(--dp-pc-border);padding-top:12px}
    html.dp-desktop main{margin-left:var(--dp-pc-rail-w)!important;width:calc(100% - var(--dp-pc-rail-w))!important;max-width:none!important;box-sizing:border-box}
    html.dp-desktop header:not(#dp-pc-rail){margin-left:var(--dp-pc-rail-w)!important;width:calc(100% - var(--dp-pc-rail-w))!important;box-sizing:border-box}
    html.dp-desktop .dock{display:none!important}
    html.dp-desktop #hero{min-height:clamp(340px,52vh,600px)!important;border-radius:0 0 18px 18px!important;overflow:hidden;position:relative}
    html.dp-desktop #hero #featured{font-size:clamp(34px,4.3vw,70px)!important;line-height:1.02;letter-spacing:-.05em;text-shadow:0 3px 24px #000b;max-width:70%;margin-bottom:14px!important}
    html.dp-desktop #hero #featuredDesc{font-size:15px!important;line-height:1.45;max-width:62%}
    html.dp-desktop #hero #heroPlay{border-radius:10px!important;font-weight:750!important;padding:13px 24px!important;box-shadow:0 8px 26px #0005}
    html.dp-desktop #dpHomeChips{gap:10px!important;margin-top:18px!important}
    html.dp-desktop #dpHomeChips a{border-radius:9px!important;padding:9px 17px!important;font-size:13px!important}
    html.dp-desktop #extraRails h3,html.dp-desktop #dpContinueHome h3,html.dp-desktop .railhead h3{font-size:clamp(21px,2.25vw,29px)!important;letter-spacing:-.04em;margin-top:22px!important}
    html.dp-desktop .streamrail{gap:15px!important;padding-bottom:18px!important}
    html.dp-desktop :is(.streamcard,.tile,.rankcard img){border-radius:10px!important}
    html.dp-desktop .streamcard img,html.dp-desktop .tile img{border-radius:10px!important}
    .dp-pc-card{transform:perspective(1000px) rotateX(var(--tilt-y,0deg)) rotateY(var(--tilt-x,0deg)) scale(var(--scale,1));transition:transform 200ms cubic-bezier(.2,.7,.2,1),box-shadow 200ms;transform-origin:center;isolation:isolate}
    .dp-pc-card:hover{--scale:1.035;box-shadow:0 11px 35px #0009;z-index:2}
    .dp-pc-card:focus-visible{outline:2px solid var(--dp-pc-accent);outline-offset:3px}
    #dp-pc-intro{position:fixed;inset:0;z-index:2147483000;background:radial-gradient(ellipse at 50% 50%,#3b0b1c,#09090d 54%);display:grid;place-items:center;pointer-events:none}
    #dp-pc-intro strong{font:900 clamp(40px,8vw,110px)/1 system-ui;letter-spacing:-.075em;color:white;text-shadow:0 0 48px #fd24495c}
    #dp-pc-intro em{font-style:normal;color:#ff4266}
    #dp-pc-intro i{position:absolute;left:50%;top:50%;width:3px;height:3px;background:#ff4262;border-radius:50%;box-shadow:0 0 10px #f33}
    .dp-pc-panel{animation:dp-enter .32s cubic-bezier(.2,.7,.2,1) both}
    @keyframes dp-enter{from{opacity:0;transform:translateY(8px)}to{opacity:1;transform:none}}
    @media(max-width:1120px){:root{--dp-pc-rail-w:68px}#dp-pc-rail{padding:16px 8px!important}#dp-pc-rail .dp-pc-brand{padding:0 7px 15px}#dp-pc-rail .dp-pc-brand span:last-child,#dp-pc-rail a span:last-child{display:none}#dp-pc-rail a{justify-content:center;padding:0}html.dp-desktop #hero #featured{max-width:85%}}
    @media(prefers-reduced-motion:reduce){.dp-pc-panel{animation:none}.dp-pc-card{transform:none!important;transition:none}.dp-pc-card:hover{box-shadow:none}#dp-pc-rail a{transition:none}}
  `;
  document.head.append(css);
  const send=s=>window.chrome?.webview?.postMessage(s);
  window.addEventListener('keydown',e=>{
    if(e.repeat)return;
    if(['F11','F8','F9'].includes(e.key)){e.preventDefault();send(e.key==='F11'?'fullscreen':e.key==='F8'?'couch':'mini')}
    else if(e.altKey&&e.key==='ArrowLeft'){e.preventDefault();send('back')}
  },true);
  const catalogue=!location.pathname.startsWith('/event') && !!document.querySelector('main #hero,main #catalog,main .streamcard,main #rows') && !document.querySelector('input[type=password]');
  if(!couch && catalogue){
    document.documentElement.classList.add('dp-desktop');
    const nav=document.createElement('nav');
    nav.id='dp-pc-rail';nav.setAttribute('aria-label','Desktop navigation');
    const brand=document.createElement('div');brand.className='dp-pc-brand';brand.innerHTML='<span class="dp-pc-brand-mark">D</span><span>Dekhopur</span>';nav.append(brand);
    const entries=[['⌂','Home','/'],['▦','Browse','/browse'],['◇','Anime','/browse?category=anime'],['⌕','Search','/browse#search'],['◷','Continue','/continue'],['＋','My list','/my-list'],['✦','Events','https://dekhopur.com/event'],['●','Profiles','/profiles']];
    for(const [icon,title,href] of entries){
      const a=document.createElement('a'),i=document.createElement('span'),label=document.createElement('span');i.textContent=icon;label.textContent=title;a.href=href;a.append(i,label);a.setAttribute('aria-label',title);a.title=title;
      const dest=new URL(href,location.origin==='null'?'https://dekhopur.fun':location.origin);if(dest.pathname===location.pathname&&dest.search===location.search&&!dest.hash)a.setAttribute('aria-current','page');
      if(title==='Profiles')a.classList.add('dp-pc-bottom');nav.append(a);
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
    for(let i=0;i<20;i++){const dot=document.createElement('i');intro.append(dot);const angle=Math.PI*2*i/20,dist=100+Math.random()*460;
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
