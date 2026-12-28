// Enhance only the authenticated TV lounge. Preserve the site's title links and artwork loader.
(() => {
  if (location.pathname==='/continue' && document.querySelector('#catalog')) {
    const cards=document.createElement('style');
    cards.textContent=`
      html body #catalog{display:grid!important;grid-template-columns:repeat(4,minmax(0,1fr))!important;gap:1.4vw!important}
      html body #catalog .streamcard{position:relative!important;display:flex!important;flex-direction:column;justify-content:flex-end;width:100%!important;max-width:none!important;height:21vh!important;padding:1vw!important;overflow:hidden;border-radius:.85vw;background:#191920;isolation:isolate;box-sizing:border-box}
      html body #catalog .streamcard img{position:absolute!important;inset:0;width:100%!important;height:100%!important;object-fit:cover;object-position:center 28%;z-index:-2}
      #catalog .streamcard:before{content:'';position:absolute;inset:0;z-index:-1;background:linear-gradient(0deg,#060609,#07070aca 30%,transparent)}
      html body #catalog .streamcard :is(span,small){white-space:nowrap;overflow:hidden;text-overflow:ellipsis;max-width:100%;color:white!important;font-size:1.15vw!important}
    `;
    document.head.append(cards);
    return;
  }
  const menu = document.querySelector('#menu .dest')?.parentElement;
  const rows = document.getElementById('rows');
  const home = document.body.classList.contains('cinema-home');
  if (!menu || !rows || !document.getElementById('feature') || menu.dataset.cinematic) return;
  menu.dataset.cinematic = '1';
  const style = document.createElement('style');
  style.textContent = `
  body #menu[data-cinematic]{position:fixed;inset:0 auto 0 0;flex-direction:column;justify-content:center;align-items:stretch;
    width:19vw;padding:3vh 1vw;gap:4vh;overflow:hidden;border:none;z-index:10;background:none;pointer-events:none}
  #menu[data-cinematic]::before{content:"";position:absolute;inset:0;background:linear-gradient(90deg,#08080bfF 70%,#08080bef);opacity:0;transition:opacity 180ms;z-index:-1}
  #menu[data-cinematic]:focus-within::before{opacity:1}
  body #menu[data-cinematic] :is(.dest,.personal){display:flex;flex-direction:column;align-items:stretch;gap:1vh;margin:0;padding:0;border:none}
  body #menu[data-cinematic] a{display:flex;align-items:center;height:8vh;gap:1vw;padding:0 1vw;white-space:nowrap;pointer-events:auto;font:600 1.39vw system-ui;color:#eee;border-radius:.65vw}
  #menu[data-cinematic]:not(:focus-within) a{width:4vw;overflow:hidden;background:transparent;box-shadow:none}
  #menu[data-cinematic] :is(svg,img){width:2vw;height:2vw;flex:none}
  #menu[data-cinematic] a[aria-current=page] svg{color:#ff304b}
  #menu[data-cinematic] a:focus{background:#ad0922;color:white}
  body #menu[data-cinematic] .nav-text{opacity:0;transform:translateX(-.6vw);transition:opacity 160ms,transform 160ms}
  body #menu[data-cinematic]:focus-within .nav-text{opacity:1;transform:none}
  body{--side:6vw}
  body.cinema-home{display:block;height:auto;overflow-x:hidden;overflow-y:auto;background:#09090c;isolation:isolate}
  body.cinema-home main{display:block;overflow:visible;min-height:100vh;background:none;padding-bottom:4vh}
  body.cinema-home #feature{display:flex;position:relative;isolation:auto;overflow:visible;background:none;height:43vh;align-items:center}
  body.cinema-home #feature[hidden]{display:none}
  body.cinema-home #feature :is(#art,.stage-image,.stage-image.portrait){position:fixed;inset:0 0 auto auto;width:87vw;height:87vh;object-fit:cover;object-position:center 28%;filter:none;z-index:-3}
  body.cinema-home #feature .shade{position:fixed;inset:0;z-index:-2;background:linear-gradient(90deg,#08080b 6%,#08080bd9 24%,transparent 73%),linear-gradient(0deg,#08080b 9%,#08080bd6 32%,transparent 74%)}
  body.cinema-home .caption{padding:1vh 0 0 7vw;max-width:51vw}
  body.cinema-home #featureName{font-size:3.6vw;line-height:1.04}
  body.cinema-home #overview{margin:.7vh 0;font-size:1.21vw}
  body.cinema-home #openTitle{background:white;color:#121216;border-radius:3vw;padding:.56em 1.4em}
  body.cinema-home #rows{overflow:visible;padding:0}
  body.cinema-home #rows section{height:27.5vh;margin:0}
  body.cinema-home #rows h2{margin:0 7vw;line-height:4.4vh;font-size:1.62vw;letter-spacing:-.03em}
  body.cinema-home .rail{padding:1.1vh 2vw 1.6vh 7vw;gap:1.1vw;scroll-padding:0 2vw 0 7vw}
  body.cinema-home .rail .tile{height:19vh;flex:0 0 19vw;border:none;border-radius:.85vw;background:#191920}
  body.cinema-home .rail .tile img{width:100%;object-position:center 29%}
  body.cinema-home .rail .tile:before{background:linear-gradient(0deg,#060609fa,#07070abb 30%,transparent 85%)}
  body.cinema-home .rail .tile b{max-width:100%;font-size:1.24vw}
  body.cinema-home .rail .tile .card-meta{font-size:.98vw;color:#eee}
  body.cinema-home #rows .tile:focus{outline:.19vw solid #ff193b!important;outline-offset:.12vw!important;transform:scale(1.025)!important;transition:transform 120ms ease-out!important}
  body.cinema-home #state:not(:empty){padding:18vh 8vw}
  body.cinema-home #retry{margin-left:8vw}
  html.dp-tv #catalog .streamcard{box-sizing:border-box}
  @media(prefers-reduced-motion:reduce){body.cinema-home #rows .tile:focus{transition:none!important;transform:none!important}#menu[data-cinematic] .nav-text{transition:none}}
  `;
  document.head.append(style);
  const icons = [
    'M3 10L12 3L21 10V21H15V14H9V21H3Z',
    'M3 3H10V10H3ZM14 3H21V10H14ZM3 14H10V21H3ZM14 14H21V21H14Z',
    'M12 2L15 9L22 12L15 15L12 22L9 15L2 12L9 9Z',
    'M16 16L22 22M18 10A8 8 0 1 1 2 10A8 8 0 1 1 18 10',
    'M3 6V12H9M3 12A9 9 0 1 1 5 18M12 7V12L16 14',
    'M5 3H19V21L12 16L5 21Z',
    'M16 7A4 4 0 1 1 8 7A4 4 0 1 1 16 7M4 21A8 7 0 0 1 20 21'
  ];
  const links = [...menu.querySelectorAll('a')];
  links.forEach((link,i) => {
    const label = document.createElement('span');
    label.textContent = link.getAttribute('aria-label') || link.textContent;
    label.className = 'nav-text';
    let icon = link.querySelector('img');
    if (!icon) {
      icon = document.createElementNS('http://www.w3.org/2000/svg','svg');
      icon.setAttribute('viewBox','0 0 24 24');
      icon.innerHTML = '<path fill="none" stroke="currentColor" stroke-linejoin="round" stroke-linecap="round" stroke-width="1.8" d="'+(icons[i-1]||icons[1])+'"/>';
    }
    link.replaceChildren(icon,label);
  });
  const reduced = matchMedia('(prefers-reduced-motion:reduce)');
  const cache = new Map();
  function warm(tile) {
    const img = tile?.querySelector('img');
    if (!img || !img.src) return;
    img.loading = 'eager';
    const url = img.src;
    if (cache.has(url)) return;
    const p = new Image();
    p.decoding = 'async';
    p.src = url;
    cache.set(url,p);
    if (cache.size > 6) cache.delete(cache.keys().next().value);
  }
  const feature = document.getElementById('feature');
  // The lounge inserts an already decoded image and starts its own short fade.
  new MutationObserver(() => {
    const image = feature.querySelector('#art');
    if (!image || image.dataset.timed || reduced.matches) return;
    image.dataset.timed = '1';
    for (const fade of image.getAnimations?.() || []) fade.effect.updateTiming({duration:300});
  }).observe(feature,{childList:true});
  let previous, pending;
  function move(el) {
    if (!el) return;
    el.focus({preventScroll:true});
    const behavior = reduced.matches ? 'auto' : 'smooth';
    if (menu.contains(el)) return;
    if (home && el.closest('.rail')) {
      const rail = el.parentElement;
      rail.scrollTo({left:Math.max(0,el.offsetLeft - rail.firstElementChild.offsetLeft - innerWidth*.20),behavior});
      const section = rail.parentElement;
      const top = section.getBoundingClientRect().top + scrollY;
      window.scrollTo({top:section===rows.firstElementChild?0:Math.max(0,top-innerHeight*.36),behavior});
    } else el.scrollIntoView({block:'nearest',inline:'nearest',behavior});
  }
  document.addEventListener('focusin', e => {
    const tile = e.target.closest('.tile');
    if (!tile) return;
    cancelAnimationFrame(pending);
    pending = requestAnimationFrame(()=>{warm(tile);warm(tile.nextElementSibling);warm(tile.previousElementSibling)});
  });
  window.__dpCinemaKey = key => {
    const current = document.activeElement;
    const index = links.indexOf(current);
    if (index>=0) {
      if (key==='right'||key==='back') move(previous?.isConnected?previous:rows.querySelector('.tile')||document.getElementById('search'));
      else if(key==='down'||key==='up') move(links[index+(key==='up'?-1:1)]);
      else if(key!=='left') return false;
      return true;
    }
    if (key==='back') return false;
    const rail = current.closest('.rail');
    if (key==='left' && (current.id==='openTitle'||(rail && !current.previousElementSibling) ||
        (current.closest('.grid') && current.offsetLeft===current.parentElement.firstElementChild.offsetLeft) ||
        current===document.querySelector('#filters button'))) {
      previous=current;
      move(menu.querySelector('[aria-current=page]')||links[1]);
      return true;
    }
    if (!home) return false;
    if (current.id==='openTitle' && key==='down') {move(rows.querySelector('.tile'));return true}
    if (!rail) return false;
    if (key==='left'||key==='right') move(key==='left'?current.previousElementSibling:current.nextElementSibling);
    else if (key==='up'||key==='down') {
      const section=rail.parentElement;
      const next=(key==='up'?section.previousElementSibling:section.nextElementSibling)?.querySelector('.rail');
      if (next) {
        const col=Array.prototype.indexOf.call(rail.children,current);
        move(next.children[col]||next.lastElementChild);
      } else if (key==='up') move(document.getElementById('openTitle'));
    } else return false;
    return true;
  };
  if (!home) return;
  // Reuse the lounge artwork loader for titles already in a shelf.
  async function addHistory() {
    const result=await fetch('/api/home-continue',{cache:'no-store'});
    if (!result.ok) return;
    const history=await result.json();
    if (!Array.isArray(history)||!history.length) return;
    const section=document.createElement('section'), rail=document.createElement('div'), heading=document.createElement('h2');
    heading.textContent='Continue Watching';
    rail.className='rail';
    section.append(heading,rail);
    for (const t of history.slice(0,20)) {
      if (!t?.id || !t.title) continue;
      const a=document.createElement('a'), img=new Image(), title=document.createElement('b'), info=document.createElement('small');
      const q=new URLSearchParams({id:t.id});
      if (t.seconds>0 && t.seconds<=86400) q.set('progress',Math.floor(t.seconds));
      const series=t.season && t.episode;
      if (series) {
        q.set('season',t.season); q.set('episode',t.episode); q.set('resume','1');
        if(['primary','sub','dub','hindi','server2','nexstream'].includes(t.mode))q.set('mode',t.mode);
      } else q.set('play','1');
      a.href='/title?'+q+(series?'#episodes':'#player');
      a.className='tile';
      info.className='card-meta';
      info.textContent=(series?'S'+t.season+' · E'+t.episode+'   ':'')+(t.seconds>=60?Math.floor(t.seconds/60)+' min saved':'Resume');
      title.textContent=t.title;
      img.alt=''; img.loading='lazy'; img.decoding='async';
      img.onerror=()=>{img.onerror=null;img.src='/poster?v=7&id='+encodeURIComponent(t.id)};
      img.src=/^https:\/\/|^\/(?!\/)/.test(t.poster_url)?t.poster_url:'/poster?v=7&id='+encodeURIComponent(t.id);
      a.append(img,info,title);
      a.onfocus=()=>{
        const match=[...rows.querySelectorAll('.tile')].find(x=>x.getAttribute('href')==='/title?id='+encodeURIComponent(t.id));
        if(match) match.dispatchEvent(new Event('focus'));
        else showHistory(t,img.src,a);
      };
      rail.append(a);
    }
    if(rail.childElementCount)rows.firstElementChild.after(section);
  }
  async function showHistory(t,url,a) {
    const img=new Image();
    img.src=t.backdrop_url || url;
    try { await img.decode() } catch {return}
    if(document.activeElement!==a)return;
    img.className='stage-image'; img.id='art'; img.alt='';
    feature.querySelector('#art')?.replaceWith(img);
    if(!reduced.matches)img.animate([{opacity:0},{opacity:1}],300);
    document.getElementById('featureName').textContent=t.title;
    document.getElementById('meta').textContent='Continue Watching';
    document.getElementById('overview').textContent=t.overview||'';
    document.getElementById('openTitle').href=a.href;
  }
  const observer=new MutationObserver(start);
  function start(){
    if (!rows.querySelector('.tile')) return;
    observer.disconnect();
    warm(rows.querySelector('.tile'));
    addHistory().catch(()=>{});
  }
  observer.observe(rows,{childList:true});
  start();
})();
