(function () {
  'use strict';
  if (window.__dpNativeRemote) return;
  const SELECTOR = 'a[href],button,input,textarea,select,[role="button"],[role="menuitem"],[role="option"],[tabindex]:not([tabindex="-1"]),[onclick],video,iframe';
  const PLAYER = 'video,iframe';
  const PLAYER_CONTROLS = 'button,[role="button"],[role="slider"],input[type="range"],[aria-label],[title],[data-player-control]';
  const style = document.createElement('style');
  style.textContent = '.dp-native-tv-focus{outline:3px solid #ed0925!important;outline-offset:-3px!important;box-shadow:0 0 0 3px #ed0925!important}.dp-native-tv-rail-hidden{visibility:hidden!important;pointer-events:none!important}';
  (document.head || document.documentElement).appendChild(style);
  // TV-only visual treatment: preserve the site's existing content and routes.
  const tvStyle=document.createElement('style');
  tvStyle.id='dekhopur-tv-theme';
  tvStyle.textContent=`
    :root{--dp-tv-accent:#e50925;scroll-behavior:smooth}
    html,body{overscroll-behavior:none}
    body{background:#09090c!important}
    .dp-native-tv-focus{outline:3px solid var(--dp-tv-accent)!important;outline-offset:3px!important;border-radius:9px!important;box-shadow:0 0 0 1px rgba(255,255,255,.45),0 8px 28px rgba(0,0,0,.65)!important;transition:none!important;z-index:15;position:relative}
    a[href] img,button img{transition:transform .16s ease,filter .16s ease}
    .dp-native-tv-focus img{filter:brightness(1.09)}
    aside,nav,[role="navigation"]{transition:opacity .2s ease,transform .2s ease}
    .dp-native-tv-rail-hidden{opacity:0!important;visibility:hidden!important;pointer-events:none!important;transform:translateX(-20px)!important}
    html body *{cursor:none!important}
    :focus-visible{outline-color:var(--dp-tv-accent)}
    @media (prefers-reduced-motion:reduce){.dp-native-tv-focus,a[href] img,button img{transition:none!important;scroll-behavior:auto!important}}
  `;
  (document.head||document.documentElement).appendChild(tvStyle);

  let selected = null, rail = null, railOpen = false, beforeRail = null;
  let playerIdleTimer = null;
  function playerContainer() {
    const surface = playerSurface();
    return surface && (surface.closest('[data-player],#player,.player,.video-player,.plyr,.jwplayer,.dp-anime-cinema') || surface.parentElement);
  }
  function wakePlayer() {
    const container = playerContainer();
    if (!container) return;
    container.classList.remove('dp-tv-idle');
    if (playerIdleTimer) clearTimeout(playerIdleTimer);
    playerIdleTimer = setTimeout(() => {
      if (container.querySelector('dialog[open],[aria-expanded=true]')) return;
      container.classList.add('dp-tv-idle');
    }, 3500);
  }
  const idleStyle = document.createElement('style');
  idleStyle.textContent = '.dp-tv-idle .vjs-control-bar,.dp-tv-idle .controls,.dp-tv-idle .player-controls,.dp-tv-idle .plyr__controls,.dp-tv-idle .jw-controls,.dp-tv-idle [data-player-controls]{opacity:0!important;pointer-events:none!important;transition:opacity .2s ease!important}';
  (document.head || document.documentElement).appendChild(idleStyle);
  function rect(e) { return e.getBoundingClientRect(); }
  function shown(e) {
    if (!e || !e.isConnected || e.disabled || e.getAttribute('aria-disabled') === 'true') return false;
    const r = rect(e), s = getComputedStyle(e);
    return r.width > 1 && r.height > 1 && s.display !== 'none' && s.visibility === 'visible' &&
      !e.closest('[hidden],[inert],[aria-hidden="true"]');
  }
  function syncRail() {
    const n = Array.from(document.querySelectorAll('aside,nav,[role="navigation"]')).find(e => {
      const r = rect(e);
      return r.width > 30 && r.width < innerWidth * .35 && r.height > innerHeight * .4 && r.left < 40;
    });
    if (n !== rail) {
      if (rail) rail.classList.remove('dp-native-tv-rail-hidden');
      rail = n || null;
      railOpen = false;
    }
    if (rail) rail.classList.toggle('dp-native-tv-rail-hidden', !railOpen);
  }
  function items(scope = document) {
    return Array.from(scope.querySelectorAll(SELECTOR)).filter(e => shown(e) && (railOpen || !rail || !rail.contains(e)));
  }
  function focus(e) {
    if (!e) return null;
    if (selected) selected.classList.remove('dp-native-tv-focus');
    selected = e;
    e.classList.add('dp-native-tv-focus');
    if (!e.matches('video,iframe') && typeof e.focus === 'function') {
      if (!e.matches('a[href],button,input,textarea,select,[tabindex]')) e.setAttribute('tabindex','-1');
      e.focus({preventScroll:true});
    }
    e.scrollIntoView({block:'nearest',inline:'nearest',behavior:'instant'});
    return e;
  }
  function coordinates(e) {
    const r = rect(e);
    const l = Math.max(0,r.left), t = Math.max(0,r.top);
    const right = Math.min(innerWidth,r.right), bottom = Math.min(innerHeight,r.bottom);
    if (right <= l || bottom <= t) return {action:'none'};
    return {action:'tap',x:(l+right)/2/innerWidth,y:(t+bottom)/2/innerHeight,
      left:l/innerWidth,top:t/innerHeight,right:right/innerWidth,bottom:bottom/innerHeight};
  }
  function choose(dir, current, candidates) {
    const r = rect(current), x = r.left + r.width/2, y = r.top + r.height/2;
    let best = null, score = Infinity;
    const horizontal = dir === 'left' || dir === 'right';
    for (const e of candidates) {
      if (e === current || current.contains(e) || e.contains(current)) continue;
      const q = rect(e), dx = q.left+q.width/2-x, dy = q.top+q.height/2-y;
      const primary = dir==='left'?-dx:dir==='right'?dx:dir==='up'?-dy:dy;
      const cross = Math.abs(horizontal?dy:dx);
      if (primary <= 1) continue;
      const aligned = horizontal ? q.bottom > r.top && q.top < r.bottom : q.right > r.left && q.left < r.right;
      const rank = primary + cross*3 + (aligned?0:Math.max(r.width,r.height)*2);
      if (rank < score) { best=e; score=rank; }
    }
    return best;
  }
  function currentVideo() {
    const videos = Array.from(document.querySelectorAll('video')).filter(shown).filter(v => {
      const r = rect(v);
      const player = v.closest('.dp-anime-cinema,#player,.screen,[data-player]');
      return r.bottom > 0 && r.right > 0 && r.top < innerHeight && r.left < innerWidth &&
        (r.width*r.height > innerWidth*innerHeight*.12 || !!player);
    });
    return videos.find(v=>!v.paused && !v.ended) || videos[0] || null;
  }
  function media(command) {
    const v = currentVideo();
    if (!v) return {action:'unhandled'};
    if(command==='play' || (command==='toggle' && v.paused)) {
      const result=v.play(); if(result && result.catch) result.catch(()=>{});
    } else if(command==='pause' || command==='toggle' || command==='stop') {
      v.pause(); if(command==='stop' && Number.isFinite(v.duration)) v.currentTime=0;
    } else if (command==='rewind' || command==='forward') {
      if (Number.isFinite(v.duration)) v.currentTime=Math.max(0, Math.min(v.duration,v.currentTime+(command==='rewind'?-10:10)));
    }
    return {action:'handled'};
  }
  function playerSurface() {
    const candidates = Array.from(document.querySelectorAll('video,iframe')).filter(shown);
    return candidates.find(e => { const r=rect(e); return r.width>innerWidth*.45 && r.height>innerHeight*.35; }) || null;
  }
  function playerControls() {
    const surface=playerSurface();
    if (!surface) return [];
    const parent=surface.closest('[data-player],#player,.player,.video-player,.plyr,.jwplayer,.dp-anime-cinema') || surface.parentElement;
    if (!parent) return [];
    return [surface, ...Array.from(parent.querySelectorAll(PLAYER_CONTROLS)).filter(e=>shown(e)&&!e.contains(surface))];
  }
  function handle(command) {
    if (window.__dpCinemaKey && window.__dpCinemaKey(command)) return {action:'handled'};
    if (command==='ok' && window.__dpCinemaKey && document.activeElement.matches('#menu a,.tile,#openTitle')) {
      document.activeElement.click();
      return {action:'handled'};
    }
    syncRail();
    wakePlayer();
    if (['play','pause','toggle','stop','rewind','forward'].includes(command)) return media(command);
    const active=document.activeElement;
    // Text entry and the platform's native select popup keep their normal key handling.
    if(command!=='ok' && active && active.matches('input:not([type=button]):not([type=submit]):not([type=checkbox]):not([type=radio]),textarea,select')) return {action:'unhandled'};
    const controls=!railOpen?playerControls():[];
    const candidates=controls.length?controls:items(railOpen&&rail?rail:document);
    if (!shown(selected) || (controls.length && !controls.includes(selected))) selected=shown(active)&&candidates.includes(active)?active:null;
    if(command==='ok') {
      if (!selected) {focus(candidates[0]); return {action:'handled'};}
      if (selected.matches('iframe')) { selected.focus({preventScroll:true}); return {action:'embedded'}; }
      if (selected.matches('video')) return media('toggle');
      return coordinates(selected);
    }
    if (!['up','down','left','right'].includes(command)) return {action:'unhandled'};
    if(railOpen&&rail&&command==='right') {
      railOpen=false;syncRail();focus(shown(beforeRail)?beforeRail:items()[0]);return {action:'handled'};
    }
    if (!selected) {focus(candidates.find(e=>{const r=rect(e);return r.bottom>0&&r.top<innerHeight&&r.right>0&&r.left<innerWidth;})||candidates[0]);return {action:'handled'};}
    const next=choose(command,selected,candidates);
    if(next) focus(next);
    else if(command==='left'&&rail&&!railOpen && !selected.matches(PLAYER)){
      beforeRail=selected;railOpen=true;syncRail();focus(items(rail)[0]);
    } else if(command==='down'||command==='up') scrollBy(0,(command==='down'?1:-1)*innerHeight*.68);
    return {action:'handled'};
  }
  document.addEventListener('pointerdown', wakePlayer, {passive:true});
  document.addEventListener('focusin', e => {
    if (e.target.matches && e.target.matches(SELECTOR) && shown(e.target) && e.target!==selected) {
      if(selected)selected.classList.remove('dp-native-tv-focus');
      selected=e.target;selected.classList.add('dp-native-tv-focus');
    }
  },true);
  document.addEventListener('click', e => {
    if(railOpen&&rail&&rail.contains(e.target)) {
      railOpen=false;syncRail();requestAnimationFrame(()=>focus(items().find(e=>!rail.contains(e))));
    }
  },true);
  const arrows = {ArrowLeft:'left', ArrowRight:'right', ArrowUp:'up', ArrowDown:'down'};
  window.addEventListener('keydown', event => {
    if (!arrows[event.key] || event.altKey || event.ctrlKey || event.metaKey) return;
    if (handle(arrows[event.key]).action === 'handled') {
      event.preventDefault();
      event.stopImmediatePropagation();
    }
  }, true);
  window.__dpNativeRemote = {handle};
  syncRail();
  wakePlayer();
})();

