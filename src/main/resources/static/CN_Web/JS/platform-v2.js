const D={years:[],people:[],schools:[],geo25:[],coverage:[],ratio:[],new:[],old:[],other:[],cut25:{},combos:[],provinceMap:{},intro:[],news:{items:[]},enrollmentSchools:0,current:0}
const panelNames={home:'home',data:'data',vol:'major_select',smart:'smart_volunteer',maj:'major_trend',quiz:'assessment',ai:'assistant',team:'team_plan',resources:'resource',news:'news'}
const PlatformUI={
 mixins:[charts],
 data(){return {
 D,art,colors,abilityDescriptions,uiLoaded:false,uiError:'',pop:'',article:null,detail:null,
 nav:{home:['House','首页'],data:['ChartNoAxesCombined','高考数据'],maj:['TrendingUp','专业趋势'],vol:['Compass','志愿导航'],smart:['ListChecks','智能志愿'],quiz:['ClipboardCheck','志愿测评'],ai:['Sparkles','AI 助手'],team:['Users','团队职业规划'],resources:['LibraryBig','资源专区']},
 tiles:[['vol','志愿导航','按分数查院校','compass'],['data','高考数据','看懂历年变化','chart'],['quiz','个性化志愿测评','从职业兴趣，发现适合你的专业','campus'],['maj','专业趋势','了解就业方向','books'],['team','团队职业规划','咨询规划顾问','summit'],['ai','AI 助手','随时解答升学疑问','bot']],
 levels:[['全部','全部'],['985','985'],['211','211'],['11','双一流'],['公办本科','公办本科'],['民办本科','民办本科'],['专科','高职专科']],
 quickProv:'贵州',dt:0,span:12,region:'',lineProv:'贵州',lineYear:'2025',comboYear:'2025 年',mt:0,
 majors:['计算机','医学','金融','师范','法学','军事'],
 salaryRows:[],skillValues:[],trendRequest:0,
 cat:'全部',edition:'2025 年',
 categories:['理学','工学','医学','历史学','经济学','教育学','哲学','法学','文学','农学','管理学','艺术学','志愿填报'],
 hot:['物化生可以报哪些院校？','计算机类专业主要学什么？','怎么理解兴趣测评结果？','最低位次和分数怎么看？','怎么比较两所大学？'],
 statSources:[['全国 · 教育部','https://www.moe.gov.cn/jyb_xwfb/xw_zt/moe_357/2025/2025_zt10/mtbd/202506/t20250610_1193607.html'],['各地 · 2025 年公开汇总','https://www.eol.cn/kaoshi/gaokao/gkzx/202606/t20260607_2742310.shtml']],
 heat:[['福建','厦门大学','集美大学','福州大学'],['四川','四川大学','电子科技大学','西南交通大学'],['湖北','武汉大学','华中科技大学','武汉理工大学'],['广东','中山大学','华南理工大学','深圳大学'],['北京','清华大学','北京大学','北京邮电大学'],['湖南','中南大学','湖南大学','南华大学'],['江苏','南京大学','苏州大学','扬州大学'],['重庆','西南大学','重庆大学','重庆工商大学'],['山东','山东大学','青岛大学','中国海洋大学'],['浙江','浙江大学','杭州电子科技大学','浙江工业大学']],
 year:new Date().getFullYear()+(new Date()>new Date(new Date().getFullYear(),5,7,23,59,59)?1:0)
 }},
 computed:{
 page(){if(this.activePanel==='assessment')return this.assessmentView==='result'?'report':this.assessmentView==='questions'?'question':'quiz';if(this.activePanel==='team_plan'&&this.teamChatOpen)return 'talk';return Object.keys(panelNames).find(k=>panelNames[k]===this.activePanel)||'home'},
 current(){return ['question','report'].includes(this.page)?'quiz':this.page==='talk'?'team':this.page},
 days(){return String(Math.max(0,Math.round((new Date(this.year,5,7)-new Date(new Date().getFullYear(),new Date().getMonth(),new Date().getDate()))/86400000))).padStart(3,'0')},
 provinces(){return D.people.map(p=>p.name)},
 news2025(){return D.news.items},
 headlines(){return this.edition==='2025 年'?D.news.items:this.newsItems},
 newsCats(){return ['全部',...new Set(this.headlines.map(n=>n.category))]},
 mi(){return this.now_job_ten},
 sexRate(){return [66,44,43,9,37,78][this.mi]},
 paras(){const text=D.intro[this.mi]||'';return text.match(/[^。]+。?/g)||[]},
 abilities(){const names='逻辑思维 学习能力 数学能力 外语能力 专注力 分析能力 创新精神 实践能力 团队协作 组织能力 沟通能力 人文关怀 责任感 心理素质 身体素质'.split(' ');return this.skillValues.map((value,i)=>({name:names[i],value})).sort((a,b)=>b.value-a.value).slice(0,6)},
 jobs(){return this.salaryRows.map(r=>({name:r.job,value:r.salary}))},
 resultDimensions(){return ['实践型','研究型','艺术型','社会型','企业型','常规型'].map((name,i)=>({name,value:Number((this.question_result_content.typerate||[])[i]||0)/5}))},
 resultCode(){return (this.question_result_content.type||'').match(/[RIASEC]/)?.[0]||''},
 resultTitle(){return {R:'动手创造者',I:'好奇的探索者',A:'创意表达者',S:'温暖的引导者',E:'行动发起者',C:'细心的规划者'}[this.resultCode]||''},
 resultTraits(){return {R:['动手','务实','专注'],I:['逻辑推理','独立思考','求知欲'],A:['想象力','审美','表达'],S:['共情','协作','沟通'],E:['行动力','决策','组织'],C:['细致','条理','可靠']}[this.resultCode]||[]},
 resultBehavior(){return this.assessmentDemo?'以下专业方向为展示用建议，可以结合课程、选科要求与个人经历进一步了解。':'结合本次兴趣和学业倾向，尝试课程、项目或实践活动，再判断自己偏好的专业方向。'},
 suggestedMajorLinks(){const idx={R:[0,5],I:[0,1],A:[3,4],S:[3,1],E:[2,4],C:[2,0]};return idx[this.resultCode]||[]},
 resultDimensionsStyle(){return {}}
 },
 created(){this.loadUI();},
 mounted(){
 const requested=new URLSearchParams(location.search).get('panel');
 if(requested&&Object.values(panelNames).includes(requested))this.openPanel(requested);
 },
 watch:{
 activePanel(value){this.pop='';this.detail=null;if(value==='major_trend')this.loadTrendData()},
 teamChatOpen(){this.scrollTeam()},
 chathistory_data(){this.scrollTeam()}
 },
 methods:{
 favoriteManual(type,id){if(!this.username){cocoMessage.error('请先登录',1800);return}return axios.get('/api/smart/favorites').then(r=>{const exists=r.data.data.some(f=>f.object_type===type&&Number(f.object_id)===Number(id));return axios({method:exists?'delete':'post',url:'/api/smart/favorites',data:{type,objectId:Number(id)}}).then(()=>cocoMessage.success(exists?'已取消收藏':'已收藏，可在个人主页查看',1800))}).catch(e=>cocoMessage.error(e.response&&e.response.data&&e.response.data.msg||'收藏失败',1800))},
 addManualPlan(r){if(r.data_origin!=='verified_312'){cocoMessage.error('历史记录没有可确认的2025对应关系，可先收藏院校或专业',2200);return}location.href='index.html?panel=smart_volunteer&admissionId='+r.admission_id},
 recordVolunteerIntent(){if(!this.username)return;const objects={};if(this.school_province&&this.school_province!=='全部')objects.province=[this.school_province];const tag={'11':'双一流','985':'985','211':'211','本科':'本科','专科':'专科'}[this.school_level];if(tag)objects.tags=[tag];if(!Object.keys(objects).length)return;return axios.post('/api/smart/history',{requestKey:'query_'+Date.now()+'_'+Math.random().toString(36).slice(2),objects}).catch(e=>console.warn('查询足迹未保存',e.response&&e.response.status))},

 loadUI(){this.uiError='';return axios.get('/data/ui-2025.json').then(r=>{Object.keys(r.data).forEach(k=>this.$set(D,k,r.data[k]));this.uiLoaded=true}).catch(()=>{this.uiError='页面资料加载失败，请重试'})},
 go(page){if(page==='question'){this.openPanel('assessment');this.assessmentView='questions'}else if(page==='quiz'){this.openPanel('assessment');this.assessmentView='list'}else if(page==='talk'){this.openPanel('team_plan');this.openTeamChat()}else this.openPanel(panelNames[page]||'home')},
 visit(page){location.href=page},
 logout(){CollegeAuth.logout()},
 close(){this.article=null;this.pop=''},
 openTool(i){if(i===0)this.visit('recharge.html');else if(i===1)this.visit('shopcar.html');else this.notificationsOpen=!this.notificationsOpen},
 showLine(){this.dt=2;this.lineProv=this.quickProv;this.lineYear='2025';this.go('data')},
 resetVolunteerForm(){this.student_province='贵州';this.majorYear=2025;this.select_score=600;this.main_subject='物理';this.second_subject=['化学','生物'];this.school_province='全部';this.school_level='全部';this.resetVolunteerResults();this.volunteerAutoDone=false;this.volunteerAutoPending=true;if(this.autoVolunteerQuery)this.$nextTick(()=>this.autoVolunteerQuery())},
 rank(r){const n=r.min_rank||(r.admission_track==='PHYSICS'?r.since_minrank:r.literature_minrank);return n>0?Number(n).toLocaleString('zh-CN'):'—'},
 schoolTags(r){return [r.is_985||r.school_level===985?'985':'',r.is_211||r.school_level===211?'211':'',r.is_double_first_class||r.school_level===11?'双一流':'',r.education_level||''].filter(Boolean)},
 difference(r){const n=Number(r.min_score)-this.majorQuery.score;return [n>2?'red':n< -2?'green':'neutral',n>2?'TrendingUp':n< -2?'TrendingDown':'Minus',n>0?'高 '+n+' 分':n<0?'低 '+(-n)+' 分':'同分']},
 majorImg(i){return '../img/'+['jsj','yx','jr','sf','fx','js'][i]+'.png'},
 selectMajor(i){this.now_job_ten=i;this.get_comment(this.majors[i],i);this.loadTrendData()},
 selectTrendTab(i){this.mt=i;if(i===3)this.init_model()},
 loadTrendData(){
 const id=++this.trendRequest,name=this.majors[this.now_job_ten];this.skillValues=[];this.salaryRows=[];
 axios.post('/getmajor_ability',{name}).then(r=>{if(id===this.trendRequest)this.skillValues=(r.data[0]||{}).value||[]}).catch(()=>cocoMessage.error('能力资料加载失败，请重试',1800));
 axios.post('/gethot_job_salary',{name}).then(r=>{if(id===this.trendRequest)this.salaryRows=r.data||[]}).catch(()=>cocoMessage.error('岗位资料加载失败，请重试',1800));
 },
 clearAI(){if(this.flag===0)return;this.aihistory_data=[]},
 sendAI(e){if(!e.isComposing&&e.keyCode!==229)this.submit()},
 consultTeacher(person){this.openTeamChat();if(this.username)this.chooseChatUser(person)},
 scrollTeam(){this.$nextTick(()=>{const box=this.$refs.teamBox;if(box)box.scrollTop=box.scrollHeight})}
 }
}