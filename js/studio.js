(()=>{
const LS=(k,v)=>{try{if(v===undefined)return localStorage.getItem(k);localStorage.setItem(k,v)}catch(e){}return null};
const ease=t=>1-Math.pow(1-t,3);
const stamp=()=>new Date().toISOString().slice(0,19).replace(/[:T]/g,'-');
['chName','chTag','chColor','gKey','gVoice','gModel','gStyle'].forEach(id=>{const v=LS('vs_'+id);if(v){$(id).value=v;if($(id).tagName==='SELECT'&&$(id).selectedIndex<0)$(id).selectedIndex=0}$(id).addEventListener('input',()=>LS('vs_'+id,$(id).value))});

/* ---------- ব্র্যান্ডিং: লোগো + লোয়ার থার্ড ---------- */
let logo=null,ovStart=performance.now();
const setLogo=s=>{const i=new Image();i.onload=()=>logo=i;i.src=s};
if(LS('vs_logo'))setLogo(LS('vs_logo'));
$('chLogo').onchange=e=>{const f=e.target.files[0];if(!f)return;const r=new FileReader();r.onload=()=>{setLogo(r.result);LS('vs_logo',r.result)};r.readAsDataURL(f)};
const rr=(x,y,w,h,r)=>{ctx.beginPath();ctx.roundRect?ctx.roundRect(x,y,w,h,r):ctx.rect(x,y,w,h)};
function drawOverlay(){
  const name=$('chName').value.trim(),tag=$('chTag').value.trim(),ac=$('chColor').value;
  const el=(performance.now()-ovStart)/1000,delay=+$('ltDelay').value||0,dur=+$('ltDur').value||0;
  ctx.save();ctx.filter='none';
  if($('wmOn').checked&&logo){ctx.globalAlpha=.9;ctx.drawImage(logo,W-136,40,96,96*logo.height/logo.width);ctx.globalAlpha=1}
  if(name||tag||logo){
    const t=el-delay;let p=t<0?0:Math.min(1,t/.6);
    if(dur>0&&t>dur)p=Math.max(0,1-(t-dur)/.6);
    if(p>0){
      const e=ease(p),hh=108,ls=logo?hh-28:0,F='"Noto Sans Bengali",system-ui,sans-serif';
      ctx.font='700 40px '+F;const nw=ctx.measureText(name).width;
      ctx.font='500 26px '+F;const tw=ctx.measureText(tag).width;
      const w=Math.max(nw,tw)+56+(logo?ls+18:0),x=64-(1-e)*(w+100),y=H-hh-72;
      ctx.globalAlpha=Math.min(1,e*1.4);
      ctx.fillStyle='rgba(14,16,26,.9)';rr(x,y,w,hh,16);ctx.fill();
      ctx.fillStyle=ac;rr(x,y,10,hh,5);ctx.fill();
      let tx=x+30;
      if(logo){ctx.save();ctx.beginPath();ctx.arc(x+30+ls/2,y+hh/2,ls/2,0,7);ctx.clip();
        const m=Math.max(ls/logo.width,ls/logo.height);
        ctx.drawImage(logo,x+30+ls/2-logo.width*m/2,y+hh/2-logo.height*m/2,logo.width*m,logo.height*m);ctx.restore();tx+=ls+18}
      ctx.fillStyle='#fff';ctx.font='700 40px '+F;ctx.fillText(name,tx,tag?y+50:y+hh/2+14);
      if(tag){ctx.fillStyle=ac;ctx.font='500 26px '+F;ctx.fillText(tag,tx,y+86)}
    }
  }
  ctx.restore();
}

/* ---------- ফিল্টার ---------- */
const FX={none:'none',gray:'grayscale(1)',sepia:'sepia(.9)',vintage:'sepia(.45) contrast(1.1) saturate(1.3) hue-rotate(-10deg)',cool:'saturate(1.15) hue-rotate(18deg) brightness(1.05)',warm:'sepia(.3) saturate(1.45) brightness(1.03)',vivid:'saturate(1.7) contrast(1.12)',cine:'contrast(1.25) saturate(.88) brightness(.95)',dream:'blur(1.2px) brightness(1.1) saturate(1.25)',bw:'grayscale(1) contrast(1.45)'};
function withFx(fn){ctx.filter=FX[$('fx').value]||'none';fn();ctx.filter='none';drawOverlay()}
const _compose=compose;compose=(i,p,tp)=>withFx(()=>_compose(i,p,tp));

/* ---------- ব্যাকগ্রাউন্ড মিউজিক (সব মোডে মিক্স হয়) ---------- */
let bgmBuf=null,bgmGain=null,ctxs=[];
$('bgm').onchange=async e=>{const f=e.target.files[0];bgmBuf=null;if(!f)return;const a=new AudioContext();try{bgmBuf=await a.decodeAudioData(await f.arrayBuffer())}catch(x){alert('মিউজিক ফাইল পড়া যায়নি')}a.close()};
$('bvol').oninput=()=>{$('bvolT').textContent=$('bvol').value+'%';if(bgmGain)bgmGain.gain.value=$('bvol').value/100};
$('vvol').oninput=()=>$('vvolT').textContent=$('vvol').value+'%';
const _cs=cv.captureStream.bind(cv);
cv.captureStream=fps=>{
  const s=_cs(fps);ovStart=performance.now();
  if(!bgmBuf)return s;
  const a=new AudioContext(),mix=a.createMediaStreamDestination();a.resume();ctxs.push(a);
  const src=a.createBufferSource();src.buffer=bgmBuf;src.loop=true;
  bgmGain=a.createGain();bgmGain.gain.value=$('bvol').value/100;src.connect(bgmGain);bgmGain.connect(mix);src.start();
  const add=MediaStream.prototype.addTrack.bind(s);
  s.addTrack=t=>t.kind==='audio'?a.createMediaStreamSource(new MediaStream([t])).connect(mix):add(t);
  add(mix.stream.getAudioTracks()[0]);return s;
};
$('prev').addEventListener('click',()=>ovStart=performance.now(),true);
/* লোয়ার থার্ডের সময় গোনা শুরু হবে ঠিক রেকর্ডিং শুরুর মুহূর্ত থেকে (মাইকের অনুমতি/কাউন্টডাউনের সময় নয়) */
const _recStart=MediaRecorder.prototype.start;
MediaRecorder.prototype.start=function(...a){ovStart=performance.now();return _recStart.apply(this,a)};

/* ---------- Gemini AI ভয়েস ---------- */
const gmsg=(t,c='')=>{$('gMsg').textContent=t;$('gMsg').className='msg '+c};
function wav(pcm,rate){const b=new ArrayBuffer(44+pcm.length*2),v=new DataView(b),S=(o,s)=>[...s].forEach((c,i)=>v.setUint8(o+i,c.charCodeAt(0)));
  S(0,'RIFF');v.setUint32(4,36+pcm.length*2,true);S(8,'WAVEfmt ');v.setUint32(16,16,true);v.setUint16(20,1,true);v.setUint16(22,1,true);v.setUint32(24,rate,true);v.setUint32(28,rate*2,true);v.setUint16(32,2,true);v.setUint16(34,16,true);S(36,'data');v.setUint32(40,pcm.length*2,true);
  pcm.forEach((x,i)=>v.setInt16(44+i*2,x,true));return new Blob([b],{type:'audio/wav'})}
function chunks(t,max=900){const ps=t.match(/[^.!?\u0964\n]+[.!?\u0964\n]*/g)||[t],o=[];let c='';for(const s of ps){if((c+s).length>max&&c){o.push(c);c=s}else c+=s}if(c.trim())o.push(c);return o}
$('gFromSegs').onclick=()=>{const t=[...document.querySelectorAll('#segs textarea')].map(x=>x.value.trim()).filter(Boolean).join('\n');if(t){$('gText').value=t;gmsg('অটো মোডের টেক্সট নেওয়া হয়েছে','ok')}else gmsg('আগে অডিও বিশ্লেষণ করুন','err')};
$('gGen').onclick=async()=>{
  const key=$('gKey').value.trim(),txt=$('gText').value.trim(),style=$('gStyle').value.trim();
  if(!key||!txt)return gmsg('API key ও স্ক্রিপ্ট দিন','err');
  $('gGen').disabled=true;
  try{
    const parts=chunks(txt),all=[];
    for(let i=0;i<parts.length;i++){
      gmsg('ভয়েস তৈরি হচ্ছে '+(i+1)+'/'+parts.length+'…');
      const body=JSON.stringify({contents:[{parts:[{text:(style?style+': ':'')+parts[i]}]}],generationConfig:{responseModalities:['AUDIO'],speechConfig:{voiceConfig:{prebuiltVoiceConfig:{voiceName:$('gVoice').value}}}}});
      let r,j,inl;
      /* ফ্রি টিয়ারে প্রতি মিনিটের সীমা (429) বা সার্ভারের ব্যস্ততা (5xx) এলে নিজে থেকে অপেক্ষা করে আবার চেষ্টা */
      for(let a=0;a<4;a++){
        r=await fetch('https://generativelanguage.googleapis.com/v1beta/models/'+$('gModel').value+':generateContent',{method:'POST',headers:{'Content-Type':'application/json','x-goog-api-key':key},body});
        j=await r.json().catch(()=>({}));
        const c=j.candidates&&j.candidates[0],p=c&&c.content&&c.content.parts&&c.content.parts[0];inl=p&&p.inlineData;
        if(r.ok&&inl&&inl.data)break;
        if(r.status!==429&&r.status<500&&!r.ok)break;
        if(a<3){gmsg('সীমা বা ব্যস্ত সার্ভার: '+(a+1)+'/3 বার আবার চেষ্টা হচ্ছে… (অংশ '+(i+1)+'/'+parts.length+')');await sleep(5000*(a+1))}
      }
      if(!r.ok)throw new Error((j.error&&j.error.message)||'HTTP '+r.status);
      if(!inl||!inl.data)throw new Error('Gemini থেকে অডিও আসেনি, স্ক্রিপ্ট একটু বদলে আবার চেষ্টা করুন');
      const bin=atob(inl.data),u=new Uint8Array(bin.length);
      for(let k=0;k<bin.length;k++)u[k]=bin.charCodeAt(k);all.push(new Int16Array(u.buffer,0,u.length>>1));
    }
    const pcm=new Int16Array(all.reduce((a,b)=>a+b.length,0));let o=0;all.forEach(a=>{pcm.set(a,o);o+=a.length});
    const blob=wav(pcm,24000),dt=new DataTransfer();dt.items.add(new File([blob],'gemini-voice.wav',{type:'audio/wav'}));
    $('audio').files=dt.files;$('vmode').value='file';$('vmode').dispatchEvent(new Event('change'));
    $('gPrev').src=URL.createObjectURL(blob);$('gPrev').style.display='block';
    gmsg('✅ ভয়েস তৈরি হয়েছে এবং “অডিও ফাইল” মোডে সেট হয়েছে। এখন ভিডিও তৈরি করুন।','ok');
  }catch(e){gmsg('ত্রুটি: '+(e.message||e),'err')}
  $('gGen').disabled=false;
};

/* ---------- ক্লিপ কাট মোড ---------- */
let clips=[];
const cnt=()=>$('cCnt').textContent=clips.filter(c=>c.on).length+' / '+clips.length+' ক্লিপ নির্বাচিত';
const cmsg=t=>{$('cp').style.display='block';$('cpt').textContent=t;$('cpp').textContent=''};
function buildClips(){
  const f=$('cvid').files[0];if(!f)return;
  const v=document.createElement('video');v.preload='metadata';v.src=URL.createObjectURL(f);
  v.onerror=()=>{URL.revokeObjectURL(v.src);$('cCnt').textContent='ভিডিওটি পড়া যায়নি, অন্য ফরম্যাট (MP4/WebM) চেষ্টা করুন'};
  v.onloadedmetadata=()=>{
    const L=parseFloat($('clen').value)||3,d=v.duration;clips=[];
    for(let s=0;s<d-.2;s+=L)clips.push({s,e:Math.min(s+L,d),on:true});
    URL.revokeObjectURL(v.src);$('cList').innerHTML='';
    clips.forEach((c,i)=>{const l=document.createElement('label'),cb=document.createElement('input');l.className='clip';cb.type='checkbox';cb.checked=true;cb.onchange=()=>{c.on=cb.checked;cnt()};
      l.append(cb,' #'+(i+1)+'  '+fmt(c.s)+'–'+fmt(c.e));$('cList').appendChild(l)});cnt();
  };
}
let bTimer;
$('cvid').onchange=buildClips;$('clen').oninput=()=>{clearTimeout(bTimer);bTimer=setTimeout(buildClips,300)};
document.querySelectorAll('[data-len]').forEach(b=>b.onclick=()=>{$('clen').value=b.dataset.len;buildClips()});
function tr(k,e,A,B){
  if(k==='fade'){A();ctx.globalAlpha=e;B();ctx.globalAlpha=1}
  else if(k==='sl'||k==='sr'){const d=k==='sl'?-1:1;ctx.save();ctx.translate(d*W*e,0);A();ctx.restore();ctx.save();ctx.translate(-d*W*(1-e),0);B();ctx.restore()}
  else if(k==='su'){ctx.save();ctx.translate(0,-H*e);A();ctx.restore();ctx.save();ctx.translate(0,H*(1-e));B();ctx.restore()}
  else if(k==='zoom'){A();ctx.globalAlpha=e;ctx.save();ctx.translate(W/2,H/2);const z=1.4-.4*e;ctx.scale(z,z);ctx.translate(-W/2,-H/2);B();ctx.restore();ctx.globalAlpha=1}
  else{A();ctx.save();ctx.beginPath();ctx.rect(0,0,W*e,H);ctx.clip();B();ctx.restore()}
}
$('cRender').onclick=async()=>{
  const f=$('cvid').files[0];let sel=clips.filter(c=>c.on);
  if(!f||!sel.length){cmsg('❌ আগে ভিডিও বেছে অন্তত একটি ক্লিপ নির্বাচন করুন');return}
  if($('cShuf').checked)sel=[...sel].sort(()=>Math.random()-.5);
  $('cRender').disabled=true;$('result').innerHTML='';$('cp').style.display='block';
  try{
    const v=document.createElement('video');v.src=URL.createObjectURL(f);v.playsInline=true;v.preload='auto';
    await new Promise(ok=>v.onloadedmetadata=ok);
    const stream=cv.captureStream(30),a=new AudioContext();a.resume();ctxs.push(a);
    const vs=a.createMediaElementSource(v),vg=a.createGain(),vd=a.createMediaStreamDestination();
    vg.gain.value=$('vvol').value/100;vs.connect(vg);vg.connect(vd);
    let vo=null;const af=$('audio').files[0];
    if($('vmode').value==='file'&&af){vo=a.createBufferSource();vo.buffer=await a.decodeAudioData(await af.arrayBuffer());vo.connect(vd)}
    stream.addTrack(vd.stream.getAudioTracks()[0]);
    const mime=['video/mp4;codecs=avc1,mp4a.40.2','video/webm;codecs=vp9,opus','video/webm'].find(t=>MediaRecorder.isTypeSupported(t))||'';
    const rec=new MediaRecorder(stream,mime?{mimeType:mime}:{}),ch=[];rec.ondataavailable=e=>e.data.size&&ch.push(e.data);
    const done=new Promise(r=>rec.onstop=r);
    const sc=document.createElement('canvas');sc.width=W;sc.height=H;const sx=sc.getContext('2d');
    const fit=(c)=>{const s=Math.min(W/v.videoWidth,H/v.videoHeight);c.drawImage(v,(W-v.videoWidth*s)/2,(H-v.videoHeight*s)/2,v.videoWidth*s,v.videoHeight*s)};
    const dv=()=>fit(ctx),snap=()=>ctx.drawImage(sc,0,0);
    rec.start(500);if(vo)vo.start();
    for(let k=0;k<sel.length;k++){
      const c=sel[k];await seekTo(v,c.s);await v.play();
      const t0=performance.now(),dur=(c.e-c.s)*1000,tw=k?Math.min(trMs(),dur*.4):0,kt=pick(TRS,k,$('trans').value);
      await new Promise(res=>(function lp(){
        const el=performance.now()-t0;
        withFx(()=>{ctx.fillStyle='#000';ctx.fillRect(0,0,W,H);tw>0&&el<tw?tr(kt,ease(el/tw),snap,dv):dv()});
        const pct=Math.round((k+Math.min(1,el/dur))/sel.length*100);
        $('cpt').textContent='ক্লিপ '+(k+1)+'/'+sel.length+' রেন্ডার হচ্ছে (ট্যাব খোলা রাখুন)';$('cpb').style.width=pct+'%';$('cpp').textContent=pct+'%';
        if(el>=dur||v.ended)return res();requestAnimationFrame(lp);
      })());
      v.pause();sx.fillStyle='#000';sx.fillRect(0,0,W,H);fit(sx);
    }
    await sleep(300);rec.stop();await done;
    const ext=mime.includes('mp4')?'mp4':'webm',url=URL.createObjectURL(new Blob(ch,{type:mime||'video/webm'}));
    $('result').innerHTML='<video controls src="'+url+'"></video>';
    $('cpt').textContent='✅ ক্লিপ কাট ভিডিও তৈরি হয়েছে (ওপরে প্রিভিউ ও নিচে হিস্টরিতে আছে)';msg('হিস্টরিতে সেভ হয়েছে।','ok');
    $('result').scrollIntoView({behavior:'smooth',block:'center'});
  }catch(e){cmsg('❌ ত্রুটি: '+(e.message||e));msg('ত্রুটি: '+(e.message||e),'err')}
  $('cRender').disabled=false;
};

/* ---------- রেন্ডার শেষে অটো-সেভ, অটো-ডাউনলোড ও হিস্টরি ---------- */
const dbp=new Promise((ok,er)=>{const q=indexedDB.open('videoStudioPro',1);q.onupgradeneeded=()=>q.result.createObjectStore('v',{keyPath:'id',autoIncrement:true});q.onsuccess=()=>ok(q.result);q.onerror=()=>er(q.error)});
const tx=async(m,f)=>{const d=await dbp;return new Promise((ok,er)=>{const t=d.transaction('v',m),r=f(t.objectStore('v'));t.oncomplete=()=>ok(r.result);t.onerror=()=>er(t.error)})};
const dbPut=r=>tx('readwrite',s=>s.add(r)),dbAll=()=>tx('readonly',s=>s.getAll()),dbDel=id=>tx('readwrite',s=>s.delete(id)),dbClr=()=>tx('readwrite',s=>s.clear());
const dl=(b,n)=>{const a=document.createElement('a');a.href=URL.createObjectURL(b);a.download=n;document.body.appendChild(a);a.click();a.remove()};
let urls=[];
async function refresh(){
  urls.forEach(u=>URL.revokeObjectURL(u));urls=[];const all=(await dbAll()).sort((a,b)=>b.ts-a.ts),box=$('hist');box.innerHTML='';
  if(!all.length){box.innerHTML='<p class="hint">এখনো কোনো ভিডিও নেই। তৈরি করা ভিডিও এখানে নিজে থেকে সেভ হবে।</p>';return}
  all.forEach(r=>{const u=URL.createObjectURL(r.blob),d=document.createElement('div');urls.push(u);d.className='hitem';
    d.innerHTML='<video controls preload="metadata"></video><div class="hm"><b></b><small></small><div class="hb"><button type="button" class="ghost dl">⬇️ ডাউনলোড</button><button type="button" class="ghost del">🗑 মুছুন</button></div></div>';
    d.querySelector('video').src=u;d.querySelector('b').textContent=r.name;
    d.querySelector('small').textContent=new Date(r.ts).toLocaleString()+' • '+(r.size/1048576).toFixed(1)+' MB';
    d.querySelector('.dl').onclick=()=>dl(r.blob,r.name);d.querySelector('.del').onclick=async()=>{await dbDel(r.id);refresh()};box.appendChild(d)});
}
$('histClear').onclick=async()=>{if(confirm('হিস্টরির সব ভিডিও মুছে ফেলবেন?')){await dbClr();refresh()}};
new MutationObserver(async()=>{
  const v=$('result').querySelector('video');if(!v||v.dataset.saved)return;v.dataset.saved=1;
  const b=await (await fetch(v.src)).blob(),n='video-'+stamp()+'.'+(b.type.includes('mp4')?'mp4':'webm');
  ctxs.splice(0).forEach(c=>c.close&&c.close());
  await dbPut({name:n,blob:b,size:b.size,ts:Date.now()});refresh();
  $('result').insertAdjacentHTML('beforeend','<button type="button" class="btn" id="dlNow">⬇️ আবার ডাউনলোড করুন</button>');$('dlNow').onclick=()=>dl(b,n);
  if($('autoDL').checked)dl(b,n);
}).observe($('result'),{childList:true,subtree:true});
refresh();
})();
