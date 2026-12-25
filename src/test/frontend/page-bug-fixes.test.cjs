const fs=require('fs'),vm=require('vm'),assert=require('assert/strict'),path=require('path');
const root=path.resolve(__dirname,'../../..'),base=path.join(root,'src/main/resources/static/CN_Web');
function view(name,api){let config;const stop={};let location={href:'',replace(url){this.href=url;}};const html=fs.readFileSync(path.join(base,'HTML',name+'.html'),'utf8');
 const scripts=[...html.matchAll(/<script\b[^>]*>([\s\S]*?)<\/script>/gi)].map(m=>m[1]);scripts.forEach(s=>new vm.Script(s));
 const sandbox={Vue:function(c){config=c;throw stop;},axios:api,window:{location},location,cocoMessage:{error(){},success(){},info(){}},console,document:{getElementById(){return{};},querySelectorAll(){return[];}}};
 try{vm.runInNewContext(scripts.find(s=>s.includes('new Vue')),sandbox);}catch(e){if(e!==stop)throw e;}
 const state=config.data;state.$nextTick=fn=>fn();state.$set=(obj,key,value)=>obj[key]=value;for(const [k,f]of Object.entries(config.methods))state[k]=f.bind(state);return{state,config,html,location};}
const tick=()=>new Promise(setImmediate);
(async()=>{
 let pending,reject,calls=[];const api={post:(url,body)=>{calls.push({url,body});return new Promise((resolve,no)=>{pending=resolve;reject=no;});}};
 const {state:admin,html}=view('admin',api);admin.addtype=1;admin.addflag=1;admin.overlyflag=1;admin.adduserdata.username='test';admin.getuserdata=()=>Promise.resolve();
 const first=admin.adddata();admin.adddata();assert.equal(calls.length,1);assert.equal(admin.formBusy,true);reject({response:{status:409,data:{msg:'用户名已存在'}}});await first;
 assert.equal(admin.addflag,1);assert.equal(admin.overlyflag,1);assert.equal(admin.adduserdata.username,'test');assert.equal(admin.formError,'用户名已存在');assert.equal(admin.formBusy,false);
 const retry=admin.adddata();pending({data:1});await retry;assert.equal(admin.addflag,0);assert.equal(admin.overlyflag,0);assert.equal(admin.formBusy,false);
 admin.edittype=3;admin.editflag=1;admin.overlyflag=1;admin.editgoodsdata.goodsname='kept';const edit=admin.editdata();reject({response:{data:{msg:'库存超出范围'}}});await edit;assert.equal(admin.editflag,1);assert.equal(admin.editgoodsdata.goodsname,'kept');assert.equal(admin.formBusy,false);
 assert.match(html,/edituserdata\.newusername[^>]*readonly/);assert.ok(!html.includes('option value="其他"'));assert.ok(!html.includes('共500+条'));assert.match(html,/:key="comment.id"/);
 admin.type=2;admin.deletetarget=17;admin.deleteprocess();assert.equal(calls.at(-1).body.id,17);pending({data:0});await tick();
 admin.manydeltype=2;admin.selectedCommentIds=[18,19];admin.manydeleteprocess();assert.deepEqual(Array.from(calls.at(-1).body.ids),[18,19]);pending({data:0});await tick();
 let payload;const profile=view('userindex',{put:(url,body)=>{payload=body;return Promise.reject({response:{data:{msg:'邮箱格式无效'}}});}}).state;
 profile.applyProfile({username:'alice',identify:'学生',phone:'13000000000',email:'a@example.com',sex:'女',src:'icon (1)',money:37,chance:5,time:'2026-12-10'});profile.openProfile();assert.equal(profile.draft.phone,'13000000000');assert.equal(profile.draft.sex,'女');profile.draft.email='bad';await profile.saveProfile();assert.equal(profile.editing,true);assert.equal(profile.draft.email,'bad');assert.equal(profile.profileError,'邮箱格式无效');assert.deepEqual(Object.keys(payload).sort(),['email','phone','sex','src']);assert.equal(profile.money,undefined);assert.equal(profile.chance,undefined);assert.equal(profile.v,undefined);
 let deny;const unauthorized=view('userindex',{post:()=>Promise.reject({response:{status:401}})});unauthorized.config.created.call(unauthorized.state);await tick();assert.equal(unauthorized.location.href,'Login.html');
 for(const name of ['shopcar','orders']){const page=view(name,{});page.state.message({response:{status:401}});assert.equal(page.state.unauthenticated,true);assert.match(page.html,/!unauthenticated && !rows.length/);assert.ok(page.html.includes('前往登录'));}
 const index=fs.readFileSync(path.join(base,'HTML/index.html'),'utf8'),script=fs.readFileSync(path.join(base,'JS/index.js'),'utf8');
 assert.match(index,/class_book_focus: bookorclass===1/);assert.match(index,/:value="majorSort"[^>]+setVolunteerSort/);assert.ok(!script.includes('resource_type[now_type]'));assert.ok(!script.includes('year.reverse()'));
 const loginHtml=fs.readFileSync(path.join(base,'HTML/Login.html'),'utf8'),platformCss=fs.readFileSync(path.join(base,'CSS/platform-v2.css'),'utf8');
 assert.equal((loginHtml.match(/VANTA\.CLOUDS\(/g)||[]).length,1,'original Vanta dynamic background must be preserved');
 assert.ok(loginHtml.includes('<span>忘记密码</span>') && !loginHtml.includes('暂未开放'),'forgot-password text is cleaned');
 assert.match(loginHtml,/<div id="clouds_backgound" class="auth-bg" aria-hidden="true"><\/div>/,'the single Vanta canvas targets a shared full-page background layer, not a left column');
 assert.match(loginHtml,/el: "#clouds_backgound"[\s\S]*mouseControls: false[\s\S]*skyColor: 0x41b0ca/);
 assert.ok(loginHtml.includes('three.r1234.min.js') && loginHtml.includes('vanta_clouds.min.js'));
 assert.ok(platformCss.includes('.auth-page.standalone .auth > .auth-bg') && platformCss.includes('.auth-page.standalone .auth-bg > .vanta-canvas'),'Vanta canvas fills the full-page background layer');
 assert.ok(platformCss.includes('.standalone .promo h1') && platformCss.includes('color:#173866'));
 assert.ok(platformCss.includes('.standalone .promo p') && platformCss.includes('color:#37577f'));
 assert.ok(!platformCss.includes('rgba(9,35,72,.66)'),'no added dark static overlay');
 assert.ok(platformCss.includes('backdrop-filter:blur(20px) saturate(125%)'),'natural glass card effect is retained');
 console.log('PASS: retained failed forms, double-submit guard, profile whitelist, identity read-only, comment IDs, login guidance, independent selection states, aligned year axis and preserved animation');
})().catch(e=>{console.error(e);process.exitCode=1;});
