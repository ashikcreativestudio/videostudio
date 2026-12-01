
const $=id=>document.getElementById(id);
const W=1280,H=720,cv=$('cv'),ctx=cv.getContext('2d');
let frames=[],vdur=0;
const fmt=s=>{s=Math.round(s);return Math.floor(s/60)+':'+String(s%60).padStart(2,'0')};
const msg=(t,c='')=>{$('msg').textContent=t;$('msg').className='msg '+c};
function drawFrame(src){
  ctx.fillStyle='#000';ctx.fillRect(0,0,W,H);
  const s=Math.min(W/src.width,H/src.height);
  ctx.drawImage(src,(W-src.width*s)/2,(H-src.height*s)/2,src.width*s,src.height*s);
}
function est(){const i=parseFloat($('interval').value)||3;if(vdur)$('cEst').textContent=Math.min(Math.ceil(vdur/i),300)+(vdur/i>300?' (সর্বোচ্চ ৩০০)':'')}
$('interval').oninput=est;
$('vmode').onchange=e=>{$('audio').style.display=e.target.value==='file'?'block':'none';$('autoBox').style.display=e.target.value==='auto'?'block':'none';if(e.target.value==='auto')loadVoices()};

async function loadMeta(f){
  const v=document.createElement('video');v.preload='metadata';v.src=URL.createObjectURL(f);
  await new Promise((ok,er)=>{v.onloadedmetadata=ok;v.onerror=er});
  vdur=v.duration;$('cDur').textContent=fmt(vdur);$('cRes').textContent=v.videoWidth+'×'+v.videoHeight;
  $('chips').style.display='flex';$('dropT').textContent='✅ '+f.name;est();$('extract').disabled=false;
  URL.revokeObjectURL(v.src);
}
$('vid').onchange=e=>{const f=e.target.files[0];if(f)loadMeta(f).catch(()=>msg('ভিডিওটি পড়া যায়নি','err'))};
const dz=$('drop');
['dragover','dragenter'].forEach(ev=>dz.addEventListener(ev,e=>{e.preventDefault();dz.classList.add('on')}));
['dragleave','drop'].forEach(ev=>dz.addEventListener(ev,e=>{e.preventDefault();dz.classList.remove('on')}));
dz.addEventListener('drop',e=>{const f=e.dataTransfer.files[0];if(f){$('vid').files=e.dataTransfer.files;loadMeta(f)}});

/* ভিডিওর সময় সরানো: seeked ইভেন্ট না এলেও (একই সময়ে seek হলে) আটকে থাকবে না */
const seekTo=(v,t)=>new Promise(res=>{
  let done=false;
  const fin=()=>{if(done)return;done=true;v.removeEventListener('seeked',fin);clearTimeout(to);res()};
  const to=setTimeout(fin,4000);
  v.addEventListener('seeked',fin);v.currentTime=t;
});

