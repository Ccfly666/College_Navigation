const fs=require('fs'),vm=require('vm'),assert=require('assert/strict'),path=require('path');
const html=fs.readFileSync(path.join(__dirname,'../../main/resources/static/CN_Web/HTML/index.html'),'utf8');
const script=[...html.matchAll(/<script\b[^>]*>([\s\S]*?)<\/script>/gi)].map(m=>m[1]).find(s=>s.includes('new Vue'));
let config;const stop={},sockets=[],warnings=[];
class Socket{static OPEN=1;constructor(url){this.url=url;this.readyState=0;this.frames=[];sockets.push(this);}send(text){this.frames.push(JSON.parse(text));}}
const context=vm.createContext({Vue:function(value){config=value;throw stop;},window:{location:{protocol:'https:',host:'demo.example:8443'}},WebSocket:Socket,console:{log(){},error(){}},document:{querySelectorAll(){return[];},getElementById(){return{};}},cocoMessage:{warning:m=>warnings.push(m),error:m=>warnings.push(m)},setTimeout(){}});
try{vm.runInContext(script,context);}catch(error){if(error!==stop)throw error;}
assert.ok(config);const view=config.data;view.$nextTick=f=>f();view.$refs={chatBox:{scrollTop:0,scrollHeight:1}};
for(const [name,fn]of Object.entries(config.methods))view[name]=fn.bind(view);
view.AI_init();assert.equal(sockets[0].url,'wss://demo.example:8443/AI_chat');
view.AI_question_data.content='你好';view.submit();assert.equal(sockets[0].frames.length,0);
sockets[0].readyState=Socket.OPEN;sockets[0].onopen();view.submit();assert.equal(sockets[0].frames.length,0);
view.AI_onMessage({data:JSON.stringify({type:'ready',configured:true,message:'已就绪'})});view.submit();assert.equal(sockets[0].frames[0].content,'你好');assert.equal(sockets[0].frames[0].username,undefined);assert.equal(view.flag,0);assert.equal(view.msg_arrive,0);
view.AI_question_data.content='第二次';view.submit();assert.equal(sockets[0].frames.length,1);view.AI_question_data.content='';
view.AI_onMessage({data:JSON.stringify({type:'error',code:'AI_RATE_LIMITED',message:'稍后重试'})});assert.equal(view.flag,1);assert.equal(view.msg_arrive,1);assert.equal(view.AI_question_data.content,'你好');
view.submit();assert.equal(sockets[0].frames.length,2);view.AI_onMessage({data:JSON.stringify({type:'answer',content:'真实回答'})});assert.equal(view.aihistory_data.at(-1).message,'真实回答');
view.AI_question_data.content='好'.repeat(2001);view.submit();assert.equal(sockets[0].frames.length,2);
view.AI_question_data.content='连接测试';view.submit();view.AI_onError();assert.equal(view.flag,1);assert.equal(view.AI_question_data.content,'连接测试');view.AI_onClose();assert.equal(view.AI_ws_flag,0);assert.equal(view.AI_ready,false);
view.AI_init();assert.equal(sockets.length,2);view.AI_onMessage({data:'bad-json'});assert.equal(view.flag,1);assert.equal(view.msg_arrive,1);

const current=sockets[1];current.readyState=Socket.OPEN;current.onopen();view.AI_onMessage({data:JSON.stringify({type:'ready',configured:true,message:'ready'})});view.AI_question_data.content='流式测试';view.submit();const requestId=current.frames.at(-1).requestId;assert.ok(requestId);
const frame=(type,content,id=requestId)=>view.AI_onMessage({data:JSON.stringify({type,content,requestId:id})});
frame('start');assert.equal(view.flag,0);frame('delta','第一');const count=view.aihistory_data.length;assert.equal(view.aihistory_data.at(-1).message,'第一');assert.equal(view.flag,0);assert.equal(view.msg_arrive,1);
frame('delta','污染','stale-id');assert.equal(view.aihistory_data.at(-1).message,'第一');frame('delta','第二');assert.equal(view.aihistory_data.length,count);assert.equal(view.aihistory_data.at(-1).message,'第一第二');frame('done');assert.equal(view.flag,1);assert.equal(view.aihistory_data.length,count);frame('delta','迟到');assert.equal(view.aihistory_data.at(-1).message,'第一第二');
view.AI_question_data.content='失败流';view.submit();const failedId=current.frames.at(-1).requestId;frame('start',undefined,failedId);frame('delta','部分回答',failedId);view.AI_onMessage({data:JSON.stringify({type:'error',requestId:failedId,message:'连接中断'})});assert.ok(view.aihistory_data.at(-1).message.includes('未完成'));assert.equal(view.flag,1);assert.equal(view.AI_question_data.content,'失败流');
assert.ok(!html.includes('ws://localhost:8080/AI_chat'));assert.ok(!html.includes('consume_money(10)'));
console.log('PASS: deployed WSS origin, readiness, busy guard, error retry, input limit, disconnect recovery and no fake quota purchase');
