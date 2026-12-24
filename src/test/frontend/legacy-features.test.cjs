const fs=require('fs'),vm=require('vm'),assert=require('assert/strict'),path=require('path');
const base=path.resolve(__dirname,'../../main/resources/static/CN_Web');
const tick=()=>new Promise(setImmediate);
function create(script,api){let config;const stop={};const storage=new Map();const sandbox={Vue:function(c){config=c;throw stop;},axios:api,localStorage:{getItem:k=>storage.get(k),setItem:(k,v)=>storage.set(k,v),removeItem:k=>storage.delete(k)},Date,Math,cocoMessage:{error(){}}};try{vm.runInNewContext(script,sandbox);}catch(e){if(e!==stop)throw e;}const state=config.data;state.$set=(obj,key,value)=>obj[key]=value;for(const [k,f] of Object.entries(config.methods))state[k]=f.bind(state);return {state,storage};}
(async()=>{
 let calls=[],release;
 const wallet=create(fs.readFileSync(path.join(base,'JS/wallet.js'),'utf8'),{get:url=>Promise.resolve({data:{data:url==='/api/wallet/requests'?[{status:'PENDING'}]:{balance:'0.00',records:[],total:0,pageNum:1,pages:0}}}),post:(url,body)=>{calls.push({url,body});return new Promise((resolve,reject)=>release={resolve,reject});}});
 wallet.state.username='alice';wallet.state.amount='12.34';wallet.state.recharge();wallet.state.recharge();assert.equal(calls.length,1);const key=calls[0].body.requestKey;
 release.reject({response:{status:503}});await tick();wallet.state.recharge();assert.equal(calls[1].body.requestKey,key);
 release.resolve({data:{data:{status:'PENDING'}}});await tick();assert.equal(wallet.state.balance,'0.00','submitting a request must not credit the balance');assert.equal(wallet.state.requests[0].status,'PENDING');assert.equal(wallet.storage.size,0);assert.equal(wallet.state.busy,false);assert.ok(wallet.state.notice.includes('等待管理员'));
 wallet.state.amount='0.001';wallet.state.recharge();assert.equal(calls.length,2);assert.ok(wallet.state.error);
 const html=fs.readFileSync(path.join(base,'HTML/index.html'),'utf8'),script=[...html.matchAll(/<script\b[^>]*>([\s\S]*?)<\/script>/gi)].map(m=>m[1]).find(s=>s.includes('new Vue'));
 calls=[];const comments=create(script,{put:(url,body)=>{calls.push({url,body});return new Promise(resolve=>release=resolve);}}).state;
 comments.comment_id=[7];comments.numflag=[1];comments.comment_goodnum=[29];comments.comment_badnum=[3];comments.zanadd(0);comments.zanadd(0);assert.equal(calls.length,1);assert.equal(calls[0].body.state,0);
 release({data:{data:{good:28,bad:3,reaction:0}}});await tick();assert.equal(comments.numflag[0],0);comments.caiadd(0);assert.equal(calls[1].body.state,-1);release({data:{data:{good:28,bad:4,reaction:-1}}});await tick();assert.equal(comments.numflag[0],-1);
 comments.zanadd(0);comments.comment_id=[8];release({data:{data:{good:29,bad:3,reaction:1}}});await tick();assert.equal(comments.numflag[0],-1,'stale page reply ignored');
 const profile=fs.readFileSync(path.join(base,'HTML/userindex.html'),'utf8'),recharge=fs.readFileSync(path.join(base,'HTML/recharge.html'),'utf8');assert.ok(!profile.includes('AI提问次数'));assert.ok(!profile.includes('发送动态'));assert.ok(!recharge.includes('会员'));assert.ok(!/v-if="v[=<>]/.test(html));assert.ok(!/chance:|\bv:\s*['"\d]/.test(html));
 const news=JSON.parse(fs.readFileSync(path.join(base,'../data/news.json'),'utf8'));assert.equal(news.items.length,9);assert.equal(news.items.filter(n=>n.featured).length,4);for(const n of news.items){assert.match(n.url,/^https:\/\//);assert.ok(n.publishedAt<=news.verifiedAt);assert.ok(n.publisher&&n.title&&n.summary);}
 console.log('PASS: wallet retry key and double-click guard; comment persisted state/toggle/switch/stale response; retired UI absent; 9 sourced articles');
})().catch(e=>{console.error(e);process.exitCode=1;});
