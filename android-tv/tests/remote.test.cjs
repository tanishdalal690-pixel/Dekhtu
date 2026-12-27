const vm = require('node:vm');
const fs = require('node:fs');
const assert = require('node:assert/strict');
const script=fs.readFileSync(__dirname+'/../app/src/main/assets/tv-remote.js','utf8');
class Element {
  constructor(tag,x,y,w,h) {
    Object.assign(this,{tag,x,y,w,h,isConnected:true,disabled:false,style:{},paused:true,duration:100,currentTime:20,ended:false});
    const set=new Set();
    this.classList={add:k=>set.add(k),remove:k=>set.delete(k),contains:k=>set.has(k),toggle:(k,on)=>on?set.add(k):set.delete(k)};
  }
  getBoundingClientRect(){return {left:this.x,top:this.y,right:this.x+this.w,bottom:this.y+this.h,width:this.w,height:this.h}}
  getAttribute(){return null} setAttribute(){} closest(){return null} contains(e){return e===this}
  matches(s){return s.split(',').some(item=>item===this.tag || item.startsWith(this.tag+'['))}
  scrollIntoView(){}
  focus(){document.activeElement=this}
  play(){this.paused=false;return Promise.resolve()} pause(){this.paused=true}
}
const quality=new Element('button',100,100,100,50);
const language=new Element('button',300,100,100,50);
const video=new Element('video',100,200,800,500);
const iframe=new Element('iframe',100,720,800,260);
const elements=[quality,language,video,iframe];
const document={head:{appendChild(){}},createElement(){return{}},querySelectorAll(sel){return elements.filter(e=>e.matches(sel))},activeElement:null,addEventListener(){}};
const window={};
vm.runInNewContext(script,{window,document,innerWidth:1000,innerHeight:1000,getComputedStyle:()=>({display:'block',visibility:'visible'}),scrollBy(){},requestAnimationFrame:fn=>fn()});
const handle=window.__dpNativeRemote.handle;
assert.equal(handle('right').action,'handled');
assert(quality.classList.contains('dp-native-tv-focus'));
assert.equal(handle('ok').action,'tap');
assert.equal(handle('right').action,'handled');
assert(language.classList.contains('dp-native-tv-focus'));
assert.equal(handle('ok').x,.35);
assert.equal(handle('down').action,'handled');
assert(video.classList.contains('dp-native-tv-focus'));
assert.equal(handle('ok').action,'handled'); assert.equal(video.paused,false);
handle('pause'); assert.equal(video.paused,true);
handle('forward'); assert.equal(video.currentTime,30);
handle('rewind'); assert.equal(video.currentTime,20);
handle('stop'); assert.equal(video.currentTime,0);
handle('down'); assert(iframe.classList.contains('dp-native-tv-focus'));
const pointer=handle('ok');
assert.equal(pointer.action,'pointer'); assert.equal(pointer.x,.5);
assert.equal(pointer.top,.72); assert.equal(pointer.bottom,.98);
console.log('PASS: directional selection, red focus, touch coordinates, playback, seek, iframe pointer bounds');