$('extract').onclick=async()=>{
  const f=$('vid').files[0];if(!f)return;
  $('extract').disabled=true;$('make').disabled=true;$('analyze').disabled=true;msg('');
  frames.forEach(b=>b.close&&b.close());
  frames=[];frameTimes=[];$('thumbs').innerHTML='';$('segs').innerHTML='';$('result').innerHTML='';$('delHint').style.display='block';
  const v=document.createElement('video');v.muted=true;v.preload='auto';v.src=URL.createObjectURL(f);
  try{
    await new Promise((ok,er)=>{v.onloadedmetadata=ok;v.onerror=()=>er(new Error('ভিডিওটি পড়া যায়নি, অন্য ফরম্যাট (MP4/WebM) চেষ্টা করুন'))});
    const step=parseFloat($('interval').value)||3;
    const total=Math.min(Math.ceil(v.duration/step),300);lastStep=step;
    $('tot').textContent=total;$('cnt').textContent=0;$('p1').style.display='block';
    /* ক্যানভাস ১২৮০×৭২০, তাই ফ্রেম এর চেয়ে বড় রাখলে শুধু মেমরি নষ্ট হয় (বড় ভিডিওতে ব্রাউজার ক্র্যাশ করত) */
    const sc=Math.min(1,W/v.videoWidth,H/v.videoHeight);
    const tmp=document.createElement('canvas');
    tmp.width=Math.max(1,Math.round(v.videoWidth*sc));tmp.height=Math.max(1,Math.round(v.videoHeight*sc));
    const tc=tmp.getContext('2d');
    for(let i=0;i<total;i++){
      const t=Math.min(i*step,Math.max(0,v.duration-0.05));
      $('p1t').textContent='ফ্রেম '+(i+1)+' বের হচ্ছে… ('+fmt(t)+')';
      await seekTo(v,t);
      tc.drawImage(v,0,0,tmp.width,tmp.height);
      frames.push(await createImageBitmap(tmp));frameTimes.push(t);
      drawFrame(tmp);
      const th=document.createElement('canvas');th.width=208;th.height=117;
      const s=Math.min(208/tmp.width,117/tmp.height),g=th.getContext('2d');
      g.fillStyle='#000';g.fillRect(0,0,208,117);
      g.drawImage(tmp,(208-tmp.width*s)/2,(117-tmp.height*s)/2,tmp.width*s,tmp.height*s);
      const fig=document.createElement('figure');
      fig.innerHTML='<img alt=""><span class="n">#'+(i+1)+'</span><span class="t">'+fmt(t)+'</span><button type="button" class="x" aria-label="মুছুন">✕</button>';
      fig.querySelector('img').src=th.toDataURL('image/jpeg',.6);
      $('thumbs').appendChild(fig);fig.scrollIntoView({block:'nearest'});
      const pct=Math.round((i+1)/total*100);
      $('cnt').textContent=i+1;$('p1b').style.width=pct+'%';$('p1p').textContent=pct+'%';
    }
    $('p1t').textContent='✅ সম্পন্ন: মোট '+frames.length+'টি ফ্রেম পাওয়া গেছে';
    msg(frames.length+'টি ফ্রেম প্রস্তুত। এখন ভয়েস বেছে ভিডিও তৈরি করুন।','ok');
    $('analyze').disabled=false;$('make').disabled=false;
  }catch(e){
    $('p1t').textContent='❌ ফ্রেম বের করা ব্যর্থ';
    msg('ত্রুটি: '+(e.message||e),'err');
    if(frames.length){$('analyze').disabled=false;$('make').disabled=false}
  }
  URL.revokeObjectURL(v.src);
  $('extract').disabled=false;
};

$('make').onclick=async()=>{
  if(!frames.length)return;
  if(prevOn)return msg('প্রিভিউ চলছে, শেষ হলে আবার চাপুন','err');
  $('make').disabled=true;$('result').innerHTML='';msg('');
  if($('vmode').value==='auto'){try{await makeAuto()}catch(e){msg('ত্রুটি: '+(e.message||e),'err')}$('make').disabled=false;return}
  try{
    const mode=$('vmode').value;
    let slide=parseFloat($('slide').value)||3,total,actx,dest,srcNode,mic;
    const stream=cv.captureStream(25);
    if(mode==='file'){
      const af=$('audio').files[0];if(!af)throw new Error('অডিও ফাইল বেছে নিন');
      actx=new AudioContext();dest=actx.createMediaStreamDestination();
      const buf=await actx.decodeAudioData(await af.arrayBuffer());
      srcNode=actx.createBufferSource();srcNode.buffer=buf;srcNode.connect(dest);
      total=buf.duration;slide=total/frames.length;
      dest.stream.getAudioTracks().forEach(t=>stream.addTrack(t));
    }else if(mode==='mic'){
      mic=await navigator.mediaDevices.getUserMedia({audio:true});
      mic.getAudioTracks().forEach(t=>stream.addTrack(t));total=slide*frames.length;
    }else total=slide*frames.length;
    const types=['video/mp4;codecs=avc1,mp4a.40.2','video/webm;codecs=vp9,opus','video/webm'];
    const mime=types.find(t=>MediaRecorder.isTypeSupported(t))||'';
    const rec=new MediaRecorder(stream,mime?{mimeType:mime}:{});
    const chunks=[];rec.ondataavailable=e=>e.data.size&&chunks.push(e.data);
    const done=new Promise(r=>rec.onstop=r);
    $('p2').style.display='block';
    if(mode==='mic'){for(let c=3;c>0;c--){$('p2t').textContent='মাইকে বলার জন্য প্রস্তুত হন… '+c;await new Promise(r=>setTimeout(r,1000))}}
    rec.start(500);if(srcNode)srcNode.start();
    const t0=performance.now();
    await new Promise(res=>{(function loop(){
      const el=(performance.now()-t0)/1000;
      const i=Math.min(Math.floor(el/slide),frames.length-1);
      {const loc=el-i*slide,tw=Math.min(trMs()/1000,slide*0.4);compose(i,Math.min(1,loc/slide),(i<frames.length-1&&tw>0&&loc>slide-tw)?(loc-(slide-tw))/tw:0)}
      const pct=Math.min(100,Math.round(el/total*100));
      $('p2t').textContent='রেকর্ড হচ্ছে: স্লাইড '+(i+1)+'/'+frames.length+' (ট্যাব খোলা রাখুন)';
      $('p2b').style.width=pct+'%';$('p2p').textContent=pct+'%';
      if(el>=total)return res();requestAnimationFrame(loop);
    })()});
    rec.stop();await done;
    if(mic)mic.getTracks().forEach(t=>t.stop());if(actx)actx.close();
    const ext=mime.includes('mp4')?'mp4':'webm';
    const url=URL.createObjectURL(new Blob(chunks,{type:mime||'video/webm'}));
    $('result').innerHTML='<video controls src="'+url+'"></video><a href="'+url+'" download="slideshow.'+ext+'"><button type="button" class="btn">⬇️ ডাউনলোড ('+ext.toUpperCase()+')</button></a>';
    $('p2t').textContent='✅ ভিডিও তৈরি হয়েছে';msg('প্রিভিউ দেখে ডাউনলোড করুন।','ok');
  }catch(e){msg('ত্রুটি: '+(e.message||e),'err')}
  $('make').disabled=false;
};

