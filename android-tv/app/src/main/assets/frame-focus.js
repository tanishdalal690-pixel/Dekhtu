// Embedded documents own their controls. Enhance keyboard navigation only in the
// focused player frame, without exposing a Java bridge or reading another origin.
(() => {
  if (window === window.top) return;
  const controls = 'button,a[href],select,input,[role=button],[role=menuitem],[role=menuitemradio],[role=radio],[role=option],[tabindex],[onclick]';
  const directions = {ArrowLeft:[-1,0], ArrowRight:[1,0], ArrowUp:[0,-1], ArrowDown:[0,1]};
  let timer;
  function wake() {
    const root=document.documentElement;
    if (!root) return;
    root.classList.remove('dp-playing-idle');
    clearTimeout(timer);
    timer=setTimeout(() => {
      const playing=Array.from(document.querySelectorAll('video')).some(v=>!v.paused && !v.ended);
      if (playing && !document.querySelector('dialog[open],[aria-expanded=true]'))
        root.classList.add('dp-playing-idle');
    },3500);
  }
  for (const name of ['playing','pause','ended','keydown','pointerdown','pointermove'])
    document.addEventListener(name,wake,true);
  function candidates() {
    return Array.from(document.querySelectorAll(controls)).filter(el => {
      const r = el.getBoundingClientRect();
      return !el.disabled && !el.closest('[inert],[hidden],[aria-hidden="true"]') &&
        r.width && r.height && r.right>0 && r.bottom>0 && r.left<innerWidth && r.top<innerHeight &&
        getComputedStyle(el).visibility==='visible';
    });
  }
  function select(el) {
    if (!el.hasAttribute('tabindex') && el.tabIndex<0) el.tabIndex=-1;
    el.focus({preventScroll:true});
    el.scrollIntoView({block:'nearest',inline:'nearest'});
  }
  document.addEventListener('DOMContentLoaded', () => {
    const style = document.createElement('style');
    style.textContent = 'html *{cursor:none!important}.dp-playing-idle :is(.vjs-control-bar,.jw-controls,.plyr__controls,.player-controls,[data-player-controls]),.dp-playing-idle video::-webkit-media-controls{opacity:0!important;pointer-events:none!important}:focus-visible,[data-dekhopur-focus]{outline:3px solid #ed0925!important;outline-offset:-3px!important}';
    document.head.appendChild(style);
  },{once:true});
  document.addEventListener('focusin',e=>{if(e.target.matches(controls))e.target.setAttribute('data-dekhopur-focus','')});
  document.addEventListener('focusout',e=>e.target.removeAttribute('data-dekhopur-focus'));
  document.addEventListener('keydown',event=>{
    const dir=directions[event.key];
    const current=document.activeElement;
    if(!dir || current?.matches('input,select,textarea,[contenteditable=true]'))return;
    const items=candidates();
    if(!items.length)return;
    let next=items[0];
    if(items.includes(current)){
      const r=current.getBoundingClientRect();
      let best=Infinity; next=null;
      for(const el of items){
        if(el===current || current.contains(el) || el.contains(current))continue;
        const b=el.getBoundingClientRect();
        const dx=(b.left+b.right-r.left-r.right)/2, dy=(b.top+b.bottom-r.top-r.bottom)/2;
        const forward=dx*dir[0]+dy*dir[1];
        const side=Math.abs(dx*dir[1]-dy*dir[0]);
        if(forward>1 && forward+side*3<best){best=forward+side*3;next=el;}
      }
    }
    if(next){event.preventDefault();event.stopImmediatePropagation();select(next);}
  },true);
  document.addEventListener('keydown',event=>{
    const el=document.activeElement;
    if(event.key==='Enter' && el?.matches(controls) && !el.matches('input,button,a[href],select,textarea')){
      event.preventDefault();event.stopImmediatePropagation();if(!event.repeat)el.click();
    }
  },true);
})();
