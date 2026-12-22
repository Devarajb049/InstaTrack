const assert=require('node:assert/strict');
const vm=require('node:vm');
const fs=require('node:fs'); const path=require('node:path');
const ctx={URL,Date,console,Promise,Set,Map,Math,Number,Array,RegExp,Object,String,Error, navigator:{onLine:true},location:{origin:'https://www.instagram.com',pathname:'/demo/'},setTimeout:fn=>queueMicrotask(fn)};
let dialog=null,host=null,opened=false,db={},layout='anchor';
const visible={getClientRects:()=>[{}]};
const simple=()=>({...visible,textContent:'',value:0,disabled:false});
const anchor=(href,label)=>({...visible,innerText:label,textContent:label,getAttribute:k=>k==='href'?href:null,querySelectorAll:()=>[]});
const users={followers:Array.from({length:18},(_,i)=>'user'+i),following:['user1','user2','other1','other2']};
function open(kind){
 let shown=8;
 const scroller={...visible,clientHeight:100,scrollHeight:200,querySelector:()=>true,querySelectorAll:()=>users[kind].slice(0,shown),scrollBy:()=>{shown+=8}};
 const button={...visible,getAttribute:x=>x==='aria-label'?'Close':null,querySelectorAll:()=>[],click:()=>{dialog=null}};
 dialog={...visible,isConnected:true,clientHeight:200,scrollHeight:200,getAttribute:()=>kind,
 querySelectorAll:s=>s==='a[href]'?users[kind].slice(0,shown).map(n=>anchor('/'+n+'/',n)):s==='div,section,ul'?[scroller]:s==='button,[role="button"]'?[button]:[],querySelector:()=>true};
}
const links=Object.entries(users).map(([kind,list])=>({...anchor('/demo/'+kind+'/',list.length+' '+kind),click:()=>open(kind)}));
const controls=Object.entries(users).map(([kind,list])=>{
 const n={...visible,innerText:list.length+'\n'+kind,textContent:list.length+kind,getAttribute:()=>null,querySelectorAll:()=>[],contains:()=>false,click:()=>open(kind)};
 n.closest=()=>n;return n;
});
ctx.document={querySelector:()=>null,querySelectorAll:s=>s==='a[href]'?(layout==='anchor'?links:[]):s==='[role="dialog"]'?(dialog?[dialog]:[]):s.includes('header,section')?(layout==='button'?controls:[]):[],getElementById:()=>host,
 createElement:()=>{const fields={};host={style:{},attachShadow:()=>({getElementById:n=>fields[n]??=simple()}),remove:()=>{host=null}};return host;},body:{append(){}}};
ctx.getComputedStyle=()=>({overflowY:'auto'});
ctx.MutationObserver=class {observe(){} disconnect(){}};
ctx.chrome={storage:{local:{get:async k=>({[k]:db[k]}),set:async x=>Object.assign(db,x),remove:async ks=>ks.forEach(k=>delete db[k])}},runtime:{sendMessage:async()=>{opened=true}}};
vm.createContext(ctx);
for(const f of ['core.js','sync.js'])vm.runInContext(fs.readFileSync(path.join(__dirname,'app/src/main/assets',f),'utf8'),ctx);
(async()=>{
 assert.equal(ctx.instaTrackSync('demo').ok,true);
 while(ctx.instaTrackSyncRunning)await new Promise(r=>setImmediate(r));
 assert.equal(ctx.__instaTrackResult.ok,true);
 let snap=ctx.__instaTrackResult.snapshot;
 assert.equal(snap.followers.length,18);assert.equal(snap.following.length,4);
 assert.equal(ctx.InstaCore.compare(snap.followers,snap.following).mutual.length,2);
 links[0].innerText=links[0].textContent='1.2K followers';
 assert.equal(ctx.instaTrackSync('demo').ok,false);
 layout='button';
 assert.equal(ctx.instaTrackSync('demo').ok,true);
 while(ctx.instaTrackSyncRunning)await new Promise(r=>setImmediate(r));
 assert.equal(ctx.__instaTrackResult.ok,true);
 assert.equal(ctx.__instaTrackResult.snapshot.followers.length,18);
 console.log('Mobile JS mock tests passed: both counter layouts, scan and result output.');
})().catch(e=>{console.error(e);process.exit(1)});
