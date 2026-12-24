/* Real 2025 candidates and owner-scoped plans. No browser-only recommendation data. */
(function(){
'use strict';
const clone=x=>JSON.parse(JSON.stringify(x));
const empty=()=>({province:'',score:null,rank:null,firstSubject:'',secondarySubjects:[],must:{},prefer:{},exclude:{},useAssessment:false,useFavorites:true,useHistory:false,version:0});
const api=(method,url,data)=>axios({method,url:'/api/smart/'+url,data}).then(r=>{if(r.data.code!==1)throw Error(r.data.msg);return r.data.data});
Vue.component('smart-volunteer',{
 data(){return{"workflow": [{"key": "profile", "icon": "UserRound", "title": "完善档案", "subtitle": "成绩、选科与个人偏好"}, {"key": "recommend", "icon": "Sparkles", "title": "获取推荐", "subtitle": "挑选你喜欢的院校专业"}, {"key": "draft", "icon": "ListChecks", "title": "整理志愿表", "subtitle": "调整、保存与比较方案"}], "strategyCards": [{"key": "COMPOSITE", "title": "综合考虑", "description": "兼顾各方面的想法", "icon": "Scale", "color": "blue"}, {"key": "MAJOR", "title": "专业优先", "description": "先选喜欢的专业", "icon": "BookOpen", "color": "peach"}, {"key": "SCHOOL", "title": "院校优先", "description": "更看重学校层次", "icon": "Landmark", "color": "lilac"}, {"key": "REGION", "title": "地区优先", "description": "更靠近心仪城市", "icon": "MapPin", "color": "teal"}], "editDim": "province", "editMode": "prefer", "optionSearch": "", "riskFilter": "", "favoriteType": "", "dimensionIcons": {"province": "Map", "city": "MapPin", "major": "BookOpen", "category": "Layers", "tags": "Landmark", "ownership": "Building2"}, "modeHints": {"prefer": "优先推荐这些选择，仍会保留其他合适选项。", "must": "只保留符合这些条件的结果，可能减少可选数量。", "exclude": "这些选择不会进入推荐和新保存的方案。"}, "interestNames": {"R": "实践型", "I": "研究型", "A": "艺术型", "S": "社会型", "E": "企业型", "C": "常规型"}, "scoreLabels": {"major": "专业", "region": "地区", "tags": "院校", "score": "分差", "assessment": "兴趣", "ownership": "性质", "favorites": "收藏", "history": "足迹"}, "favoriteLabels": {"school": "院校", "major": "标准专业", "relation": "招生专业"},tab:new URLSearchParams(location.search).get('tab')||'recommend',logged:false,loading:true,busy:false,error:'',notice:'',catalog:{majors:[],schools:[],cities:[],provinces:[],categories:[],total:{}},provinces:[],profile:empty(),assessment:{},settings:{strategy:'COMPOSITE',risk:'BALANCED',k:20,schoolCap:3,crossFill:false},preview:null,pending:null,draft:[],excluded:[],undo:[],plans:[],selected:null,planVersion:0,name:'我的志愿方案',favorites:[],favoriteDetails:{},history:[],comparison:null,compareA:'',compareB:'',dirty:false,stale:false,dragIndex:null,manualOptions:[],manualSelection:'',manualPlan:'',favoriteSearch:new URLSearchParams(location.search).get('majorSearch')||'',dimLabels:{province:'就读省份',city:'就读城市',major:'标准专业',category:'专业大类',tags:'院校标签',ownership:'院校性质'},modeLabels:{must:'必须满足',prefer:'优先考虑',exclude:'明确排除'},riskLabels:{REACH:'冲',MATCH:'稳',SAFE:'保',RESERVE:'备选',OUTSIDE:'档外'},strategyLabels:{COMPOSITE:'综合优先',MAJOR:'专业优先',SCHOOL:'院校优先',REGION:'地区优先'}}},
 template:SMART_VOLUNTEER_TEMPLATE,
 computed:{stepIndex(){return this.tab==='profile'?0:['draft','plans'].includes(this.tab)?2:1},
 totalPreferences(){return ['must','prefer','exclude'].reduce((n,mode)=>n+Object.values(this.profile[mode]||{}).reduce((sum,list)=>sum+list.length,0),0)},
 filteredOptionCount(){return this.options(this.editDim).filter(o=>!this.optionSearch||o.name.includes(this.optionSearch.trim())).length},
 visibleOptions(){return this.options(this.editDim).filter(o=>!this.optionSearch||o.name.includes(this.optionSearch.trim())).slice(0,30)},
 visibleCandidates(){return (this.preview?this.preview.items:[]).filter(c=>!this.riskFilter||c.risk===this.riskFilter)},
 visibleFavorites(){return this.favorites.filter(f=>!this.favoriteType||f.object_type===this.favoriteType)},
 replacementText(){if(!this.pending)return '';const pair=Object.entries(this.pending.diff.replaced||{})[0];if(!pair)return '请确认替换结果，其他志愿保持原顺序。';const old=this.draft.find(c=>c.id===Number(pair[0])),next=this.pending.items.find(c=>c.id===Number(pair[1]));return (old?old.school+' · '+old.major:'原志愿')+' → '+(next?next.school+' · '+next.major:'新选择')},
 missing(){let m=[];if(!this.profile.province)m.push('省份');if(this.profile.score==null||this.profile.score==='')m.push('分数');if(!this.profile.firstSubject)m.push('首选科目');if(this.profile.secondarySubjects.length!==2)m.push('再选两科');return m}},
 created(){this.init()},
 watch:{tab(){this.$nextTick(()=>{const pane=this.$el.closest('#main');if(pane)pane.scrollTop=0;else window.scrollTo(0,0)})}},
 methods:{
 settingsChanged(){this.stale=true;this.preview=null;this.pending=null},
 toggleSecondary(subject){const list=this.profile.secondarySubjects;if(list.includes(subject)){this.profile.secondarySubjects=list.filter(s=>s!==subject)}else if(list.length<2){list.push(subject)}else{this.error='再选科目已选满两科，请先取消一科再调整';return}this.error='';this.changed()},
 preferenceCount(dim){return ['must','prefer','exclude'].reduce((sum,mode)=>sum+(this.profile[mode][dim]||[]).length,0)},
 optionName(dim,value){const match=this.options(dim).find(o=>o.id===value);return match?match.name:value},
 togglePreference(value){const list=this.profile[this.editMode][this.editDim];if(!list.includes(value)){const conflict=this.editMode==='exclude'?['must','prefer'].some(m=>(this.profile[m][this.editDim]||[]).includes(value)):(this.profile.exclude[this.editDim]||[]).includes(value);if(conflict){this.error='该选择与现有条件冲突，请先取消另一处的选择';return}list.push(value)}else{this.$set(this.profile[this.editMode],this.editDim,list.filter(x=>x!==value))}this.error='';this.changed()},
 friendlyNotice(text){return String(text).replace(/REACH/g,'冲档').replace(/MATCH/g,'稳档').replace(/SAFE/g,'保档')},
 formatTime(value){if(!value)return '时间未记录';const d=new Date(value);return Number.isNaN(d.getTime())?String(value):d.toLocaleString('zh-CN',{timeZone:'Asia/Shanghai',year:'numeric',month:'2-digit',day:'2-digit',hour:'2-digit',minute:'2-digit',hour12:false})},
 
 async init(){try{
  await axios.post('/getusername');this.logged=true;
  const [cat,p,plans,f,h,policy]=await Promise.all([api('get','catalog'),api('get','profile'),api('get','plans'),api('get','favorites'),api('get','history'),axios.get('/data/volunteer-312-policy.json')]);
  this.catalog=cat;this.assignProfile(p);this.plans=plans;this.favorites=f;this.history=h;this.provinces=Object.keys(policy.data.firstExamYears).filter(x=>policy.data.firstExamYears[x]<=2025);
  const query=new URLSearchParams(location.search);if(query.get('admissionId'))await this.resolve(Number(query.get('admissionId')));else if(this.profile.demoData&&this.tab==='recommend'&&!this.missing.length)await this.generate();
 }catch(e){if(e.response&&e.response.status===401)this.logged=false;else this.fail(e)}finally{this.loading=false}},
 fail(e){this.error=e.response&&e.response.data&&e.response.data.msg||e.message||'操作失败，请重试'},
 async action(fn){if(this.busy)return;this.error='';this.notice='';this.busy=true;try{return await fn()}catch(e){this.fail(e)}finally{this.busy=false}},
 assignProfile(data){this.profile=data.profile;for(const mode of ['must','prefer','exclude'])for(const dim of Object.keys(this.dimLabels))if(!this.profile[mode][dim])this.$set(this.profile[mode],dim,[]);this.assessment=data.assessment||{}},
 changed(){this.dirty=true;this.stale=true;this.pending=null;this.preview=null},
 summary(dim){return Object.keys(this.modeLabels).map(m=>this.modeLabels[m]+':'+(this.profile[m][dim]||[]).length).join(' / ')},
 options(dim){if(dim==='major')return this.catalog.majors.map(m=>({id:String(m.id),name:m.name}));const vals=dim==='tags'?['985','211','双一流','本科','专科']:dim==='ownership'?['公办','民办','中外合作办学','内地与港澳台地区合作办学']:this.catalog[dim==='category'?'categories':dim==='city'?'cities':'provinces'];return vals.map(v=>({id:v,name:v}))},
 saveProfile(next){return this.action(async()=>{const p=clone(this.profile);if(p.rank==='')p.rank=null;if(p.score==='')p.score=null;const saved=await api('put','profile',p);this.profile.version=saved.version;this.dirty=false;this.notice='档案已保存，现在可以生成推荐';if(next==='recommend')this.tab='recommend';})},
 openInAgent(){if(!this.draft.length)return;sessionStorage.setItem("college-agent-current-draft",JSON.stringify(this.payload()));location.href="index.html?panel=assistant"},
 payload(){return Object.assign({},clone(this.settings),{profileVersion:this.profile.version,items:this.draft.map(c=>({id:c.id,locked:!!c.locked,manual:!!c.manual})),excluded:this.excluded.slice()})},
 generate(){return this.action(async()=>{this.preview=await api('post','preview',this.payload());this.riskFilter='';this.pending=this.preview})},
 accept(){if(!this.pending||this.pending.invalid.length)return;this.draft=clone(this.pending.items);this.settings=Object.assign({},this.settings,this.pending.settings||{});delete this.settings.items;delete this.settings.excluded;this.pending=null;this.preview=null;this.stale=false;this.tab='draft';this.notice='预览已应用，保存后写入数据库'},
 add(c){if(this.draft.some(i=>i.id===c.id)){this.error='已在当前草稿';return}if(this.draft.length>=100){this.error='最多100项';return}this.draft.push(Object.assign(clone(c),{manual:true,locked:false}));this.excluded=this.excluded.filter(id=>id!==c.id);this.notice='已加入草稿，请保存方案'},
 async refreshLists(){[this.plans,this.favorites,this.history]=await Promise.all([api('get','plans'),api('get','favorites'),api('get','history')])},
 favorite(type,id){return this.action(async()=>{const exists=this.favorites.some(f=>f.object_type===type&&Number(f.object_id)===Number(id));if(exists){this.notice='该对象已收藏';return}await api('post','favorites',{type,objectId:id});this.favorites=await api('get','favorites');this.stale=true;this.notice='已收藏'})},
 unfavorite(f){return this.action(async()=>{await api('delete','favorites',{type:f.object_type,objectId:f.object_id});this.favorites=await api('get','favorites');this.stale=true})},
 remove(i){const item=this.draft.splice(i,1)[0];this.undo.push({item,index:i});this.excluded.push(item.id)},
 restore(){const old=this.undo.pop();if(!old)return;this.excluded=this.excluded.filter(id=>id!==old.item.id);this.draft.splice(Math.min(old.index,this.draft.length),0,old.item)},
 move(i,delta){const target=i+delta;if(target<0||target>=this.draft.length)return;const c=this.draft.splice(i,1)[0];this.draft.splice(target,0,c)},
 drop(i){if(this.dragIndex==null)return;const c=this.draft.splice(this.dragIndex,1)[0];this.draft.splice(i,0,c);this.dragIndex=null},
 replace(c){return this.action(async()=>{this.pending=await api('post','preview',Object.assign(this.payload(),{replaceId:c.id}));this.notice='请确认单项替换预览，其他位置不变'})},
 async adoptPlan(id){const p=await api('get','plans/'+id);this.selected=p.id;this.planVersion=p.version;this.name=p.name;this.draft=clone(p.snapshot.items);this.excluded=p.excluded;const old=p.snapshot.settings||{};for(const k of ['k','strategy','risk','schoolCap','crossFill'])if(old[k]!=null)this.settings[k]=old[k];this.undo=[];this.preview=null;this.pending=null;this.stale=p.snapshot.profileVersion!==this.profile.version;return p},
 loadPlan(id){return this.action(async()=>{await this.adoptPlan(id);this.tab='draft';this.notice='已载入保存时的方案快照；档案偏好不会被覆盖'})},
 newPlan(){if(this.draft.length&&!confirm('放弃当前未保存的草稿？'))return;this.selected=null;this.planVersion=0;this.draft=[];this.excluded=[];this.undo=[];this.name='我的志愿方案';this.tab='draft'},
 save(asNew){return this.action(async()=>{if(this.dirty)throw Error('请先保存修改后的档案');if(this.stale)throw Error('档案或策略已变化，请先重新推荐并确认预览');const result=await api('post','plans',Object.assign(this.payload(),{id:asNew?null:this.selected,version:this.planVersion,name:this.name}));this.selected=result.id;this.planVersion=result.version;this.draft=result.snapshot.items;this.plans=await api('get','plans');this.notice='方案已保存，版本 '+result.version})},
 rename(p){const name=prompt('新的方案名称',p.name);if(!name)return;return this.action(async()=>{const old=await api('get','plans/'+p.id);await api('patch','plans/'+p.id,{name,version:old.version});this.plans=await api('get','plans');if(this.selected===p.id){this.name=name;this.planVersion=old.version+1}})},
 copyPlan(p){return this.action(async()=>{await api('post','plans/'+p.id+'/copy');this.plans=await api('get','plans');this.notice='副本已创建，原方案保持不变'})},
 deletePlan(p){if(!confirm('删除方案“'+p.name+'”？'))return;return this.action(async()=>{await api('delete','plans/'+p.id+'?version='+p.version);this.plans=await api('get','plans');if(this.selected===p.id){this.selected=null;this.planVersion=0}})},
 compare(){return this.action(async()=>{if(!this.compareA||!this.compareB||this.compareA===this.compareB)throw Error('请选择两套不同方案');this.comparison=await api('get','compare?a='+this.compareA+'&b='+this.compareB)})},
 deleteHistory(id){return this.action(async()=>{await api('delete','history?id='+id);this.history=await api('get','history');this.stale=true})},
 clearHistory(){if(!confirm('清空本人的全部查询足迹？'))return;return this.action(async()=>{await api('delete','history');this.history=[];this.stale=true})},
 historyLabel(text){let x;try{x=JSON.parse(text)}catch(e){return '结构化查询'}return Object.keys(x).map(k=>{let values=x[k];if(k==='major')values=values.map(id=>(this.catalog.majors.find(m=>String(m.id)===id)||{}).name||id);if(k==='school')values=values.map(id=>(this.catalog.schools.find(m=>String(m.id)===id)||{}).name||id);return (this.dimLabels[k]||k)+'：'+values.join('、')}).join('；')},
 showFavorite(f){return this.action(async()=>{this.$set(this.favoriteDetails,f.id,await api('get','favorites/'+f.id+'/details'))})},
 resolveFavorite(f){return this.action(async()=>{this.manualOptions=await api('get','resolve-relation?relationId='+f.object_id);if(!this.manualOptions.length){this.notice='当前档案没有适用的2025记录';return}this.manualSelection=this.manualOptions[0].id})},
 async resolve(id){this.manualOptions=await api('get','resolve?admissionId='+id);if(!this.manualOptions.length){this.notice='当前档案下没有匹配的2025记录，可仅收藏院校或专业';return}this.manualSelection=this.manualOptions[0].id},
 confirmManual(){return this.action(async()=>{const c=this.manualOptions.find(x=>x.id===Number(this.manualSelection));if(!c)return;if(this.manualPlan)await this.adoptPlan(this.manualPlan);this.add(c);this.manualOptions=[];this.tab='draft';this.notice='已按当前档案加入2025记录，请确认后保存'})}
 }});
})();
