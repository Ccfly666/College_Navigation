const fs=require('fs'),path=require('path'),vm=require('vm'),assert=require('assert/strict');
const base=path.resolve(__dirname,'../../main/resources/static/CN_Web');
const Vue=require(path.join(base,'JS/vue.js'));
global.document={createElement(){return{set innerHTML(text){this.textContent=text.replace(/&amp;/g,'&').replace(/&lt;/g,'<').replace(/&gt;/g,'>').replace(/&quot;/g,'"')},textContent:''}}};
let warnings=[];Vue.config.warnHandler=message=>warnings.push(message);
const html=fs.readFileSync(path.join(base,'HTML/index.html'),'utf8');
const main=html.split('<body>')[1].split(/<script\b/)[0].replace(/<\/body>|<\/html>/g,'');
const view=vm.runInNewContext(fs.readFileSync(path.join(base,'JS/smart-volunteer-view.js'),'utf8')+'\nSMART_VOLUNTEER_TEMPLATE',{});
const agent=vm.runInNewContext(fs.readFileSync(path.join(base,'JS/volunteer-agent-view.js'),'utf8')+'\nVOLUNTEER_AGENT_VIEW',{});
let summary;vm.runInNewContext(fs.readFileSync(path.join(base,'JS/smart-profile-summary.js'),'utf8'),{Vue:{component(n,c){summary=c}}});
for(const [name,template] of [['main',main],['smart',view],['profile',summary.template],['agent',agent]]){
 warnings=[];const compiled=Vue.compile(template);assert.equal(typeof compiled.render,'function');assert.equal(warnings.length,0,name+': '+warnings.map(w=>w.slice(-1400)).join('\n'));
}
assert.ok(!view.includes('2025 年真实历史样本 · 偏好匹配不代表录取概率'));
assert.match(html,/v-if="identify==='管理员'" class="link admin-assessment-test"/);
assert.match(html,/aria-hidden="true" title="重点功能">★/);
const ui=fs.readFileSync(path.join(base,'JS/platform-v2.js'),'utf8');assert.ok(ui.indexOf("maj:['TrendingUp'")<ui.indexOf("vol:['Compass'"));
assert.match(agent, /<h1>AI 升学助手<\/h1>[\s\S]*历史会话[\s\S]*class="mini va-welcome-bot"[\s\S]*你好，想了解哪所大学？[\s\S]*<textarea[\s\S]*大家都在问[\s\S]*志愿方案生成/);
assert.doesNotMatch(agent, /class="va-sessions"|class="va-prompts"/);
assert.match(agent, /confirmMemory\(message\)/);assert.match(agent,/beginSave\(message,false\)/);
assert.match(ui, /ai:\['Sparkles','AI 助手'\]/);
let agentComponent;
vm.runInNewContext(fs.readFileSync(path.join(base,'JS/volunteer-agent.js'),'utf8'),{VOLUNTEER_AGENT_VIEW:agent,Vue:{component(n,c){agentComponent=c}}});
let prevented=false;
agentComponent.methods.guardEnter({isComposing:true,preventDefault(){prevented=true}});
assert.equal(prevented,true);
assert.equal(agentComponent.data().prompts.length,5);
assert.equal(agentComponent.data().starters.length,3);
const smartCss=fs.readFileSync(path.join(base,'CSS/smart-volunteer.css'),'utf8');
function contrastOnWhite(hex) {
 const channels=hex.match(/\w\w/g).map(c=>parseInt(c,16)/255).map(c=>c<=.04045?c/12.92:((c+.055)/1.055)**2.4);
 return 1.05/(.2126*channels[0]+.7152*channels[1]+.0722*channels[2]+.05);
}
for(const token of ['ink','muted','blue','reach','match','safe']) {
 const color=smartCss.match(new RegExp('--sv-'+token+':#([\\da-f]{6})','i'));
 assert.ok(color&&contrastOnWhite(color[1])>=4.5,token+' contrast on white');
}
console.log('PASS: Vue templates compile; legacy assistant shell, IME input, Agent actions and Smart Volunteer contrast are preserved');

