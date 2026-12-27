/* Dekhopur Android TV cinematic skin: injected only in trusted TV WebView. */
(() => {
  if (window.__dpCinema || !location.pathname.startsWith('/tv')) return;
  window.__dpCinema = true;
  const css = document.createElement('style');
  css.id = 'dp-cinema';
  css.textContent = `
    :root{--dp-cinema-red:#e50925;--dp-rail-width:74px}
    html{scroll-behavior:smooth;scroll-padding-top:24px}
    body{background:#08090c!important;color:#f8f8fa!important;overflow-x:hidden!important}
    html body *{cursor:none!important}
    body::before{content:"";position:fixed;inset:0;background-image:var(--dp-cinema-backdrop,none);background-size:cover;background-position:center 25%;opacity:.19;pointer-events:none;z-index:-1;transition:opacity .3s ease}
    body::after{content:"";position:fixed;inset:0;background:linear-gradient(90deg,rgba(5,6,10,.8),rgba(5,6,10,.25)),linear-gradient(0deg,#08090c,transparent 70%);pointer-events:none;z-index:-1}
    .dp-cinema-rail.dp-native-tv-rail-hidden{visibility:visible!important;opacity:1!important;pointer-events:auto!important;transform:none!important}\n    .dp-cinema-rail{width:var(--dp-rail-width)!important;min-width:var(--dp-rail-width)!important;overflow:hidden!important;transition:width .24s ease!important;z-index:100!important;background:rgba(8,9,12,.94)!important;backdrop-filter:none!important}
    .dp-cinema-rail.dp-cinema-expanded,.dp-cinema-rail:focus-within{width:230px!important;min-width:230px!important}
    .dp-cinema-rail:not(.dp-cinema-expanded):not(:focus-within) :is(.nav-label,.sidebar-label,[data-label]){opacity:0!important;visibility:hidden!important}
    .dp-cinema-rail:not(.dp-cinema-expanded):not(:focus-within) :is(a,button){justify-content:flex-start!important}
    .dp-cinema-row{scroll-snap-type:x proximity;scroll-behavior:smooth;overscroll-behavior-inline:contain}
    .dp-cinema-row > *{scroll-snap-align:start}
    .dp-cinema-card{border-radius:12px!important;overflow:hidden;transform:translateZ(0);contain:paint;transition:transform .18s ease,box-shadow .18s ease!important}
    .dp-cinema-card:focus-within,.dp-cinema-card.dp-native-tv-focus{transform:scale(1.035);box-shadow:0 0 0 3px var(--dp-cinema-red),0 14px 32px #0009!important}
    .dp-cinema-card img{object-fit:cover!important;display:block}
    .dp-cinema-hero{position:relative;min-height:42vh;max-height:66vh;overflow:hidden;isolation:isolate}
    .dp-cinema-hero img{object-fit:cover}
    .dp-cinema-hero::after{content:"";position:absolute;inset:0;background:linear-gradient(0deg,#08090c 0%,transparent 60%);pointer-events:none}
    .dp-cinema-crossfade{transition:opacity .3s ease!important}
    .dp-native-tv-focus{outline:3px solid var(--dp-cinema-red)!important;outline-offset:3px!important}
    @media(prefers-reduced-motion:reduce){html,.dp-cinema-row{scroll-behavior:auto!important}.dp-cinema-crossfade,.dp-cinema-card,.dp-cinema-rail{transition:none!important}}
  `;
  (document.head || document.documentElement).appendChild(css);
  const railSelectors = ['aside','[class*="sidebar"]','nav[aria-label*="side" i]'];
  const cardSelectors = ['[data-title-id]','[class*="movie-card"]','[class*="show-card"]','[class*="poster-card"]','[class*="continue-card"]'];
  let backdrop = '', lastFocus = null, pending = false;
  const preload = new Map();
  function picture(el) {
    const img = el?.querySelector?.('img[src],img[data-src]');
    return img?.currentSrc || img?.src || img?.dataset?.src || '';
  }
  function cache(src) {
    if (!src || preload.has(src) || preload.size > 32) return;
    const img = new Image(); img.decoding='async'; img.src=src; preload.set(src,img);
  }
  function setBackdrop(src) {
    if (!src || src === backdrop) return;
    backdrop=src;
    cache(src);
    document.body.style.setProperty('--dp-cinema-backdrop', 'url('+JSON.stringify(src)+')');
  }
  function decorate() {
    const rail=railSelectors.map(s=>document.querySelector(s)).find(e=>{
      if(!e)return false;
      const r=e.getBoundingClientRect();return r.left<100 && r.height>innerHeight*.45 && r.width<innerWidth*.35;
    });
    if(rail && !rail.classList.contains('dp-cinema-rail')){
      rail.classList.add('dp-cinema-rail');
      rail.addEventListener('focusin',()=>rail.classList.add('dp-cinema-expanded'));
      rail.addEventListener('focusout',()=>requestAnimationFrame(()=>{if(!rail.contains(document.activeElement))rail.classList.remove('dp-cinema-expanded')}));
    }
    const cards=document.querySelectorAll(cardSelectors.join(','));
    cards.forEach(el=>{
      el.classList.add('dp-cinema-card');
      const img=picture(el); if(img && el.getBoundingClientRect().top<innerHeight*2)cache(img);
    });
    document.querySelectorAll('[class*="row"],[class*="rail"],[class*="carousel"]').forEach(el=>{
      if(el.scrollWidth>el.clientWidth*1.25 && el.clientWidth>innerWidth*.45)el.classList.add('dp-cinema-row');
    });
    const hero=document.querySelector('[class*="hero"],[class*="banner"]');
    if(hero && hero.getBoundingClientRect().width>innerWidth*.6)hero.classList.add('dp-cinema-hero');
  }
  function focused(e) {
    const card=e.target.closest?.(cardSelectors.join(','));
    if(card){lastFocus=card;setBackdrop(picture(card));}
  }
  document.addEventListener('focusin',focused,true);
  document.addEventListener('mouseover',focused,{passive:true,capture:true});
  const observer=new MutationObserver(()=>{
    if(pending)return;pending=true;
    requestAnimationFrame(()=>{pending=false;decorate()});
  });
  function start(){
    decorate();
    observer.observe(document.body,{childList:true,subtree:true});
    const hero=document.querySelector('[class*="hero"] img,[class*="banner"] img');
    if(hero) setBackdrop(hero.currentSrc||hero.src);
  }
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',start,{once:true});else start();
})();