/* ===== ট্রানজিশন ও ছবির অ্যানিমেশন ===== */
const ANIMS=['zin','panl','zout','panu','panr','pand'],TRS=['fade','sl','zoom','wipe','su','sr'];
const pick=(arr,i,m)=>m==='rand'?arr[(i*5+2)%arr.length]:m;
const trMs=()=>$('trans').value==='none'?0:700;
function anim(src,p,k){
  const s=Math.min(W/src.width,H/src.height),bw=src.width*s,bh=src.height*s;
  let z=1,dx=0,dy=0;
  if(k==='zin')z=1+.14*p;else if(k==='zout')z=1.14-.14*p;
  else if(k!=='none'){z=1.12;const m=.05;
    if(k==='panl')dx=W*m*(1-2*p);else if(k==='panr')dx=W*m*(2*p-1);
    else if(k==='panu')dy=H*m*(1-2*p);else if(k==='pand')dy=H*m*(2*p-1)}
  ctx.save();ctx.translate(W/2+dx,H/2+dy);ctx.scale(z,z);ctx.drawImage(src,-bw/2,-bh/2,bw,bh);ctx.restore();
}
function compose(i,p,tp){
  const am=$('anim').value,tm=$('trans').value;
  const ka=am==='none'?'none':pick(ANIMS,i,am);
  ctx.fillStyle='#000';ctx.fillRect(0,0,W,H);
  if(tp<=0||i>=frames.length-1||tm==='none'){anim(frames[i],p,ka);return}
  const kt=pick(TRS,i,tm),e=tp<.5?2*tp*tp:1-Math.pow(-2*tp+2,2)/2;
  const kb=am==='none'?'none':pick(ANIMS,i+1,am),A=frames[i],B=frames[i+1];
  if(kt==='fade'){anim(A,1,ka);ctx.globalAlpha=e;anim(B,0,kb);ctx.globalAlpha=1}
  else if(kt==='sl'||kt==='sr'){const d=kt==='sl'?-1:1;
    ctx.save();ctx.translate(d*W*e,0);anim(A,1,ka);ctx.restore();
    ctx.save();ctx.translate(-d*W*(1-e),0);anim(B,0,kb);ctx.restore()}
  else if(kt==='su'){ctx.save();ctx.translate(0,-H*e);anim(A,1,ka);ctx.restore();
    ctx.save();ctx.translate(0,H*(1-e));anim(B,0,kb);ctx.restore()}
  else if(kt==='zoom'){anim(A,1,ka);ctx.globalAlpha=e;ctx.save();ctx.translate(W/2,H/2);
    const z=1.4-.4*e;ctx.scale(z,z);ctx.translate(-W/2,-H/2);anim(B,0,kb);ctx.restore();ctx.globalAlpha=1}
  else{anim(A,1,ka);ctx.save();ctx.beginPath();ctx.rect(0,0,W*e,H);ctx.clip();anim(B,0,kb);ctx.restore()}
}
async function doTrans(i,st){
  const ms=trMs();if(!ms||i>=frames.length-1)return;
  const t0=performance.now();
  while(performance.now()-t0<ms){st.tp=Math.min(.999,(performance.now()-t0)/ms);await sleep(16)}
  st.tp=0;
}
let prevOn=false;
$('prev').onclick=async()=>{
  if(!frames.length||prevOn||$('make').disabled)return;prevOn=true;
  const sl=(parseFloat($('slide').value)||3)*1000;
  for(let i=0;i<frames.length;i++){
    const t0=performance.now();
    while(true){
      const el=performance.now()-t0;if(el>=sl)break;
      const tw=Math.min(trMs(),sl*.4);
      compose(i,el/sl,(i<frames.length-1&&tw>0&&el>sl-tw)?(el-(sl-tw))/tw:0);
      await sleep(16);
    }
  }
  compose(frames.length-1,1,0);prevOn=false;
};

