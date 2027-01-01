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
    .dp-pc-card{transform:perspective(1000px) rotateX(var(--tilt-y,0deg)) rotateY(var(--tilt-x,0deg)) scale(var(--scale,1));transition:transform 200ms cubic-bezier(.2,.7,.2,1),box-shadow 120ms;transform-origin:center;isolation:isolate}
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
  if(!couch&&!document.getElementById('dp-desktop-15'))css.textContent+=`@media(min-width:801px) and (pointer:fine){
html:not(.dp-tv):not(.dp-tv-v2) body main:has(#hero,#catalog,#extraRails){
 --inset-pc:clamp(20px,2.6vw,56px);--card-pc:clamp(122px,10.4vw,178px);
 padding-inline:var(--inset-pc)!important;max-width:none!important;box-sizing:border-box
}
html:not(.dp-tv):not(.dp-tv-v2) body main #hero{
 box-sizing:border-box;width:calc(100% + 2 * var(--inset-pc))!important;max-width:none!important;
 margin-inline:calc(-1 * var(--inset-pc))!important;min-height:0!important;height:clamp(284px,42vh,456px)!important;
 padding:56px var(--inset-pc) 24px!important;aspect-ratio:auto!important;border-radius:0!important
}
html:not(.dp-tv):not(.dp-tv-v2) body main #hero #featured{font-size:clamp(29px,2.7vw,48px)!important;line-height:1.07!important;max-width:75%;text-wrap:balance}
html:not(.dp-tv):not(.dp-tv-v2) body main #hero :is(#featuredDesc,#dpHeroSynopsis){font-size:14px!important;line-height:1.4!important;max-width:min(580px,70%);-webkit-line-clamp:2}
html:not(.dp-tv):not(.dp-tv-v2) body main #hero #heroPlay{padding:10px 19px!important;font-size:14px!important;border-radius:8px!important}
html:not(.dp-tv):not(.dp-tv-v2) body main #dpHomeChips{gap:7px!important;margin-top:4px!important}
html:not(.dp-tv):not(.dp-tv-v2) body main #dpHomeChips a{font-size:12px!important;padding:7px 13px!important}
html:not(.dp-tv):not(.dp-tv-v2) body main :is(#extraRails,#dpContinueHome,.railhead) h3{font-size:clamp(17px,1.35vw,23px)!important;line-height:1.25!important;margin:18px 0 9px!important;letter-spacing:-.025em}
html:not(.dp-tv):not(.dp-tv-v2) body main :is(#extraRails,#dpContinueHome) .streamrail{gap:12px!important;padding-bottom:8px!important}
html:not(.dp-tv):not(.dp-tv-v2) body main :is(#extraRails,#dpContinueHome) .streamrail .streamcard{flex:0 0 var(--card-pc)!important;width:var(--card-pc)!important;min-width:0!important;font-size:13px!important}
html:not(.dp-tv):not(.dp-tv-v2) body main #catalog{grid-template-columns:repeat(auto-fill,minmax(var(--card-pc,145px),1fr))!important;gap:16px 12px!important}
html:not(.dp-tv):not(.dp-tv-v2) body main :is(.streamcard,.tile) img{border-radius:8px!important}
html:not(.dp-tv):not(.dp-tv-v2) body main :is(.streamcard,.tile):is(:hover,:focus-visible) img{outline:2px solid #edcf99;outline-offset:-2px}
html:not(.dp-tv):not(.dp-tv-v2) body main #dpLwBanner:not([hidden]){min-height:clamp(295px,41vh,435px)!important;box-sizing:border-box}
html:not(.dp-tv):not(.dp-tv-v2) body main #dpLwBanner .lw-copy{padding:24px clamp(24px,3.6vw,68px)!important;box-sizing:border-box}
html:not(.dp-tv):not(.dp-tv-v2) body main #dpLwBanner .lw-heading{font-size:clamp(48px,5vw,86px)!important;line-height:.94!important;margin:10px 0!important}
html:not(.dp-tv):not(.dp-tv-v2) body main #dpLwBanner .lw-particle:nth-child(n+9){display:none!important}
html:not(.dp-tv):not(.dp-tv-v2) body main #dpLwCast{padding-block:14px!important}
html:not(.dp-tv):not(.dp-tv-v2) body main #dpLwCast .lw-cast-grid button{min-height:54px!important;padding:9px!important;font-size:clamp(15px,1.15vw,21px)!important}
html:not(.dp-tv):not(.dp-tv-v2) body main #dpLwBanner .pc-post{gap:9px;padding:16px}
html:not(.dp-tv):not(.dp-tv-v2) body main #dpLwBanner .pc-envelope{width:min(62%,230px)}
html:not(.dp-tv):not(.dp-tv-v2) body main #dpLwBanner .pc-post p{margin:0;max-width:34ch;font:13px/1.45 system-ui}
html.dp-desktop body main #dpLwBanner{width:100%!important;margin-inline:0!important}
html.dp-desktop body .dock{display:none!important}
html.dp-desktop:not(.dp-tv):not(.dp-tv-v2) body main:has(#hero,#catalog,#extraRails){--card-pc:clamp(116px,9.8vw,172px)}
html.dp-desktop body header{max-width:none!important;padding-inline:2.6vw!important}
html.dp-desktop body #dp-pc-rail{box-sizing:border-box;padding-block:16px;gap:3px;background:linear-gradient(165deg,#241921,#101015 45%)!important}
html.dp-desktop body #dp-pc-rail a{box-sizing:border-box;height:41px;font-size:13px;gap:11px;border-radius:8px}
html.dp-desktop body #dp-pc-rail a[aria-current]{background:#ffffff14;color:#ffe1b4}
html.dp-desktop body #dp-pc-rail a[aria-current]:before{background:#edbd86}
html.dp-desktop body #dp-pc-rail .dp-pc-brand{padding-bottom:15px;margin-bottom:8px}
html.dp-desktop body .dp-pc-panel{animation:none}
html.dp-desktop body #dpLwBanner .lw-particle{display:none!important}

html:not(.dp-tv):not(.dp-tv-v2) body main #dpLwBanner .lw-heading br{display:none}
html:not(.dp-tv):not(.dp-tv-v2) body main #dpLwBanner .lw-heading span{margin-right:.2em}
html:not(.dp-tv):not(.dp-tv-v2) body main #dpLwBanner .lw-line{margin:10px 0!important}
html:not(.dp-tv):not(.dp-tv-v2) body main #dpLwBanner .lw-count{margin-block:8px!important}
html.dp-desktop body #dp-pc-rail a svg{display:block;margin:auto}
@media(min-width:1121px){html.dp-desktop{--dp-pc-rail-w:166px}}
}
`;
  const send=s=>window.chrome?.webview?.postMessage(s);
  window.addEventListener('keydown',e=>{
    if(e.repeat)return;
    if(['F11','F8','F9'].includes(e.key)){e.preventDefault();send(e.key==='F11'?'fullscreen':e.key==='F8'?'couch':'mini')}
    else if(e.altKey&&e.key==='ArrowLeft'){e.preventDefault();send('back')}
  },true);
  // Desktop owns the cast controls. The native viewer accepts only known actor IDs.
  function desktopCast(){
    const grid=document.querySelector('#dpLwCast .lw-cast-grid');
    if(!grid || grid.querySelector('.dp-first-look'))return;
    const actors=[['ranbir','Ranbir Kapoor'],['alia','Alia Bhatt'],['vicky','Vicky Kaushal']];
    grid.replaceChildren(...actors.map(([id,name])=>{
      const button=document.createElement('button');
      button.type='button';button.className='dp-first-look';
      button.textContent=name;
      button.setAttribute('aria-label','View '+name+' poster');
      button.setAttribute('aria-haspopup','dialog');
      button.onclick=()=>send('poster:'+id);
      return button;
    }));
  }
  if(!couch && (location.pathname==='/' || document.getElementById('dpLwCast'))){
    css.textContent+=`
      #dpLwCast .lw-cast-grid{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:clamp(6px,1vw,18px)}
      #dpLwCast button.dp-first-look{display:grid;place-items:center;min-width:0;width:100%;min-height:92px;padding:14px 6px;cursor:zoom-in;color:#ffe4ba;background:linear-gradient(125deg,#361820,#170f14);border:1px solid #c49c6259;border-radius:12px;font:500 clamp(16px,1.65vw,28px)/1.2 Georgia,serif;transition:border-color .18s,box-shadow .18s}
      #dpLwCast button.dp-first-look:is(:hover,:focus-visible){border-color:#f4ce93;box-shadow:inset 0 0 28px #c7824f20}
      #dpLwCast button.dp-first-look:focus-visible{outline:2px solid #ffe4ba;outline-offset:3px}
    `;
    desktopCast();
    new MutationObserver(changes=>{
      if(changes.some(c=>Array.from(c.addedNodes).some(n=>n.nodeType===1&&(n.matches('#dpLwCast,.lw-cast-grid')||n.querySelector('#dpLwCast,.lw-cast-grid')))))desktopCast();
    }).observe(document.body,{childList:true,subtree:true});
  }
  const catalogue=!location.pathname.startsWith('/event') && !!document.querySelector('main #hero,main #catalog,main .streamcard,main #rows') && !document.querySelector('input[type=password]');
  if(!couch && catalogue){
    document.documentElement.classList.add('dp-desktop');
    const nav=document.createElement('nav');
    nav.id='dp-pc-rail';nav.setAttribute('aria-label','Desktop navigation');
    const brand=document.createElement('div');brand.className='dp-pc-brand';brand.innerHTML='<span class="dp-pc-brand-mark">D</span><span>Dekhopur</span>';nav.append(brand);
    const entries=[['⌂','Home','/'],['▦','Browse','/browse'],['◇','Anime','/browse?category=anime'],['⌕','Search','/browse#search'],['◷','Continue','/continue'],['＋','My list','/my-list'],['✦','Events','https://dekhopur.com/event'],['●','Profiles','/profiles']];
    const paths=[
      'M3 10 12 3l9 7v11h-6v-7H9v7H3Z',
      'M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z',
      'M12 2 2 12l10 10 10-10ZM10 9l5 3-5 3Z',
      'M17 10a7 7 0 1 1-14 0 7 7 0 0 1 14 0ZM15 15l6 6',
      'M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0ZM10 8l6 4-6 4Z',
      'M5 3h14v18l-7-5-7 5Z',
      'M3 6h18v4a2 2 0 0 0 0 4v4H3v-4a2 2 0 0 0 0-4ZM15 6v12',
      'M16 7a4 4 0 1 1-8 0 4 4 0 1 1 8 0ZM4 21a8 7 0 0 1 16 0'
    ];
    for(const [index,[,title,href]] of entries.entries()){
      const a=document.createElement('a'),i=document.createElement('span'),label=document.createElement('span');i.innerHTML='<svg aria-hidden="true" width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" stroke-linecap="round"><path d="'+paths[index]+'"/></svg>';label.textContent=title;a.href=href;a.append(i,label);a.setAttribute('aria-label',title);a.title=title;
      const dest=new URL(href,location.origin==='null'?'https://dekhopur.fun':location.origin);if(dest.pathname===location.pathname&&dest.search===location.search&&dest.hash===location.hash)a.setAttribute('aria-current','page');
      if(title==='Profiles')a.classList.add('dp-pc-bottom');nav.append(a);
    }
    document.body.append(nav);
    if(!reduce.matches)document.querySelector('main')?.classList.add('dp-pc-panel');
  }
  // Desktop event edition. Reuse the live release clock, letter collection and genre picks.
  if(!couch){
    const root=document.documentElement;
    const hero=document.getElementById('dpLwBanner');
    const rail=document.getElementById('dp-pc-rail');
    const enabled=()=>root.hasAttribute('data-dp-love-war');
    const side=()=>{try{return sessionStorage.getItem('dp-lw-side-v1')==='jang'?'jang':'ishq'}catch{return 'ishq'}};
    let lastTheme,edition;
    css.textContent+=`
      html[data-pc-edition]{--pc-wine:#421323;--pc-ink:#160b12;--pc-light:#ffdda6;--dp-pc-accent:#b04757}
      html[data-pc-edition=jang]{--pc-wine:#344951;--pc-ink:#0a141d;--pc-light:#ffd295;--dp-pc-accent:#966141}
      html[data-pc-edition] #dp-pc-rail{background:linear-gradient(172deg,var(--pc-wine),var(--pc-ink) 55%)!important;border-color:#dfb47340}
      html[data-pc-edition] #dp-pc-rail .dp-pc-brand{color:var(--pc-light);font-family:Georgia,serif;letter-spacing:.01em}
      #dp-pc-rail .pc-edition-link{color:var(--pc-light);border:1px solid #dbac6640;font-family:Georgia,serif}
      html[data-pc-edition] .dp-pc-card:hover{outline:1px solid var(--pc-light);outline-offset:2px}
      html[data-pc-edition] #dpLwCast button.dp-first-look{background:linear-gradient(135deg,var(--pc-wine),var(--pc-ink))!important}
      html[data-pc-edition] main :is(#dpLwBanner,#dpLwCast,#dpLwRibbon){box-sizing:border-box!important;max-width:100%!important;width:100%!important;margin-inline:0!important;left:auto!important;transform:none!important}
      .pc-post{position:relative;z-index:3;text-align:center;padding:24px 12px;color:var(--pc-light);display:grid;justify-items:center;gap:16px}
      .pc-post small,#pc-reveal small{font:600 11px/1.6 'Segoe UI',sans-serif;letter-spacing:.24em;text-transform:uppercase;color:var(--pc-light)}
      .pc-post .pc-envelope{position:relative;width:min(76%,330px);aspect-ratio:1.85;border:1px solid #edcb8866;background:linear-gradient(35deg,#0002 49.5%,#ffdf993d 50%,transparent 50.5%),linear-gradient(-35deg,#0002 49.5%,#ffdf993d 50%,transparent 50.5%),linear-gradient(150deg,var(--pc-wine),var(--pc-ink));box-shadow:0 24px 48px #0006;cursor:pointer;transform:rotate(-5deg);transition:transform .35s}
      .pc-post .pc-envelope:hover,.pc-post .pc-envelope:focus-visible{transform:rotate(0) translateY(-6px)}
      .pc-envelope span{display:grid;place-items:center;position:absolute;inset:0;margin:auto;width:58px;height:58px;border-radius:50%;font:italic 34px Georgia;color:#ffd89f;background:radial-gradient(circle at 32% 20%,#ae4940,#670f20 76%);box-shadow:0 4px 14px #0009,inset 0 0 0 4px #701926,inset 0 0 0 5px #eeae7370}
      .pc-post p{margin:0;max-width:310px;font:italic 17px/1.5 Georgia;color:#f9e5ca}
      .pc-post .pc-replay,#pc-reveal button{border:1px solid #ddb57870;border-radius:24px;padding:10px 20px;background:#10090e70;color:#ffe3b5;cursor:pointer;font:600 13px 'Segoe UI'}
      @media(min-width:950px){
        html[data-pc-edition] #dpLwBanner:not([hidden]){display:grid!important;grid-template-columns:minmax(0,1.1fr) minmax(0,1fr)!important;align-items:center;overflow:hidden;min-height:440px;background:radial-gradient(ellipse at 75% 40%,var(--pc-wine),transparent 64%),var(--pc-ink)!important}
        html[data-pc-edition] #dpLwBanner .lw-copy{grid-area:1/1!important;box-sizing:border-box;padding:36px 0 36px 5vw!important;max-width:100%!important}
        #dpLwBanner .pc-post{grid-area:1/2;width:100%;box-sizing:border-box}
      }
      @media(max-width:949px){.pc-post .pc-envelope{display:none}.pc-post{gap:8px;padding:12px}}
      #pc-reveal[open]{position:fixed;inset:0;display:grid;place-content:center;text-align:center;justify-items:center;gap:24px;box-sizing:border-box;margin:0;width:100vw;height:100vh;max-width:none;max-height:none;border:0;color:var(--pc-light);background:radial-gradient(ellipse at center,var(--pc-wine),var(--pc-ink) 74%);overflow:hidden}
      #pc-reveal strong{font:500 clamp(60px,12vw,200px)/1 Georgia;letter-spacing:-.065em;text-shadow:0 8px 54px #d6a15f33}
      #pc-reveal i{color:#dbac75}
      @media(prefers-reduced-motion:reduce){.pc-post .pc-envelope{transition:none;transform:none!important}}
    `;
    function replay(){
      if(!enabled()||document.querySelector('dialog[open]'))return;
      const scene=document.createElement('dialog');scene.id='pc-reveal';scene.setAttribute('aria-label','Love & War reveal');
      scene.innerHTML='<small>Dekhopur presents</small><strong>Love <i>&amp;</i> War</strong><small></small><button type="button">Close</button>';
      scene.querySelector('small:last-of-type').textContent=root.dataset.pcEdition==='jang'?'Jang · From the front':'Ishq · From home';
      document.body.append(scene);
      const timer=setTimeout(()=>scene.close(),3600);
      scene.onclose=()=>{clearTimeout(timer);scene.remove()};
      scene.querySelector('button').onclick=()=>scene.close();scene.showModal();
      if(!reduce.matches)scene.querySelector('strong').animate([{opacity:0,transform:'scale(.7)'},{opacity:1,transform:'scale(1)'}],{duration:1500,easing:'cubic-bezier(.16,1,.3,1)'});
    }
    if(hero?.querySelector('.lw-letter')){
      edition=document.createElement('aside');edition.className='pc-post';
      edition.innerHTML='<button class="pc-envelope" type="button" aria-label="Read the sealed letter"><span>&amp;</span></button><small></small><p></p><button type="button" class="pc-replay">▶  Replay reveal</button>';
      edition.querySelector('.pc-envelope').onclick=()=>hero.querySelector('.lw-letter').click();
      edition.querySelector('.pc-replay').onclick=replay;hero.append(edition);
    }
    function syncEdition(){
      const theme=enabled()?(root.dataset.lwFilm||hero?.dataset.side||side()):'off';
      if(theme!==lastTheme){
        lastTheme=theme;
        if(theme==='off'){delete root.dataset.pcEdition;document.getElementById('pc-reveal')?.close()}
        else root.dataset.pcEdition=theme;
        send('edition:'+theme);
      }
      if(rail){
        let link=rail.querySelector('.pc-edition-link');
        if(!enabled())link?.remove();
        else if(!link){
          link=document.createElement('a');link.href='/?event=love-war';link.className='pc-edition-link';link.title='Love & War';
          link.innerHTML='<span>✦</span><span>Love &amp; War</span>';
          if(edition)link.onclick=e=>{e.preventDefault();hero.scrollIntoView({behavior:reduce.matches?'instant':'smooth'});replay()};
          rail.querySelector('.dp-pc-brand').after(link);
        }
      }
      if(!edition)return;
      let seals=0;try{const list=JSON.parse(sessionStorage.getItem('dp-lw-tickets-2027-v1')||'[]');if(Array.isArray(list))seals=Math.min(3,new Set(list).size)}catch{}
      edition.querySelector('small').textContent=(theme==='jang'?'From the front':'From home')+' · '+seals+'/3 seals';
      edition.querySelector('p').textContent=seals===3?'All three letters are yours.':'Open letters on three different title pages to collect the seals.';
    }
    const watch=new MutationObserver(syncEdition);
    watch.observe(root,{attributes:true,attributeFilter:['data-dp-love-war','data-lw-film']});
    if(hero)watch.observe(hero,{attributes:true,attributeFilter:['data-side']});
    window.addEventListener('pageshow',syncEdition);syncEdition();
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
  // Let WebView2 handle native lazy loading. Only track changes relevant to PiP.
  let pipTimer;
  new MutationObserver(records=>{
    for(const record of records)for(const list of [record.addedNodes,record.removedNodes]){
      for(const node of list)if(node.nodeName==='VIDEO'||(node.childElementCount && node.querySelector('video'))){
        clearTimeout(pipTimer);pipTimer=setTimeout(refreshPip,120);return;
      }
    }
  }).observe(document.body,{childList:true,subtree:true});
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

(() => {
  'use strict';
  if(window.__dpCouch || window.dpGraphics)return;
  const root=document.documentElement,hero=document.querySelector('#dpLwBanner .pc-post')?.parentElement;
  const reduce=matchMedia('(prefers-reduced-motion: reduce)');
  const style=document.createElement('style');
  style.textContent=`
    #dpLwBanner .pc-landscape,#pc-reveal .pc-landscape{position:absolute;inset:0;overflow:hidden;pointer-events:none;isolation:isolate;z-index:0;contain:strict}
    #dpLwBanner .lw-copy,#pc-reveal>:not(.pc-landscape){position:relative;z-index:2}
    .pc-landscape>svg{position:absolute;inset:0;width:100%;height:100%;transition:opacity .6s;opacity:0}
    [data-pc-edition=ishq] .pc-landscape .pc-rose,[data-pc-edition=jang] .pc-landscape .pc-steel{opacity:1}
    .pc-landscape:after{content:"";position:absolute;inset:0;background:linear-gradient(90deg,#0d0811e6,#0d061236 50%,#13091844),linear-gradient(0deg,#0c0814aa,transparent 35%,#100c1836)}
    #pc-reveal .pc-landscape:after{background:radial-gradient(ellipse,#090611b8,#08060e44)}
    #dpLwBanner .pc-post p,#dpLwBanner .pc-post small{text-shadow:0 1px 5px #000,0 0 18px #000}
    #dpLwBanner .lw-particles,#dpLwBanner .lw-aura{display:none!important}
    .pc-landscape .pc-drift{position:absolute;top:-10%;width:14px;height:10px;border-radius:90% 0 85% 10%;background:linear-gradient(155deg,#ffceaa,#e65566 62%,#a6274c);animation:pc-fall var(--period) linear infinite var(--delay);opacity:0}
    [data-pc-edition=jang] .pc-landscape .pc-drift{top:auto;bottom:-8%;background:#ffcc75;border-radius:100%;width:3px;height:7px;box-shadow:0 0 8px #ff7223;animation-name:pc-rise}
    @keyframes pc-fall{0%{transform:translate3d(0,0,0) rotate(0)}22%{opacity:.76}50%{transform:translate3d(48px,34vh,0) rotate(200deg) rotateX(60deg)}90%{opacity:.25}100%{transform:translate3d(-40px,115vh,0) rotate(520deg);opacity:0}}
    @keyframes pc-rise{0%{transform:translate3d(0,0,0)}12%{opacity:1}75%{opacity:.55}100%{transform:translate3d(130px,-110vh,0) rotate(35deg);opacity:0}}
    #dpLwBanner .pc-landscape .pc-travel,#pc-reveal .pc-landscape .pc-travel{position:absolute;inset:auto auto 12% 0;width:240px;height:28px;animation:pc-cross 34s linear -12s infinite}
    @keyframes pc-cross{from{transform:translate3d(-250px,0,0)}to{transform:translate3d(105vw,0,0)}}
    [data-pc-edition=jang] .pc-landscape .pc-travel{display:none}
    .pc-landscape.paused *{animation-play-state:paused!important}
    html[data-pc-light] .pc-landscape :is(.pc-drift,.pc-travel),html[data-pc-trim] .pc-landscape .pc-extra{display:none}
    html[data-pc-light] .pc-landscape>svg{transition:none}
    html[data-pc-light] .dp-pc-card,html[data-pc-trim] .dp-pc-card{transform:none!important;transition:none}
    #pc-fps{position:fixed;top:10px;right:14px;pointer-events:none;z-index:2147483647;font:600 13px/1.4 Consolas,monospace;background:#070812e6;color:#abffcf;padding:5px 10px;border-radius:7px}
    @media(max-width:949px){#dpLwBanner .pc-landscape:after{background:#0e0711a6}}
  `;
  document.head.append(style);
  // Original vector panoramas. Each scene is rasterized by the compositor at the current window size.
  function panorama(war,prefix){
    const id=prefix+(war?'j':'i');
    const colors=war?['#091831','#3a596b','#dd8d57','#252533','#0a1522']:['#380f35','#a9435d','#ffb472','#61243d','#240e21'];
    let stars='',trees='',lights='';
    for(let i=1;i<=64;i++){
      stars+='<circle cx="'+(i*457%1600)+'" cy="'+(i*i*31%270)+'" r="'+(i%3*.48+.5)+'"/>';
      trees+='<path transform="translate('+i*26+' 504) scale('+(0.45+(i*17%13)/12)+')" d="M0 0l12-48 12 48h-7l11 24h-32L7 0Z"/>';
      lights+='<rect x="'+(i*251%1600)+'" y="'+(420+i*97%77)+'" width="'+(i%4+1)+'" height="2"/>';
    }
    return `<svg class="${war?'pc-steel':'pc-rose'}" viewBox="0 0 1600 600" preserveAspectRatio="none" aria-hidden="true">
    <defs><linearGradient id="${id}s" x2="0" y2="1"><stop stop-color="${colors[0]}"/><stop offset=".41" stop-color="${colors[1]}"/><stop offset=".64" stop-color="${colors[2]}"/><stop offset="1" stop-color="${colors[4]}"/></linearGradient>
    <radialGradient id="${id}h"><stop stop-color="#fff5cf"/><stop offset=".22" stop-color="#ffce89" stop-opacity=".55"/><stop offset="1" stop-color="#ffac78" stop-opacity="0"/></radialGradient></defs>
    <rect width="1600" height="600" fill="url(#${id}s)"/><g fill="#fff5de" opacity=".64">${stars}</g>
    <circle cx="868" cy="278" r="315" fill="url(#${id}h)"/><circle cx="868" cy="278" r="61" fill="#ffe8bb"/>
    <path fill="#ffdec2" opacity=".25" d="M0 209L890 226 350 238H0ZM1600 139L970 163 1600 155ZM630 290L1300 252 1070 282Z"/>
    <path fill="${colors[3]}" opacity=".62" d="M0 300L311 179 519 307 614 263 733 319 829 306 938 338 1100 262 1260 314 1450 154 1600 218V420H0Z"/>
    <path fill="${colors[4]}" opacity=".7" d="M0 318L239 260 582 360 784 348 999 380 1280 303 1374 333 1600 223V424H0Z"/>
    <path fill="${colors[3]}" d="M0 390Q416 350 840 409T1600 338V600H0Z"/>
    <g fill="#ffcd78">${lights}</g>
    ${war?'<g fill="#ffd6a3" opacity=".26"><path d="M1090 460L750 35 663 45Z M1260 460L1480 10 1580 10Z M545 455L760 112 678 103Z"/></g><path fill="#101c2c" d="M728 147l35-5 27-26 9 1-13 24 32-2 11-10h5l-4 15 4 15h-5l-11-10-32-2 13 24-9 1-27-26Z"/>':'<path stroke="#29122a" stroke-width="3" fill="none" d="M711 188q11-6 20 3 6-12 21-10M770 150q9-4 15 2 8-9 15-7M992 222q10-6 17 2 6-9 16-7"/>'}
    <g fill="${colors[4]}">${trees}<path d="M0 506H1600V600H0Z"/></g></svg>`;
  }
  function landscape(prefix){
    const layer=document.createElement('div');layer.className='pc-landscape';layer.setAttribute('aria-hidden','true');
    layer.innerHTML=panorama(false,prefix)+panorama(true,prefix)+`<svg class="pc-travel" style="opacity:1" viewBox="0 0 240 28"><defs><pattern id="${prefix}cars" width="52" height="24" patternUnits="userSpaceOnUse"><rect width="51" height="24" rx="4" fill="#190f1a"/><path d="M6 10h40" stroke="#ffc66f" stroke-width="7" stroke-dasharray="6 4"/></pattern></defs><rect width="208" height="24" fill="url(#${prefix}cars)"/><path d="M208 24V2h12v10h12V7h4v17Z" fill="#150c16"/><circle cx="236" cy="17" r="2" fill="#ffffc9"/></svg>`;
    for(let i=0;i<10;i++){
      const dot=document.createElement('i');dot.className='pc-drift'+(i>=4?' pc-extra':'');
      dot.style.cssText='left:'+(i*37%100)+'%;--period:'+(9+i%8)+'s;--delay:-'+(i*2.47%13)+'s';
      layer.append(dot);
    }
    return layer;
  }
  const layer=hero?landscape('pcHome'):null;
  if(layer)hero.prepend(layer);
  let visible=false,frame=0,start=null,count=0,slow=0,fast=0,trim=false;
  const meter=document.createElement('div');meter.id='pc-fps';meter.textContent='UI · — FPS';meter.setAttribute('aria-hidden','true');
  let mode='auto',show=false;
  try{mode=localStorage.getItem('pc-effects')==='light'?'light':'auto';show=localStorage.getItem('pc-meter')==='1'}catch{}
  function sample(t){
    if(start===null)start=t;
    else count++;
    if(t-start>=1000){
      const fps=Math.round(count*1000/(t-start));
      if(show)meter.textContent='UI · '+fps+' FPS';
      slow=fps<108?slow+1:0;fast=fps>=117?fast+1:0;
      if(slow>=2&&!trim){trim=true;root.setAttribute('data-pc-trim','')}
      if(fast>=8&&trim){trim=false;root.removeAttribute('data-pc-trim')}
      start=t;count=0;
    }
    frame=requestAnimationFrame(sample);
  }
  function refresh(){
    if(!show){trim=true;root.setAttribute('data-pc-trim','')}
    const light=mode==='light'||reduce.matches;
    root.toggleAttribute('data-pc-light',light);
    const active=visible&&!document.hidden&&root.hasAttribute('data-pc-edition')&&!document.querySelector('dialog[open]');
    layer?.classList.toggle('paused',!active||light);
    if(show&&!meter.isConnected)document.body.append(meter);
    if(!show)meter.remove();
    const running=!document.hidden&&show;
    if(running&&!frame){start=null;count=slow=fast=0;frame=requestAnimationFrame(sample)}
    if(!running&&frame){cancelAnimationFrame(frame);frame=0}
  }
  window.dpGraphics=action=>{
    if(action==='meter')show=!show;
    if(action==='effects')mode=mode==='auto'?'light':'auto';
    if(action)try{localStorage.setItem('pc-effects',mode);localStorage.setItem('pc-meter',show?'1':'0')}catch{}
    refresh();return mode+(show?'+fps':'');
  };
  if(hero){
    new IntersectionObserver(([entry])=>{visible=entry.isIntersecting;refresh()}).observe(hero);
    new MutationObserver(refresh).observe(root,{attributes:true,attributeFilter:['data-pc-edition']});
    const dialogs=new MutationObserver(refresh);
    const track=d=>{
      if(d.id==='pc-reveal'&&!d.querySelector('.pc-landscape'))d.prepend(landscape('pcReplay'));
      dialogs.observe(d,{attributes:true,attributeFilter:['open']});
    };
    document.querySelectorAll('dialog').forEach(track);
    new MutationObserver(records=>{
      let changed=false;
      for(const r of records){
        for(const n of r.addedNodes)if(n.nodeName==='DIALOG'){track(n);changed=true}
        for(const n of r.removedNodes)if(n.nodeName==='DIALOG')changed=true;
      }
      if(changed)refresh();
    }).observe(document.body,{childList:true});
  }
  document.addEventListener('visibilitychange',refresh);
  reduce.addEventListener('change',refresh);
  refresh();
})();
