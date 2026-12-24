const fs=require('fs'),vm=require('vm'),assert=require('assert/strict'),path=require('path');
const store=new Map(),requests=[];let requestHook,responseHook,errorHook;
const window={location:{href:'http://localhost/CN_Web/HTML/Login.html',origin:'http://localhost'},localStorage:{getItem:k=>store.get(k)||null,setItem:(k,v)=>store.set(k,v),removeItem:k=>store.delete(k)},axios:{interceptors:{request:{use:f=>requestHook=f},response:{use:(ok,fail)=>{responseHook=ok;errorHook=fail;}}}},fetch:async (url,options)=>{requests.push({url,options});return {status:200};}};
vm.runInNewContext(fs.readFileSync(path.join(__dirname,'../../main/resources/static/CN_Web/JS/auth.js'),'utf8'),{window,URL,Headers,Promise});
(async()=>{
 responseHook({config:{url:'/identify'},data:{code:1,data:{token:'signed-token'}}});assert.equal(window.CollegeAuth.token(),'signed-token');
 assert.equal(requestHook({url:'/api/cart',headers:{}}).headers.Authorization,'Bearer signed-token');
 assert.equal(requestHook({url:'/identify',headers:{}}).headers.Authorization,undefined);
 assert.equal(requestHook({url:'https://external.example/api',headers:{}}).headers.Authorization,undefined);
 await window.fetch('/api/orders',{headers:{'X-Test':'kept'}});assert.equal(requests[0].options.headers.get('Authorization'),'Bearer signed-token');assert.equal(requests[0].options.headers.get('X-Test'),'kept');
 await window.fetch('https://external.example/api');assert.equal(requests[1].options.headers,undefined);
 await assert.rejects(errorHook({response:{status:401}}));assert.equal(window.CollegeAuth.token(),null);
 window.CollegeAuth.save({token:'second'});await window.CollegeAuth.logout();assert.equal(window.CollegeAuth.token(),null);assert.equal(requests[requests.length-1].options.headers,undefined);assert.equal(requests[requests.length-1].options.credentials,'same-origin');assert.equal(window.location.href,'/CN_Web/HTML/Login.html');
 console.log('PASS: JWT storage, Axios/fetch auth headers, origin guard, 401 clearing and logout');
})().catch(e=>{console.error(e);process.exitCode=1;});