/* ===== অটো ভয়েস ওভার ===== */
let lastStep=3;
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const setP3=(t,p)=>{$('p3').style.display='block';$('p3t').textContent=t;if(p!=null){$('p3b').style.width=p+'%';$('p3p').textContent=p+'%'}};
function loadVoices(){
  if(!('speechSynthesis' in window)){$('autoHint').textContent='এই ব্রাউজারে ভয়েস (Text-to-speech) সাপোর্ট নেই, Chrome বা Edge ব্যবহার করুন।';return}
  const tl=$('tl').value,all=speechSynthesis.getVoices(),p=tl==='orig'?'':tl.split('-')[0].toLowerCase();
  const l=all.filter(v=>!p||v.lang.toLowerCase().replace('_','-').startsWith(p));
  const keep=$('voiceSel').value;
  $('voiceSel').innerHTML='';
  (l.length?l:all).forEach(v=>{const o=document.createElement('option');o.value=v.voiceURI;o.textContent=v.name+' ('+v.lang+')';$('voiceSel').appendChild(o)});
  if(keep&&[...$('voiceSel').options].some(o=>o.value===keep))$('voiceSel').value=keep;
  $('autoHint').textContent=(!l.length&&p)?'এই ভাষার কোনো ভয়েস আপনার ডিভাইসে নেই, তাই অন্য ভয়েস দেখানো হচ্ছে। ডিভাইসের Text-to-speech সেটিংসে ভাষাটি যোগ করুন।':'';
}
if('speechSynthesis' in window){speechSynthesis.onvoiceschanged=loadVoices}
$('tl').onchange=loadVoices;

