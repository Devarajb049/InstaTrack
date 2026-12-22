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
     if(!a.closest?.('nav,footer,[role="navigation"]')&&(label===user||label.split(/\n/)[0].trim()===user||[...a.querySelectorAll('span,div')].some(e=>visible(e)&&(e.textContent||'').trim().toLowerCase()===user)))out.push(user);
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
   if(!f||!g)return {ok:false,error:'Could not identify the profile counters. Look for visible follower and following counts on your profile, then retry. Check that Instagram is in English.'};
   const totals={followers:countFor(f),following:countFor(g)};
   if(Object.values(totals).some(n=>n===null))return {ok:false,error:'Instagram did not display exact list totals. Sync needs both exact counts.'};
   if(globalThis.instaTrackStopManual)globalThis.instaTrackStopManual();
   document.getElementById('instatrack-sync-overlay')?.remove();
   globalThis.instaTrackSyncRunning=true;
   globalThis.__instaTrackResult=null;globalThis.__itProgress=null;
   // Native Android controls own the progress display and cancellation.
   let cancelled=false;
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
     const link=listLink(account,kind);
     if(!link)throw Error('Could not open '+kind+'.');
     if(countFor(link)!==expected)throw Error('The '+kind+' count changed during sync. Retry later.');
     const startPath=location.pathname;
     globalThis.__itProgress={kind,expected,count:0,stage:'opening'};
     if(expected===0)return [];
     link.click();
     const route=()=>location.pathname.toLowerCase().replace(/\/$/,'')==='/'+account+'/'+kind;
     const pageRoot=()=>document.querySelector('main,[role="main"]')||document.body;
     function locate(){
       const modal=dialog();
       if(modal){
         const title=kindOf(modal);
         if(title===kind||(!title&&route()))return modal;
         return null;
       }
       if(!route())return null;
       const page=pageRoot();
       if(!visible(page))return null;
       // Avoid reading stale profile content during a client-side transition.
       if(page.querySelector('a[href="/'+account+'/followers/"]')&&page.querySelector('a[href="/'+account+'/following/"]'))return null;
       return kindOf(page)===kind||names(page,account).length>0?page:null;
     }
     const d=await waitFor(locate,45000,'Could not recognize '+kind+'. Retry from your profile and tap '+kind+' when prompted.');
     const fullPage=d!==dialog();
     let collected=new Set(),last=Date.now(),start=Date.now(),observed=null;
     const read=()=>{
       if(!d.isConnected)return;
       for(const u of names(d,account))if(!collected.has(u)){collected.add(u);last=Date.now();}
     };
     observed=new MutationObserver(read);observed.observe(d,{childList:true,subtree:true,attributes:true,attributeFilter:['href']});
     try{
       while(true){
         ensure();
         if((fullPage?(!route()||!d.isConnected||dialog()):dialog()!==d||(!route()&&kindOf(d)!==kind)))throw Error('List closed or changed.');
         read();
         globalThis.__itProgress={kind,expected,count:collected.size,stage:'reading'};
         if(collected.size>expected)throw Error('Extra usernames appeared; cannot verify this list.');
         if(collected.size===expected){
           await pause(900);ensure();
           if((fullPage?(!route()||!d.isConnected||dialog()):dialog()!==d||(!route()&&kindOf(d)!==kind)))throw Error('List closed or changed.');
           read();
           if(collected.size!==expected)throw Error('List count changed; try again later.');
           break;
         }
         if(Date.now()-last>20000)throw Error('Instagram stopped loading '+kind+' ('+collected.size+'/'+expected+'). No new snapshot saved.');
         if(Date.now()-start>15*60*1000)throw Error('Sync timed out. No snapshot saved.');
         const scroll=scroller(d)||(fullPage?document.scrollingElement:null);
         if(scroll)scroll.scrollBy({top:Math.max(100,Math.floor(scroll.clientHeight*.72)),behavior:'instant'});
         await pause(1000);
       }
     }finally{observed.disconnect();}
     globalThis.__itProgress={kind,expected,count:collected.size,stage:'return'};
     const close=fullPage?null:closeButton(d);
     if(close)close.click();
     else if(location.pathname!==startPath&&new RegExp('/'+kind+'/?$').test(location.pathname))history.back();
     await waitFor(()=>location.pathname===startPath&&!dialog()&&listLink(account,'followers')&&listLink(account,'following'),30000,'Could not return to profile. No new snapshot saved.');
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
     }catch(err){
       globalThis.__instaTrackResult={ok:false,error:err.message};
     }finally{globalThis.instaTrackSyncRunning=false;}
   })();
   return {ok:true};
 };
})();
