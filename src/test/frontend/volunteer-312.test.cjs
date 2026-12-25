const fs=require('fs'),path=require('path'),vm=require('vm'),assert=require('assert/strict');
const root=path.resolve(__dirname,'../../..'),html=fs.readFileSync(path.join(root,'src/main/resources/static/CN_Web/HTML/index.html'),'utf8');
const policy=JSON.parse(fs.readFileSync(path.join(root,'src/main/resources/static/data/volunteer-312-policy.json'),'utf8'));
const script=[...html.matchAll(/<script\b[^>]*>([\s\S]*?)<\/script>/gi)].map(m=>m[1]).find(s=>s.includes('new Vue'));
function view(){let config;const calls=[],warnings=[],stop={};const context=vm.createContext({Vue:function(c){config=c;throw stop;},axios:{get:async url=>{assert.equal(url,'/data/volunteer-312-policy.json');return{data:policy};},post:async(url,body)=>{calls.push({url,body});return{data:{code:1,data:{records:[],total:0,pages:0,pageNum:1,pageSize:10}}};}},console:{log(){},error(){}},document:{querySelectorAll(){return[];},getElementById(){return{};}},window:{},cocoMessage:{error:m=>warnings.push(m),info:m=>warnings.push(m)},setTimeout(){}});try{vm.runInContext(script,context);}catch(e){if(e!==stop)throw e;}const v=config.data;v.$nextTick=f=>f();for(const [name,fn]of Object.entries(config.methods))v[name]=fn.bind(v);return{v,calls,warnings};}
(async()=>{
 const {v,calls,warnings}=view();assert.equal(v.school_level,'全部');assert.equal(v.canSubmitVolunteer(),false);await v.loadVolunteerPolicy();assert.equal(v.student_province,'贵州');assert.equal(v.main_subject,'物理');assert.equal(v.second_subject.join(','),'化学,生物');assert.equal(v.select_score,600);assert.equal(v.canSubmitVolunteer(),true);assert.ok(v.volunteerProvinceNotice().includes('2024'));
 const secondary=['化学','生物','政治','地理'];let combinations=0;
 for(const first of ['物理','历史'])for(let a=0;a<4;a++)for(let b=a+1;b<4;b++){
  v.second_subject=[];v.main_select(first);v.second_select(secondary[a]);assert.equal(v.canSubmitVolunteer(),false);v.second_select(secondary[b]);assert.equal(v.canSubmitVolunteer(),true);await v.start_select();const request=calls.at(-1).body;assert.equal(request.examMode,'3+1+2');assert.equal(request.firstSubject,first);assert.equal(request.secondarySubjects.length,2);assert.equal(request.major,undefined);combinations++;
 }
 assert.equal(combinations,12);
 v.main_select('物理');v.second_subject=[];v.second_select('化学');v.second_select('生物');v.second_select('政治');assert.equal(v.second_subject.length,2);assert.ok(warnings.length);v.second_select('生物');assert.equal(v.canSubmitVolunteer(),false);const count=calls.length;v.start_select();assert.equal(calls.length,count);v.second_select('地理');assert.equal(v.canSubmitVolunteer(),true);
 for(const province of ['北京','天津','上海','浙江','山东','海南','西藏','新疆']){v.student_province=province;assert.equal(v.canSubmitVolunteer(),false);v.start_select();assert.equal(calls.length,count);}
 v.student_province='河北';assert.ok(v.volunteerProvinceNotice().includes('2021'));await v.start_select();assert.ok(v.volunteerNotice.includes('暂无'));v.student_province='北京';v.resetVolunteerResults();assert.equal(v.majorQuery,null);assert.equal(v.majorlist.length,0);
 v.student_province='河北';v.main_subject='理科';assert.equal(v.canSubmitVolunteer(),false);v.main_subject='历史';v.second_subject=['化学','化学'];assert.equal(v.canSubmitVolunteer(),false);v.second_subject=['化学','物理'];assert.equal(v.canSubmitVolunteer(),false);
 const section=html.slice(html.indexOf('<form class="card filters volunteer-form"'),html.indexOf('<section ref="volunteerResults"'));
 assert.ok(!section.includes('旧高考地区按照文理科方案选择'));assert.ok(html.includes(':disabled="!canSubmitVolunteer() || major_load!==0"'));assert.ok(html.includes('r.data_year'));assert.ok(html.includes('r.admission_track'));assert.ok(html.includes('<option v-for="p in provinces">{{p}}</option>'));assert.ok(html.includes('@submit.prevent="start_select"'));
 // Vue 2 boolean attributes treat numeric zero as present; bindings must produce boolean false.
 v.main_subject='物理';v.second_subject=['化学','生物'];v.major_load=0;assert.equal(v.canSubmitVolunteer(),true);
 for(const binding of [...section.matchAll(/:disabled="([^"]+)"/g)].map(m=>m[1])) { const value=vm.runInNewContext(binding.replace(/&amp;/g,"&"),{...v,subject:"化学",canSubmitVolunteer:()=>true,majorPage:2,majorPages:3});assert.equal(typeof value,'boolean');assert.equal(value,false); }
 for(const score of [0,180,300,750]){v.select_score=score;assert.equal(v.canSubmitVolunteer(),true);}
 for(const score of [-1,751,900,600.5]){v.select_score=score;assert.equal(v.canSubmitVolunteer(),false);}
 console.log('PASS: all 12 front-end selections, deselection, duplicate/foreign subjects, unsupported provinces, shared policy, empty-state notice and query reset');
})().catch(e=>{console.error(e);process.exitCode=1;});