async function getAudio16k(file){
  const ac=new (window.AudioContext||window.webkitAudioContext)();
  const dec=await ac.decodeAudioData(await file.arrayBuffer());ac.close();
  const oc=new OfflineAudioContext(1,Math.ceil(dec.duration*16000),16000);
  const s=oc.createBufferSource();s.buffer=dec;s.connect(oc.destination);s.start();
  return (await oc.startRendering()).getChannelData(0);
}
async function translate(text,to){
  const lang=to==='zh-CN'?'zh-CN':to.split('-')[0];
  const parts=text.match(/[^.!?।]+[.!?।]*\s*/g)||[text],pieces=[];let cur='';
  for(const s of parts){if((cur+s).length>450){pieces.push(cur);cur=s}else cur+=s}
  if(cur)pieces.push(cur);
  let out='';
  for(const q of pieces){
    try{
      const r=await fetch('https://api.mymemory.translated.net/get?q='+encodeURIComponent(q)+'&langpair=Autodetect|'+lang);
      const j=await r.json();
      out+=(j.responseStatus==200&&j.responseData.translatedText)?j.responseData.translatedText+' ':q+' ';
    }catch(e){throw new Error('অনুবাদ সার্ভিসে যুক্ত হওয়া যায়নি (ইন্টারনেট/ব্লক)')}
  }
  return out.trim();
}
$('analyze').onclick=async()=>{
  const f=$('vid').files[0];
  if(!f||!frames.length)return msg('আগে ফ্রেম বের করুন','err');
  $('analyze').disabled=true;msg('');$('segs').innerHTML='';
  try{
    setP3('ভিডিও থেকে অডিও আলাদা হচ্ছে…',null);
    const audio=await getAudio16k(f);
    setP3('স্পিচ মডেল লোড হচ্ছে…',0);
    const {pipeline}=await import('https://cdn.jsdelivr.net/npm/@huggingface/transformers@3.3.3');
    const asr=await pipeline('automatic-speech-recognition',$('wm').value,{progress_callback:d=>{if(d.status==='progress')setP3('মডেল ডাউনলোড: '+String(d.file).split('/').pop(),Math.round(d.progress))}});
    setP3('কথা শনাক্ত হচ্ছে… (ভিডিও বড় হলে সময় লাগবে)',null);
    const out=await asr(audio,{return_timestamps:true,chunk_length_s:30,stride_length_s:5});
    const n=frames.length,texts=Array(n).fill('');
    (out.chunks||[{timestamp:[0],text:out.text}]).forEach(c=>{
      const ct=c.timestamp[0]||0;let i=0;for(let k=0;k<n;k++){if(frameTimes[k]<=ct+0.001)i=k}
      texts[i]=(texts[i]+' '+c.text).trim();
    });
    if(!texts.some(Boolean))throw new Error('ভিডিওতে কোনো কথা শনাক্ত হয়নি');
    const to=$('tl').value;
    if(to!=='orig'){
      for(let i=0;i<n;i++){
        setP3('অনুবাদ হচ্ছে… স্লাইড '+(i+1)+'/'+n,Math.round(i/n*100));
        if(texts[i])texts[i]=await translate(texts[i],to);
      }
    }
    texts.forEach((t,i)=>{
      const d=document.createElement('div');d.className='seg';
      const b=document.createElement('b');b.textContent='#'+(i+1);
      const ta=document.createElement('textarea');ta.value=t;ta.placeholder='(এই স্লাইডে কোনো কথা নেই)';
      d.appendChild(b);d.appendChild(ta);$('segs').appendChild(d);
    });
    setP3('✅ বিশ্লেষণ সম্পন্ন: টেক্সট দরকারে ঠিক করে ভিডিও তৈরি করুন',100);
    loadVoices();
  }catch(e){
    setP3('❌ ব্যর্থ',null);
    msg('ত্রুটি: '+(e.message||e)+' (ইন্টারনেট সংযোগ দেখুন; মডেল প্রথমবার Hugging Face থেকে নামে, অ্যাড-ব্লকার/ফায়ারওয়াল থাকলে বন্ধ করে আবার চেষ্টা করুন)','err');
  }
  $('analyze').disabled=false;
};

