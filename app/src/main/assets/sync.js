(()=>{
 if(globalThis.instaTrackSync)return;
 const reserved=new Set(['accounts','explore','reels','reel','p','stories','direct','about','legal','privacy','challenge','developer','web','api','tv','tags','emails','help','oauth','session']);
 const visible=e=>e&&e.getClientRects().length>0;
 const pause=ms=>new Promise(r=>setTimeout(r,ms));
 const profileName=()=>location.pathname.split('/').filter(Boolean)[0]?.toLowerCase();
 function pathOf(a){try{const u=new URL(a.getAttribute('href'),location.origin);return u.origin===location.origin?u.pathname.replace(/\/$/,''):'';}catch{return '';}}
 const counterText=(el)=>(el?.innerText||el?.textContent||'').trim().replace(/\s+/g,' ');
 function isCounter(text,kind){
   const number='[0-9][0-9,. ]*(?:[kKmMbB])?';
   return new RegExp('^(?:'+number+'\\s*'+kind+'|'+kind+'\\s*'+number+')$','i').test(text.trim());
 }
 function listLink(account,kind){
   // Instagram has both anchor-based and React button/div profile counters.
   const links=[...document.querySelectorAll('a[href]')];
   const href=links.find(a=>visible(a)&&pathOf(a).toLowerCase()==='/'+account+'/'+kind);
   if(href)return href;
   const scope=document.querySelector('main')||document;
   const selector='header,section,button,a,[role="button"],[role="link"],li,div,span';
   const primary=[...scope.querySelectorAll(selector)];
   const filter=e=>visible(e)&&(
     isCounter(counterText(e),kind)||isCounter(e.getAttribute('aria-label')||'',kind)
   );
   const local=primary.filter(filter);
   const matches=local.length?local:[...document.querySelectorAll(selector)].filter(filter);
   // Prefer a true interactive ancestor when its label is still the intended counter.
   for(const e of matches){
     const control=e.closest('button,a,[role="button"],[role="link"],[tabindex="0"]');
     if(control&&visible(control)&&(isCounter(counterText(control),kind)||isCounter(control.getAttribute('aria-label')||'',kind)))return control;
   }
   // Otherwise choose the innermost matching element; click bubbles to React's handler.
   return matches.find(e=>!matches.some(other=>other!==e&&e.contains(other)))||null;
 }
 function countFor(link){
   if(!link)return null;
   const sources=[...link.querySelectorAll('[title]')].map(e=>e.getAttribute('title')).concat(link.getAttribute('title'),link.getAttribute('aria-label'),link.innerText,link.textContent);
   for(const s of sources){
     const cleaned=String(s??'').trim().replace(/^\s*(followers|following)\s*/i,'').replace(/\s*(followers|following)$/i,'').replace(/\s+/g,' ').trim();
     const n=InstaCore.exactCount(cleaned);
     if(n!==null)return n;
   }
   return null;
 }
 function dialog(){
   return [...document.querySelectorAll('[role="dialog"]')].filter(visible).at(-1);
 }
 function kindOf(d){
   const exact=s=>['followers','following'].includes(s?.trim().toLowerCase())?s.trim().toLowerCase():null;
   const label=exact(d.getAttribute('aria-label'));if(label)return label;
   for(const e of d.querySelectorAll('h1,h2,h3,[role="heading"]')){
     if(visible(e)&&exact(e.textContent))return exact(e.textContent);
   }
   // The heading can be an unlabelled div. Restrict this to the first
   // lines so Following buttons further down cannot determine list type.
   for(const line of (d.innerText||d.textContent||'').split(/\n/).slice(0,3)){
     if(exact(line))return exact(line);
   }
   for(const e of d.querySelectorAll('span,div')){
     if(visible(e)&&exact(e.textContent)&&!e.closest('button,[role="button"]'))return exact(e.textContent);
   }
   return null;
 }
 function names(d,account){
   const out=[];
   for(const a of d.querySelectorAll('a[href]')){
     if(!visible(a))continue;
     const match=pathOf(a).match(/^\/([a-zA-Z0-9._]{1,30})$/);
     if(!match)continue;
     const user=match[1].toLowerCase();
     if(user===account||reserved.has(user))continue;
     // An actual username link, rather than an unrelated image or action link.
     const label=(a.innerText||a.textContent||'').trim().toLowerCase().replace(/^@/,'');
     if(label===user||label.split(/\n/)[0].trim()===user||[...a.querySelectorAll('span,div')].some(e=>visible(e)&&(e.textContent||'').trim().toLowerCase()===user))out.push(user);
   }
   return out;
 }
 function scroller(d){
   return [d,...d.querySelectorAll('div,section,ul')].filter(e=>{
     if(!visible(e)||e.clientHeight<60||e.scrollHeight<=e.clientHeight+3)return false;
     return ['auto','scroll'].includes(getComputedStyle(e).overflowY)&&e.querySelector('a[href]');
   }).sort((a,b)=>b.querySelectorAll('a[href]').length-a.querySelectorAll('a[href]').length || b.clientHeight-a.clientHeight)[0]||null;
 }
 function closeButton(d){
   const button=[...d.querySelectorAll('button,[role="button"]')].find(e=>visible(e)&&([e.getAttribute('aria-label'),e.getAttribute('title'),...Array.from(e.querySelectorAll('[aria-label]')).map(x=>x.getAttribute('aria-label'))].some(v=>v?.trim().toLowerCase()==='close')));
   if(button)return button;
   const icon=[...d.querySelectorAll('[aria-label]')].find(e=>visible(e)&&e.getAttribute('aria-label')?.trim().toLowerCase()==='close');
   return icon?.closest('button,[role="button"]')||icon?.parentElement||null;
 }
 globalThis.instaTrackSync=account=>{
   if(globalThis.instaTrackSyncRunning)return {ok:false,error:'A sync is already running.'};
   if(profileName()!==account||location.pathname.split('/').filter(Boolean).length!==1)return {ok:false,error:'Open your own Instagram profile page first, and close any open lists.'};
   if(dialog())return {ok:false,error:'Close the current Instagram dialog and try Sync again.'};
   const f=listLink(account,'followers'),g=listLink(account,'following');
   if(!f||!g)return {ok:false,error:'Could not identify the profile counters. Look for visible follower and following counts on your profile, then retry. If they are visible, use manual capture or report this layout.'};
   const totals={followers:countFor(f),following:countFor(g)};
   if(Object.values(totals).some(n=>n===null))return {ok:false,error:'Instagram did not display exact list totals. Use manual capture to avoid unreliable results.'};
   if(globalThis.instaTrackStopManual)globalThis.instaTrackStopManual();
   document.getElementById('instatrack-sync-overlay')?.remove();
   globalThis.instaTrackSyncRunning=true;
   globalThis.__instaTrackResult=null;
   const host=document.createElement('div');host.id='instatrack-sync-overlay';host.style.cssText='position:fixed;bottom:12px;right:12px;z-index:2147483647;width:min(260px,72vw)';
   const sh=host.attachShadow({mode:'open'});
   sh.innerHTML='<style>:host{all:initial;font:14px system-ui;color:#f9fafb}section{background:#111827;border:1px solid #4b5563;border-radius:18px;padding:18px;box-shadow:0 16px 45px #0006}h2{font-size:18px;margin:0 0 6px}p{color:#bbc5d8;font-size:13px;line-height:1.5;margin:8px 0}strong{font-size:27px;color:#c7d2fe}progress{width:100%;height:10px;accent-color:#8174ff}button{width:100%;margin-top:12px;background:#293449;color:white;border:none;border-radius:10px;padding:10px;font-weight:650;cursor:pointer}.error{color:#ffc4bf}.success{color:#a7f3d0}</style><section><h2>InstaTrack · Sync</h2><p id="phase">Preparing…</p><strong id="count">0</strong><progress id="bar" value="0" max="100"></progress><p id="message" role="status">Keep this tab open. Don’t switch profiles or interact with the list.</p><button id="stop">Stop sync</button></section>';
   document.body.append(host);
   const $=id=>sh.getElementById(id);let cancelled=false;
   $('stop').onclick=()=>{cancelled=true;$('stop').disabled=true;$('message').textContent='Stopping…';};
   globalThis.instaTrackCancel=()=>{cancelled=true;};
   const ensure=()=>{
     if(cancelled)throw Error('Sync stopped.');
     if(profileName()!==account)throw Error('Instagram page changed. Sync stopped.');
     if(!navigator.onLine)throw Error('Connection lost.');
   };
   async function waitFor(fn,ms,message){
     const end=Date.now()+ms;
     while(Date.now()<end){ensure();const x=fn();if(x)return x;await pause(500);}
     throw Error(message);
   }
   async function capture(kind){
     ensure();const expected=totals[kind];
     $('phase').textContent='Scanning '+kind;$('count').textContent='0 / '+expected;$('bar').value=0;
     const link=listLink(account,kind);
     if(!link)throw Error('Could not open '+kind+'.');
     if(countFor(link)!==expected)throw Error('The '+kind+' count changed during sync. Retry later.');
     const startPath=location.pathname;
     link.click();
     const d=await waitFor(()=>{const found=dialog();return found&&kindOf(found)===kind?found:null;},12000,'Instagram did not open the '+kind+' list. Use manual capture.');
     let collected=new Set(),last=Date.now(),start=Date.now(),observed=null;
     const read=()=>{
       if(!d.isConnected)return;
       for(const u of names(d,account))if(!collected.has(u)){collected.add(u);last=Date.now();}
     };
     observed=new MutationObserver(read);observed.observe(d,{childList:true,subtree:true,attributes:true,attributeFilter:['href']});
     try{
       while(true){
         ensure();
         if(dialog()!==d||kindOf(d)!==kind)throw Error('List closed or changed.');
         read();
         $('count').textContent=collected.size+' / '+expected;
         $('bar').value=expected?Math.min(100,100*collected.size/expected):100;
         if(collected.size>expected)throw Error('Extra usernames appeared; cannot verify this list.');
         if(collected.size===expected){
           await pause(900);ensure();
           if(dialog()!==d||kindOf(d)!==kind)throw Error('List closed or changed.');
           read();
           if(collected.size!==expected)throw Error('List count changed; try again later.');
           break;
         }
         if(Date.now()-last>20000)throw Error('Instagram stopped loading '+kind+' ('+collected.size+'/'+expected+'). No new snapshot saved.');
         if(Date.now()-start>15*60*1000)throw Error('Sync reached its time limit. Use manual capture.');
         const scroll=scroller(d);
         if(scroll)scroll.scrollBy({top:Math.max(100,Math.floor(scroll.clientHeight*.72)),behavior:'instant'});
         await pause(1000);
       }
     }finally{observed.disconnect();}
     const close=closeButton(d);
     if(close)close.click();
     else if(location.pathname!==startPath&&new RegExp('/'+kind+'/?$').test(location.pathname))history.back();
     else throw Error('Could not close the '+kind+' list safely. Close it manually.');
     await waitFor(()=>!dialog()&&listLink(account,'followers')&&listLink(account,'following'),10000,'Could not return to profile. No new snapshot saved.');
     return [...collected].sort();
   }
   (async()=>{
     try{
       const followers=await capture('followers');
       await pause(1200);ensure();
       const following=await capture('following');
       ensure();
       if(countFor(listLink(account,'followers'))!==totals.followers||countFor(listLink(account,'following'))!==totals.following)throw Error('Profile totals changed during the scan. No snapshot saved.');
       const snapshot={at:Date.now(),followers,following,captureQuality:{followers:'count matched',following:'count matched'}};
       globalThis.__instaTrackResult={ok:true,account,snapshot};
       $('phase').textContent='Sync completed';$('count').textContent=followers.length+' / '+following.length;
       $('message').className='success';$('message').textContent='Followers / following captured.';
       $('stop').textContent='Close';$('stop').onclick=()=>host.remove();
       $('message').textContent='Complete. Open Results to view your snapshot.';
     }catch(err){
       globalThis.__instaTrackResult={ok:false,error:err.message};
       $('phase').textContent='Sync stopped';$('message').className='error';$('message').textContent=err.message;
       $('stop').textContent='Close';$('stop').disabled=false;$('stop').onclick=()=>host.remove();
     }finally{globalThis.instaTrackSyncRunning=false;}
   })();
   return {ok:true};
 };
})();
