const VOLUNTEER_AGENT_VIEW = `<section class="va-shell">
 <header class="heading va-heading">
  <h1>AI 升学助手</h1><span class="label">{{!username?'登录后可咨询':loading?'正在连接云端…':configured?'云端咨询已就绪':'云端咨询暂不可用'}}</span>
 </header>
 <div class="aiLayout va-workspace">
  <section class="card chat va-main" aria-label="升学咨询">
   <div class="between va-chat-tools">
    <button type="button" class="secondary" @click="newSession" :disabled="!username||busy||loading||creating"><ico n="SquarePen"></ico>新会话</button>
    <button type="button" @click="historyOpen=true" :disabled="!username||busy||loading"><ico n="History"></ico>历史会话</button>
   </div>
   <div class="thread va-thread" ref="conversation" role="log" aria-label="AI 志愿对话">
    <section v-if="!messages.length&&!pending&&!opening" class="empty va-welcome" aria-label="欢迎使用 AI 助手">
     <div class="mini va-welcome-bot" aria-hidden="true" v-html="botArt"></div>
     <h2>你好，想了解哪所大学？</h2>
     <p>也可以聊聊专业选择、兴趣测评或填报思路。</p>
     <div class="row wraprow center va-welcome-prompts">
      <button v-for="(item,i) in starters" :key="item.label" class="chip" type="button" @click="suggest(item.prompt)" :disabled="!configured"><ico :n="item.icon"></ico>{{item.label}}</button>
     </div>
     <a v-if="!username" class="link va-login-link" href="Login.html">登录后开始 <ico n="ArrowRight"></ico></a>
    </section>
    <p v-if="opening" class="va-progress-note">正在读取历史会话…</p>
    <article v-for="message in messages" :key="message.id" :class="['va-message',message.role]">
     <div class="va-bubble"><small>{{message.role==='user'?'我':'AI 助手'}}</small>{{message.content}}</div>
     <template v-if="message.artifacts">
      <details v-if="(message.artifacts.trace||[]).length" class="va-traces"><summary><ico n="ListChecks"></ico>已执行 {{message.artifacts.trace.length}} 项操作</summary><div v-for="t in message.artifacts.trace" :key="t.id"><ico :n="t.status==='done'?'CircleCheck':'CircleAlert'"></ico>{{t.label}} <small>{{t.status==='done'?'完成':'未完成'}} · {{t.elapsedMs}}ms</small></div></details>
      <section class="va-result" v-if="message.artifacts.sources&&message.artifacts.sources.length">
       <h3><ico n="BookOpen"></ico>来源与条款</h3>
       <details class="va-source" v-for="s in message.artifacts.sources" :key="s.id"><summary><span>{{s.number}}</span>{{s.title}} · {{s.section}}<ico n="ChevronDown"></ico></summary><p>{{s.content}}</p><a v-if="safeLink(s.sourceUrl)" :href="safeLink(s.sourceUrl)" target="_blank" rel="noopener">打开{{s.sourceType}}原文 <ico n="ArrowUpRight"></ico></a></details>
      </section>
      <section class="va-result" v-if="message.artifacts.preview">
       <div class="va-result-title"><h3><ico n="ClipboardList"></ico>志愿方案预览</h3><span>{{message.artifacts.preview.items.length}} 项</span></div>
       <div class="va-risk-grid"><div v-for="r in ['REACH','MATCH','SAFE']" :class="r"><span>{{risk[r]}}</span><b>{{message.artifacts.preview.actual[r]||0}}</b><small>目标 {{message.artifacts.preview.requested[r]||0}}</small><small v-if="message.artifacts.preview.missing[r]">缺 {{message.artifacts.preview.missing[r]}}</small></div></div>
       <p v-if="message.artifacts.preview.invalid.length" class="va-error">有 {{message.artifacts.preview.invalid.length}} 项需要先处理资格或锁定状态。</p>
       <details class="va-table-disclosure"><summary>查看完整方案 <ico n="ChevronDown"></ico></summary><div class="va-table-wrap"><table><thead><tr><th>顺序</th><th>学校与专业</th><th>档位</th><th>最低分</th><th>位次</th></tr></thead><tbody><tr v-for="(item,i) in message.artifacts.preview.items" :key="item.id"><td>{{i+1}} <ico v-if="item.locked" n="LockKeyhole"></ico></td><td><b>{{item.school}}</b><br><small>{{item.major}}</small><br><small>{{item.reasons.join('；')}}</small></td><td>{{risk[item.risk]}}</td><td>{{item.minScore}}</td><td>{{item.minRank||'未收录'}}</td></tr></tbody></table></div></details>
       <div v-if="message.saved_plan_id" class="va-result-actions"><span><ico n="CircleCheck"></ico> 已保存</span><a class="secondary" href="index.html?panel=smart_volunteer&tab=plans">打开我的方案</a></div>
       <div v-else-if="message.preview_id" class="va-result-actions"><button class="primary" @click="beginSave(message,false)">确认保存为新方案 <ico n="ArrowRight"></ico></button><button v-if="message.artifacts.preview.existingPlanId" class="secondary" @click="beginSave(message,true)">更新原方案</button></div>
      </section>
      <section class="va-result" v-if="message.artifacts.admissions&&message.artifacts.admissions.length">
       <h3><ico n="Search"></ico>2025 年录取记录</h3><div class="va-table-wrap"><table><thead><tr><th>高校</th><th>招生专业</th><th>生源</th><th>最低分</th><th>位次</th></tr></thead><tbody><tr v-for="r in message.artifacts.admissions" :key="r.id"><td>{{r.school_name}}</td><td><a v-if="safeLink(r.source_url)" :href="safeLink(r.source_url)" target="_blank" rel="noopener">{{r.admission_name}}</a><span v-else>{{r.admission_name}}</span></td><td>{{r.candidate_province}} · {{r.admission_track==='PHYSICS'?'物理':'历史'}}</td><td>{{r.min_score}}</td><td>{{r.min_rank||'未收录'}}</td></tr></tbody></table></div>
      </section>
      <section class="va-result" v-if="message.artifacts.comparison">
       <h3><ico n="Columns2"></ico>院校专业对比</h3><div class="va-table-wrap"><table><thead><tr><th>高校</th><th>招生专业</th><th>最低分</th><th>最低位次</th></tr></thead><tbody v-for="school in message.artifacts.comparison" :key="school.school"><tr v-if="!school.records.length"><td>{{school.school}}</td><td colspan="3">无符合条件的录取记录</td></tr><tr v-for="r in school.records" :key="r.id"><td>{{r.school_name}}</td><td><a v-if="safeLink(r.source_url)" :href="safeLink(r.source_url)" target="_blank" rel="noopener">{{r.admission_name}}</a><span v-else>{{r.admission_name}}</span></td><td>{{r.min_score}}</td><td>{{r.min_rank||'未收录'}}</td></tr></tbody></table></div>
      </section>
      <section class="va-result" v-if="message.artifacts.diagnosis">
       <h3><ico n="ClipboardCheck"></ico>{{message.artifacts.diagnosis.type==='planComparison'?'志愿方案对比':'志愿表检查'}}</h3>
       <p v-if="message.artifacts.diagnosis.type==='planComparison'">{{message.artifacts.diagnosis.left}} / {{message.artifacts.diagnosis.right}} · 共同 {{message.artifacts.diagnosis.common}} 项 · 各自独有 {{message.artifacts.diagnosis.onlyLeft}} / {{message.artifacts.diagnosis.onlyRight}} 项</p>
       <template v-else><p>共 {{message.artifacts.diagnosis.total}} 项 · 资格待处理 {{message.artifacts.diagnosis.invalid.length}} 项</p><div class="va-risk-grid"><div v-for="r in ['REACH','MATCH','SAFE']" :class="r"><span>{{risk[r]}}</span><b>{{message.artifacts.diagnosis.actual[r]||0}}</b><small>缺 {{message.artifacts.diagnosis.missing[r]||0}} 项</small></div></div></template>
      </section>
      <section v-if="message.artifacts.memory" class="va-result va-memory-preview">
       <h3><ico n="Bookmark"></ico>长期偏好变更</h3><p>{{modes[message.artifacts.memory.mode]}} · {{labels[message.artifacts.memory.dimension]}} {{message.artifacts.memory.labels.join('、')}}</p>
       <button class="secondary" :disabled="!!saving||message.memoryConfirmed" @click="confirmMemory(message)">{{message.memoryConfirmed?'已确认':'确认变更长期偏好'}}</button>
      </section>
     </template>
    </article>
    <template v-if="pending">
     <article class="va-message user"><div class="va-bubble"><small>我</small>{{pending.question}}</div></article>
     <article class="va-message assistant">
      <div class="va-progress" v-if="pending.trace.length"><div v-for="t in pending.trace" :key="t.id"><ico :n="t.status==='running'?'LoaderCircle':t.status==='done'?'CircleCheck':'CircleAlert'" :class="{spin:t.status==='running'}"></ico>{{t.label}}</div></div>
      <div v-if="pending.content" class="va-bubble"><small>AI 助手</small>{{pending.content}}</div><p v-else-if="busy" class="va-progress-note">正在处理你的问题…</p>
     </article>
    </template>
   </div>
   <div v-if="error" class="va-error" role="alert"><ico n="CircleAlert"></ico>{{error}} <button @click="error=''" aria-label="关闭错误提示"><ico n="X"></ico></button></div>
   <form class="composer va-composer" @submit.prevent="ask">
    <span v-if="draft" class="va-attachment"><ico n="ClipboardList"></ico>已附上当前志愿表 <button type="button" @click="draft=null" aria-label="移除附件"><ico n="X"></ico></button></span>
    <textarea ref="question" v-model="question" placeholder="输入你的升学问题，Enter 发送" aria-label="输入你的志愿问题" maxlength="2000" :disabled="!configured" @keydown.enter="guardEnter"></textarea>
    <div class="between"><small v-if="configured">云端咨询 · 2025 年历史资料</small><small v-else>{{username?'等待云端连接':'登录后开始对话'}}</small>
    <button v-if="busy" class="secondary" type="button" @click="stop()" aria-label="停止生成" title="停止生成"><ico n="Square"></ico></button><button v-else class="primary" type="submit" :disabled="!configured||opening||creating||!question.trim()" aria-label="发送" title="发送"><ico n="ArrowUp"></ico></button></div>
   </form>
  </section>
  <div class="va-aside" role="complementary" aria-label="常见问题与志愿工具">
   <section class="card va-faq">
    <h2><ico n="Flame"></ico>大家都在问</h2>
    <button v-for="(sample,i) in prompts" :key="sample" class="ask" type="button" @click="suggest(sample)" :disabled="!configured"><em>{{i+1}}</em>{{sample}}</button>
   </section>
   <section class="agent va-plan-entry">
    <ico n="Sparkles"></ico><h3>志愿方案生成</h3><p>结合成绩、选科和兴趣，对照院校历年录取数据。</p>
    <button class="link" type="button" @click="suggest('请根据我的考生档案生成一份冲稳保志愿方案。')" :disabled="!configured">开始规划 <ico n="ArrowRight"></ico></button>
   </section>
  </div>
 </div>
 <div v-if="historyOpen" class="va-overlay" @click.self="historyOpen=false"><section class="va-modal card" role="dialog" aria-modal="true" aria-label="历史会话">
  <header><h2><ico n="History"></ico>历史会话</h2><button @click="historyOpen=false" aria-label="关闭"><ico n="X"></ico></button></header>
  <div class="va-session-actions"><button class="secondary" type="button" @click="showMemories"><ico n="Bookmark"></ico>长期偏好</button></div>
  <p v-if="!sessions.length">还没有历史会话。</p>
  <div class="va-session-list">
   <div class="va-session" v-for="session in sessions" :key="session.id" :class="{selected:session.id===current}">
    <button @click="historyOpen=false;open(session.id)" :disabled="busy||creating"><span>{{session.title}}</span><small v-if="session.demo">演示</small></button>
    <button class="va-remove" :aria-label="'删除会话 '+session.title" title="删除会话" @click="remove(session)" :disabled="busy||creating"><ico n="Trash2"></ico></button>
   </div>
  </div>
 </section></div>
 <div v-if="memories!==null" class="va-overlay" @click.self="memories=null"><section class="va-modal card" role="dialog" aria-modal="true" aria-label="长期偏好"><header><h2><ico n="Bookmark"></ico>长期偏好</h2><button @click="memories=null" aria-label="关闭"><ico n="X"></ico></button></header><p>你确认保存的对话偏好可用于后续推荐。</p><p v-if="!memories.length">还没有保存的对话偏好。</p><div v-for="m in memories" :key="m.id" class="va-memory-row"><span>{{labels[m.dimension]}} · {{modes[m.mode]}} · {{m.labels.join('、')}} <small v-if="m.demo">演示</small></span><button @click="forget(m)" aria-label="删除长期偏好"><ico n="Trash2"></ico></button></div></section></div>
 <div v-if="confirmation" class="va-overlay" @click.self="confirmation=null"><form class="va-modal card" role="dialog" aria-modal="true" aria-label="确认保存方案" @submit.prevent="confirmPlan"><header><h2>{{confirmation.overwrite?'确认更新原方案':'确认保存新方案'}}</h2><button type="button" @click="confirmation=null" aria-label="关闭"><ico n="X"></ico></button></header><p v-if="confirmation.overwrite">确认后，当前预览会更新所选方案。系统会校验方案是否发生并发修改。</p><label v-else>方案名称<input v-model="confirmation.name" maxlength="100" required></label><div class="va-result-actions"><button class="secondary" type="button" :disabled="!!saving" @click="confirmation=null">返回</button><button class="primary" :disabled="!!saving">{{saving?'正在保存…':'确认保存'}}</button></div></form></div>
</section>`;

