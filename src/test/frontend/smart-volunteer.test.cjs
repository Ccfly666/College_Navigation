const fs=require('fs'),vm=require('vm'),assert=require('assert/strict'),path=require('path');
const base=path.resolve(__dirname,'../../main/resources/static/CN_Web');let config;let calls=[];
const sandbox={Vue:{component(name,c){config=c}},URLSearchParams,location:{search:''},axios(req){calls.push(req);return Promise.resolve({data:{code:1,data:{}}})},console,confirm:()=>true,prompt:()=>null};
vm.runInNewContext(fs.readFileSync(path.join(base,'JS/smart-volunteer-view.js'),'utf8')+'\n'+fs.readFileSync(path.join(base,'JS/smart-volunteer.js'),'utf8'),sandbox);
function state(){const s=config.data();s.$set=(o,k,v)=>o[k]=v;for(const[k,f]of Object.entries(config.methods))s[k]=f.bind(s);return s}
(async()=>{
 const s=state();s.profile.version=3;s.settings.strategy='REGION';s.stale=true;s.draft=[{id:1,locked:true,manual:false},{id:2,locked:false,manual:true}];s.excluded=[9];
 const p=JSON.parse(JSON.stringify(s.payload()));assert.equal(p.profileVersion,3);assert.equal(p.items[0].locked,true);assert.equal(p.items[1].manual,true);assert.deepEqual(p.excluded,[9]);
 s.pending={items:[{id:1,locked:true},{id:3}],invalid:[{id:99}]};s.accept();assert.equal(s.draft[1].id,2,'invalid preview must not mutate the draft');
 s.pending.invalid=[];s.accept();assert.equal(s.draft[1].id,3);assert.equal(s.stale,false);assert.equal(s.tab,'draft');
 s.remove(1);assert.equal(s.draft.length,1);assert.ok(s.excluded.includes(3));s.restore();assert.equal(s.draft[1].id,3);assert.ok(!s.excluded.includes(3));
 s.move(1,-1);assert.equal(s.draft[0].id,3);assert.equal(s.draft[1].locked,true);
 s.dirty=true;await s.save(false);assert.equal(calls.length,0,'unsaved profile may not submit plans');assert.ok(s.error.includes('档案'));
 s.dirty=false;s.stale=true;await s.save(false);assert.equal(calls.length,0,'stale draft requires an accepted preview');
 const html=fs.readFileSync(path.join(base,'HTML/index.html'),'utf8');
 assert.ok(html.includes('recordIntent = false'));assert.ok(html.includes('runVolunteerQuery(false, false)'),'default initialization uses the real query without footprint tracking');
 assert.equal((html.match(/runVolunteerQuery\(true, true\)/g)||[]).length,1,'only the explicit submit entry may request intent tracking');
 assert.ok(html.includes('get_comment(trend_major,undefined,commentPage+1,true)'));
 assert.ok(html.includes("scrollIntoView({block:'start',behavior:'smooth'})"));
 assert.ok(!fs.readFileSync(path.join(base,'JS/platform-v2.js'),'utf8').includes("this.user.username==='yzy'"));
 console.log('PASS: typed request payload, invalid preview isolation, explicit apply, removed-item undo, reordering, dirty/stale save guards, explicit-query history and comment top scroll');
})().catch(e=>{console.error(e);process.exitCode=1});

