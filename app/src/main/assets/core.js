(function(root){
  const clean = s => String(s || '').trim().replace(/^@/,'').toLowerCase();
  const unique = xs => [...new Set(xs.map(clean).filter(x => /^[a-z0-9._]{1,30}$/.test(x)))].sort();
  function compare(followers,following,previous){
    const f=unique(followers), g=unique(following), fs=new Set(f),gs=new Set(g);
    const pf=previous?unique(previous.followers):[], ps=new Set(pf);
    return {followers:f,following:g,mutual:g.filter(x=>fs.has(x)),notBack:g.filter(x=>!fs.has(x)),fans:f.filter(x=>!gs.has(x)),newFollowers:previous?f.filter(x=>!ps.has(x)):null,missingFollowers:previous?pf.filter(x=>!fs.has(x)):null};
  }
  function exactCount(value){
    const s=String(value??'').trim().replace(/\s+(followers|following)$/i,'').trim();
    if(!/^(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,3}(?: [0-9]{3})+)$/.test(s))return null;
    const n=Number(s.replace(/[, ]/g,''));
    return Number.isSafeInteger(n)?n:null;
  }
  const api={clean,unique,compare,exactCount};
  if(typeof module!=='undefined') module.exports=api; else root.InstaCore=api;
})(globalThis);
