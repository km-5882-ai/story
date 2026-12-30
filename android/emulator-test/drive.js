const {execFileSync}=require('child_process');const A='adb';const sh=(...a)=>execFileSync(A,a).toString();const sl=ms=>new Promise(r=>setTimeout(r,ms));
(async()=>{const pid=sh('shell','pidof','com.antlinc.story').trim();sh('forward','tcp:9333','localabstract:webview_devtools_remote_'+pid);
const t=(await(await fetch('http://127.0.0.1:9333/json')).json())[0];console.log(t.url,(await(await fetch('http://127.0.0.1:9333/json/version')).json()).Browser);
const w=new WebSocket(t.webSocketDebuggerUrl.replace('localhost','127.0.0.1'));await new Promise(r=>w.onopen=r);let n=0;const P={};w.onmessage=m=>{const d=JSON.parse(m.data);P[d.id]&&P[d.id](d)};
const ev=e=>new Promise(r=>{const i=++n;P[i]=d=>r(d.result.exceptionDetails?'EXC '+JSON.stringify(d.result.exceptionDetails.exception):d.result.result.value);w.send(JSON.stringify({id:i,method:'Runtime.evaluate',params:{expression:e,awaitPromise:true,returnByValue:true,userGesture:true}}))});
for(const e of process.argv.slice(2)){if(/^\d+$/.test(e)){await sl(+e);continue}console.log('>',e.slice(0,90),'=>',JSON.stringify(await ev(e)))}w.close()})()