async function makeAuto(){
  const texts=[...document.querySelectorAll('#segs textarea')].map(t=>t.value.trim());
  if(texts.length!==frames.length)throw new Error('আগে “অডিও বিশ্লেষণ ও অনুবাদ করুন” চালান');
  if(!('speechSynthesis' in window))throw new Error('এই ব্রাউজারে ভয়েস সাপোর্ট নেই, Chrome বা Edge ব্যবহার করুন');
  const voice=speechSynthesis.getVoices().find(v=>v.voiceURI===$('voiceSel').value);
  if(!voice)throw new Error('একটি ভয়েস বেছে নিন');
  speechSynthesis.cancel();
  let cap;
  try{cap=await navigator.mediaDevices.getDisplayMedia({video:true,audio:true,preferCurrentTab:true})}
  catch(e){throw new Error('অনুমতি দিন: এই ট্যাব বেছে “Share tab audio” অন রাখুন')}
  const at=cap.getAudioTracks();
  cap.getVideoTracks().forEach(t=>t.stop());
  if(!at.length)throw new Error('ট্যাব অডিও শেয়ার হয়নি, আবার চেষ্টা করুন');
  const stream=cv.captureStream(25);stream.addTrack(at[0]);
  const types=['video/mp4;codecs=avc1,mp4a.40.2','video/webm;codecs=vp9,opus','video/webm'];
  const mime=types.find(t=>MediaRecorder.isTypeSupported(t))||'';
  const rec=new MediaRecorder(stream,mime?{mimeType:mime}:{});
  const chunks=[];rec.ondataavailable=e=>e.data.size&&chunks.push(e.data);
  const done=new Promise(r=>rec.onstop=r);
  const minT=(parseFloat($('slide').value)||3)*1000;
  const st={i:0,t0:performance.now(),est:3000,tp:0};window._st=st;
  compose(0,0,0);
  const iv=setInterval(()=>compose(st.i,Math.min(1,(performance.now()-st.t0)/st.est),st.tp),40);
  $('p2').style.display='block';
  rec.start(500);
  try{
    for(let i=0;i<frames.length;i++){
      st.i=i;st.t0=performance.now();st.est=Math.max(minT,(texts[i]||'').length*65);st.tp=0;
      const pct=Math.round(i/frames.length*100);
      $('p2t').textContent='ভয়েস ওভার: স্লাইড '+(i+1)+'/'+frames.length+' (ট্যাব খোলা রাখুন)';
      $('p2b').style.width=pct+'%';$('p2p').textContent=pct+'%';
      const t0=performance.now();
      if(texts[i])await new Promise(res=>{
        const u=new SpeechSynthesisUtterance(texts[i]);u.voice=voice;u.lang=voice.lang;
        let fin=false;
        const done=()=>{if(fin)return;fin=true;clearTimeout(wd);res()};
        /* কিছু ভয়েসে (বিশেষ করে অনলাইন ভয়েসে) onend আসে না, তখন পুরো রেন্ডার আটকে যেত */
        const wd=setTimeout(()=>{speechSynthesis.cancel();done()},Math.max(10000,texts[i].length*180));
        u.onend=u.onerror=done;speechSynthesis.speak(u);
      });
      await sleep(Math.max(300,minT-(performance.now()-t0)));
      st.t0=performance.now()-st.est;
      await doTrans(i,st);
    }
  }finally{
    clearInterval(iv);speechSynthesis.cancel();
  }
  await sleep(500);rec.stop();await done;
  at.forEach(t=>t.stop());
  $('p2b').style.width='100%';$('p2p').textContent='100%';
  const ext=mime.includes('mp4')?'mp4':'webm';
  const url=URL.createObjectURL(new Blob(chunks,{type:mime||'video/webm'}));
  $('result').innerHTML='<video controls src="'+url+'"></video><a href="'+url+'" download="slideshow.'+ext+'"><button type="button" class="btn">⬇️ ডাউনলোড ('+ext.toUpperCase()+')</button></a>';
  $('p2t').textContent='✅ ভিডিও তৈরি হয়েছে';msg('প্রিভিউ দেখে ডাউনলোড করুন।','ok');
}

/* ===== ফ্রেম মুছে ফেলা ===== */
let frameTimes=[];
function renum(){
  [...$('thumbs').children].forEach((f,k)=>f.querySelector('.n').textContent='#'+(k+1));
  [...$('segs').children].forEach((d,k)=>d.querySelector('b').textContent='#'+(k+1));
}
function delFrame(idx){
  if(idx<0||idx>=frames.length)return;
  const ss=[...$('segs').children];
  if(ss.length===frames.length){
    const ta=ss[idx].querySelector('textarea'),tg=ss[idx-1]||ss[idx+1];
    if(tg&&ta.value.trim()){
      const t2=tg.querySelector('textarea');
      t2.value=idx>0?(t2.value+' '+ta.value).trim():(ta.value+' '+t2.value).trim();
    }
    ss[idx].remove();
  }
  if(frames[idx].close)frames[idx].close();
  frames.splice(idx,1);frameTimes.splice(idx,1);
  $('thumbs').children[idx].remove();
  renum();
  $('cnt').textContent=frames.length;$('tot').textContent=frames.length;
  $('p1t').textContent='🗑 ফ্রেম #'+(idx+1)+' মুছে ফেলা হয়েছে';
  if(frames.length){
    compose(Math.min(idx,frames.length-1),0,0);
    msg('বর্তমানে মোট '+frames.length+'টি ফ্রেম আছে।','ok');
  }else{
    ctx.fillStyle='#000';ctx.fillRect(0,0,W,H);
    $('make').disabled=true;$('analyze').disabled=true;
    msg('সব ফ্রেম মুছে গেছে। আবার “ফ্রেম বের করুন” চাপুন।','err');
  }
}
$('thumbs').addEventListener('click',e=>{
  const b=e.target.closest('.x');
  if(!b||$('make').disabled||$('analyze').disabled||prevOn)return;
  delFrame([...$('thumbs').children].indexOf(b.parentElement));
});
