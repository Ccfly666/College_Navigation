
(function () {
  const prefix = '/api/agent';
  const read = (path, options) => fetch(prefix + path, options).then(async response => {
    const body = await response.json();
    if (!response.ok || body.code !== 1) throw Error(body.msg || '请求未完成');
    return body.data;
  });
  const write = (path, data) => read(path, {method:'POST', headers:{'Content-Type':'application/json'}, body:JSON.stringify(data)});
  const parseEvent = block => {
    const data = block.split(/\r?\n/).filter(line => line.startsWith('data:')).map(line => line.slice(5).trim()).join('\n');
    const kind = (block.match(/^event:(.+)$/m) || [,'message'])[1].trim();
    return data ? {kind, data:JSON.parse(data)} : null;
  };
  const id = () => {
    if (globalThis.crypto && crypto.randomUUID) return crypto.randomUUID();
    return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, c => (c==='x'?Math.random()*16|0:(Math.random()*4|0)+8).toString(16));
  };
  Vue.component('volunteer-agent', {
    props:['username','botArt'],
    template:VOLUNTEER_AGENT_VIEW,
    data() {
      return {
        sessions:[], current:'', messages:[], pending:null, question:'', busy:false, loading:false, opening:false, creating:false, error:'',
        configured:false, model:'', documents:0, memories:null, historyOpen:false, saving:null, confirmation:null, draft:null,
        aborter:null, requestId:'', ownerVersion:0,
        prompts:['物化生可以报哪些院校？','计算机类专业主要学什么？','怎么理解兴趣测评结果？','最低位次和分数怎么看？','怎么比较两所大学？'],
        starters:[
          {label:'院校查询',icon:'School',prompt:'按我的省份和选科查询 2025 年的院校录取记录。'},
          {label:'专业推荐',icon:'BookOpen',prompt:'根据我的考生档案和专业偏好推荐适合的方向。'},
          {label:'解读测评',icon:'ChartPie',prompt:'请结合我的职业兴趣测评，帮我分析适合探索的专业。'}
        ],
        risk:{REACH:'冲',MATCH:'稳',SAFE:'保',RESERVE:'备选',OUTSIDE:'档外'},
        labels:{province:'地区',city:'城市',major:'专业',category:'大类',tags:'院校层次',ownership:'办学性质'},
        modes:{prefer:'优先',must:'必须',exclude:'排除',forget:'忘掉'},
      };
    },
    watch:{username:{immediate:true,handler(){this.initialize();}}},
    beforeDestroy(){this.stop(false);this.ownerVersion++;},
    methods:{
      guardEnter(event) {
        if(event.isComposing || event.keyCode===229){event.preventDefault();return;}
        if(event.shiftKey || event.ctrlKey || event.altKey || event.metaKey)return;
        event.preventDefault();
        this.ask();
      },
      suggest(text) {
        this.question=text;
        this.$nextTick(()=>{if(this.$refs.question)this.$refs.question.focus();});
      },
      async initialize() {
        const version=++this.ownerVersion;
        this.stop(false);
        this.sessions=[];this.messages=[];this.current='';this.configured=false;this.error='';this.memories=null;this.historyOpen=false;
        this.pending=null;this.opening=false;this.creating=false;this.draft=null;this.question='';this.loading=false;
        if(!this.username)return;
        this.loading=true;
        try {
          const [status,sessions]=await Promise.all([read('/status'),read('/sessions')]);
          if(version!==this.ownerVersion)return;
          this.configured=status.configured;this.model=status.model;this.documents=status.knowledge.documents;
          this.sessions=sessions;
          let draft=null;
          try {
            const raw=sessionStorage.getItem('college-agent-current-draft');
            sessionStorage.removeItem('college-agent-current-draft');
            if(raw) draft=JSON.parse(raw);
          } catch(_) {}
          const existing=new URLSearchParams(location.search).get('plan');
          if (draft || /^\d{1,15}$/.test(existing||'')) {
            await this.newSession();
            if(draft){this.draft=draft;this.question='请检查我当前的志愿表，说明选科、冲稳保缺额和集中度。';}
            else this.question='请检查我的志愿方案 ID '+existing+'，说明选科、冲稳保缺额和集中度。';
          }
        } catch(e) {
          if(version===this.ownerVersion)this.error=e.message;
        } finally {
          if(version===this.ownerVersion)this.loading=false;
        }
      },
      async open(session) {
        if(this.busy || this.creating || session===this.current)return;
        this.error='';this.memories=null;
        this.current=session;this.messages=[];this.pending=null;this.draft=null;this.question='';this.opening=true;
        try {
          const messages=await read('/sessions/'+session+'/messages');
          if(this.current===session){this.messages=messages;this.scroll();}
        }catch(e){if(this.current===session){this.current='';this.opening=false;this.error=e.message;}}
        finally{if(this.current===session)this.opening=false;}
      },
      async newSession() {
        if(this.busy||this.creating)return;
        const version=this.ownerVersion;
        this.error='';this.creating=true;
        try {
          const session=await write('/sessions',{});
          if(version!==this.ownerVersion)return;
          this.sessions=[session,...this.sessions];this.current=session.id;this.messages=[];this.pending=null;this.opening=false;this.memories=null;this.draft=null;this.question='';
        }catch(e){if(version===this.ownerVersion)this.error=e.message;}
        finally{if(version===this.ownerVersion)this.creating=false;}
      },
      async remove(session) {
        if(this.busy || !window.confirm('删除会话「'+session.title+'」？'))return;
        try {
          await read('/sessions/'+session.id,{method:'DELETE'});
          this.sessions=this.sessions.filter(item=>item.id!==session.id);
          if(this.current===session.id){this.current='';this.messages=[];this.pending=null;this.opening=false;this.draft=null;this.question='';}
        }catch(e){this.error=e.message;}
      },
      async ask() {
        const content=this.question.trim();
        if(!content||this.busy||this.creating||this.opening||!this.configured)return;
        if(!this.current)await this.newSession();
        if(!this.current||this.busy)return;
        const session=this.current,request=id(),activeDraft=this.draft,controller=new AbortController();
        this.aborter=controller;this.requestId=request;this.busy=true;this.error='';
        this.question='';this.draft=null;
        this.pending={question:content,content:'',trace:[]};
        this.scroll();
        try {
          const response=await fetch(prefix+'/sessions/'+session+'/ask',{
            method:'POST',headers:{'Content-Type':'application/json','Accept':'text/event-stream'},
            body:JSON.stringify({content,requestId:request,draft:activeDraft}),signal:controller.signal
          });
          if(!response.ok) {
            const payload=await response.json();
            throw Error(payload.msg||'咨询暂时无法开始');
          }
          const reader=response.body.getReader(),decoder=new TextDecoder();
          let buffer='',complete=false;
          const handle=event=>{
            if(!event||this.requestId!==request)return;
            const value=event.data;
            if(event.kind==='delta')this.pending.content+=value.text;
            if(event.kind==='tool') {
              const at=this.pending.trace.findIndex(t=>t.id===value.id);
              if(at<0)this.pending.trace.push(value);else this.$set(this.pending.trace,at,value);
            }
            if(event.kind==='error')throw Error(value.message||'本次咨询失败');
            if(event.kind==='done') {
              this.messages=value.messages;
              this.pending=null;
              complete=true;
            }
            this.scroll();
          };
          try {
            while(!complete) {
              const packet=await reader.read();
              if(packet.done)break;
              buffer+=decoder.decode(packet.value,{stream:true});
              let boundary;
              while(!complete&&(boundary=/\r?\n\r?\n/.exec(buffer))) {
                handle(parseEvent(buffer.slice(0,boundary.index)));
                buffer=buffer.slice(boundary.index+boundary[0].length);
              }
            }
          } finally {reader.releaseLock();}
          if(!complete)throw Error('回答未完整结束，可再次发送');
          const sessions=await read('/sessions');
          if(this.requestId===request)this.sessions=sessions;
        }catch(e) {
          if(this.requestId===request&&e.name!=='AbortError') {
            this.error=e.message;
            if(this.pending)this.pending.failed=true;
            this.question=content;this.draft=activeDraft;
          }
        }finally {
          if(this.requestId===request){this.busy=false;this.requestId='';this.aborter=null;}
        }
      },
      stop(show=true) {
        if(!this.aborter)return;
        const requestId=this.requestId,current=this.current;
        this.aborter.abort();this.aborter=null;this.requestId='';this.busy=false;
        if(current&&requestId)write('/sessions/'+current+'/stop',{requestId}).catch(()=>{});
        if(this.pending){this.pending.failed=true;if(show)this.error='已停止生成';}
      },
      async showMemories() {
        try {this.memories=await read('/memories');}
        catch(e){this.error=e.message;}
      },
      async forget(memory) {
        if(!window.confirm('删除这条长期偏好？'))return;
        try{await read('/memories/'+memory.id,{method:'DELETE'});await this.showMemories();}
        catch(e){this.error=e.message;}
      },
      async confirmMemory(message) {
        if(this.saving)return;
        this.saving='memory'+message.id;this.error='';
        try{
          await write('/sessions/'+this.current+'/memory/'+message.id,{confirmed:true});
          this.$set(message,'memoryConfirmed',true);
          if(this.memories)await this.showMemories();
        }catch(e){this.error=e.message;}
        finally{this.saving=null;}
      },
      beginSave(message,overwrite) {
        this.confirmation={message,overwrite,name:overwrite?'':'AI 志愿方案'};
      },
      async confirmPlan() {
        if(this.saving||!this.confirmation)return;
        const {message,overwrite,name}=this.confirmation;
        this.saving=message.id;this.error='';
        try{
          const plan=await write('/sessions/'+this.current+'/preview/'+message.preview_id+'/confirm',{
            confirmed:true,overwrite,name:name.trim()||null
          });
          this.$set(message,'saved_plan_id',plan.id);this.confirmation=null;
        }catch(e){this.error=e.message;}
        finally{this.saving=null;}
      },
      scroll() {
        this.$nextTick(()=>{const el=this.$refs.conversation;if(el)el.scrollTop=el.scrollHeight;});
      },
      dated(value) {
        const date=new Date(value);
        return value&&!Number.isNaN(date.getTime())?date.toLocaleDateString('zh-CN',{month:'numeric',day:'numeric'}):'';
      },
      safeLink(value) {
        if(typeof value!=='string')return null;
        try {const url=new URL(value);return ['https:','http:'].includes(url.protocol)?url.href:null;}
        catch(_){return null;}
      }
    }
  });
})();

