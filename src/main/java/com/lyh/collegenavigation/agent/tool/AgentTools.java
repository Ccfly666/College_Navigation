package com.lyh.collegenavigation.agent.tool;
import com.lyh.collegenavigation.agent.memory.AgentStore;
import com.lyh.collegenavigation.agent.rag.KnowledgeSearch;
import com.lyh.collegenavigation.recommendation.SmartTypes;

import com.fasterxml.jackson.databind.JsonNode;
import com.lyh.collegenavigation.recommendation.SmartEngine;
import com.lyh.collegenavigation.recommendation.SmartService;
import com.lyh.collegenavigation.recommendation.SmartTypes.*;
import com.lyh.collegenavigation.service.NewGaokaoPolicy;
import com.lyh.collegenavigation.service.VolunteerService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import java.util.*;
import java.util.stream.Collectors;

import static com.lyh.collegenavigation.agent.memory.AgentStore.map;
import static com.lyh.collegenavigation.recommendation.SmartTypes.bad;

@Component
public class AgentTools {
    private final SmartService smart;
    private final KnowledgeSearch knowledge;
    private final AgentStore store;
    private final JdbcTemplate database;
    private final NewGaokaoPolicy policy;
    private final Map<String,Spec> tools = new LinkedHashMap<>();

    public AgentTools(SmartService smart,KnowledgeSearch knowledge,AgentStore store,JdbcTemplate database,NewGaokaoPolicy policy) {
        this.smart=smart;this.knowledge=knowledge;this.store=store;this.database=database;this.policy=policy;
        register("getUserProfile","读取高考档案","返回本人成绩、选科、志愿偏好。",map());
        register("getUserPreference","读取个人偏好","返回授权使用的兴趣、收藏、近期查询，以及确认保存的长期对话偏好。",map());
        register("searchAdmissions","查询 2025 录取记录","查询实际分数、位次、校名、专业、来源。默认采用本人省份科类，必要时可指定生源省份。",map(
            "school",str("学校名称"),"major",str("招生专业关键词"),"province",str("考生所在省份"),"track",str("PHYSICS 或 HISTORY"),"city",str("目标院校所在地"),"limit",num(1,15)));
        register("getSchoolDetail","查询院校详情","按实际校名查看所在地、办学性质与在本人省份的录取记录。",map("school",str("实际学校名")),"school");
        register("compareSchools","对比院校专业","按同一生源省份和科类比较至多三所高校。也可比较刚才的前三所。",map(
            "schools",array(str("学校名称"),3),"major",str("统一专业关键词")));
        register("recommendVolunteers","计算个性化推荐","读取画像并用 Java 算法生成推荐。用于个性化问题与自然语言方案生成。参数只作用于本会话，省市填写实际地点。",planArgs());
        Map<String,Object> edit=planArgs();
        edit.putAll(map("lockFirst",num(0,30),"removePositions",array(num(1,30),30),"moveFrom",num(1,30),"moveTo",num(1,30),"replacePosition",num(1,30),
            "addAdmissionId",num(1,Long.MAX_VALUE),
            "regenerate",map("type","boolean","description","是否重新计算其他选项。仅锁定、调序、删除时不重新推荐")));
        register("lockCurrentPreview","原位锁定当前预览前几项","仅锁定刚才预览中的前N项，不重排、不重新推荐、不保存。锁第一项传lockFirst=1。",map("lockFirst",num(1,30)),"lockFirst");
        register("editCurrentPreview","修改本会话上一份预览","当前预览的调序、删除、替换或调整筛选。只锁定前几项且不重排请用lockCurrentPreview。位置从1开始；仅预览，不保存。",edit);
        Map<String,Object> savedEdit=new LinkedHashMap<>(edit);
        savedEdit.putAll(map("planId",num(1,Long.MAX_VALUE),"planName",str("本人方案的完整名称")));
        register("previewPlan","修改本人已保存方案的预览","只有用户明确要修改本人已保存方案才用。需要真实方案ID或完整名称；刚才生成的未保存预览请用editCurrentPreview。位置从1开始，仅预览，不保存。",savedEdit);
        register("getVolunteerPlan","读取本人方案","不传参数列出本人方案。传 ID 或完整名称读取志愿表。",map("planId",num(1,Long.MAX_VALUE),"planName",str("方案完整名称")));
        register("analyzePlan","检查与对比志愿方案","诊断上次预览或本人已有方案。传入第二方案时并排比较。能检查选科、重复、硬条件、冲稳保及地区/专业集中。",map(
            "planId",num(1,Long.MAX_VALUE),"planName",str("第一个方案名称"),"otherPlanId",num(1,Long.MAX_VALUE),"otherPlanName",str("第二个方案名称")));
        register("searchKnowledge","检索 2025 官方资料","按2025年政策、章程或专业官方介绍检索。省份指考生省份，学校指目标高校。需要两者时分开查询。",map(
            "query",str("独立可检索的关键词问题，包含招生年份或条款名"),"province",str("生源省份"),"school",str("目标高校全名")),"query");
        register("proposeMemory","预览长期偏好","只在用户明确要求长期记住、更新或忘记时调用，等待用户点击确认。",map(
            "dimension",choice("province","city","major","category","tags","ownership"),
            "mode",choice("prefer","must","exclude","forget"),"values",array(str("与维度相符的真实值"),12)),"dimension","mode");
    }

    private Map<String,Object> planArgs() {
        return map("k",num(1,30),"strategy",choice("COMPOSITE","MAJOR","SCHOOL","REGION"),"risk",choice("AGGRESSIVE","BALANCED","CONSERVATIVE"),
            "cities",array(str("目标城市"),12),"regions",array(str("目标院校省份"),12),"majors",array(str("专业名"),12),
            "categories",array(str("专业大类，如计算机类"),12),"ownership",choice("公办","民办"),"level",choice("本科","专科","985","211","双一流"),
            "requireRegion",bool("本次只考虑指定地区"),"requireMajor",bool("本次仅考虑指定专业/大类"),
            "requireOwnership",bool("本次只考虑指定办学性质"),"appendRegion",bool("把新地区加到之前的选择"),
            "crossFill",bool("用户已同意某档不足时使用其他档补足"),"schoolCap",num(1,10));
    }

    public static final class State {
        public Generate settings = new Generate();
        public Map<String,List<String>> must = new LinkedHashMap<>(), prefer = new LinkedHashMap<>();
        public List<String> lastSchools = new ArrayList<>();
        public Long planId;
        public long planVersion;
    }

    public static final class Turn {
        final String owner,question;
        public State state;
        public final Map<String,Object> artifacts = new LinkedHashMap<>();
        public final Map<String, Map<String,Object>> citations = new LinkedHashMap<>();
        Map<String,Object> catalog;
        public Turn(String owner,String question,State state){this.owner=owner;this.question=question;this.state=state;}
    }

    public List<Map<String,Object>> schemas() {
        return tools.values().stream().map(s -> s.schema).collect(Collectors.toList());
    }

    public String label(String name) {return tools.containsKey(name)?tools.get(name).label:"未注册工具";}
    public boolean exists(String name) {return tools.containsKey(name);}

    public Object execute(String name,JsonNode args,Turn turn) {
        Spec definition=tools.get(name);
        if(definition==null) throw bad("工具未注册");
        definition.validate(args);
        switch(name) {
            case "getUserProfile":return profileForModel(turn);
            case "getUserPreference":return preferences(turn);
            case "searchAdmissions":return search(turn,args);
            case "getSchoolDetail":return school(turn,args);
            case "compareSchools":return compare(turn,args);
            case "recommendVolunteers":return plan(turn,args,false);
            case "lockCurrentPreview":
            case "editCurrentPreview":
                if(turn.state.settings.items.isEmpty()) throw bad("当前会话没有可编辑的志愿预览，请先生成一份");
                return plan(turn,args,true);
            case "previewPlan":return plan(turn,args,true);
            case "getVolunteerPlan":return getPlan(turn,args);
            case "analyzePlan":return analyze(turn,args);
            case "searchKnowledge":return findKnowledge(turn,args);
            case "proposeMemory":return memory(turn,args);
            default:throw bad("工具未注册");
        }
    }

    private Object profileForModel(Turn turn) {
        Profile p=smart.profile(turn.owner);
        return map("province",p.province,"score",p.score,"rank",p.rank,"firstSubject",p.firstSubject,
            "secondarySubjects",p.secondarySubjects,"savedPreference",p.prefer,"hardFilters",p.must,"exclude",p.exclude);
    }

    private Object preferences(Turn turn) {
        Profile p=smart.profile(turn.owner);
        Map<String,Object> view=smart.profileView(turn.owner);
        List<?> favorites=p.useFavorites?smart.favorites(turn.owner).stream().limit(8)
            .map(r -> map("type",r.get("object_type"),"name",r.get("name"),"category",r.get("category"),"city",r.get("city")))
            .collect(Collectors.toList()):Collections.emptyList();
        List<?> history=p.useHistory?smart.history(turn.owner).stream().limit(8)
            .map(r -> store.node(r.get("event_json").toString())).collect(Collectors.toList()):Collections.emptyList();
        return map("assessment",p.useAssessment?view.get("assessment"):null,"favorites",favorites,"searchPreferences",history,
            "conversationMemory",store.memories(turn.owner).stream().map(m -> map("dimension",m.get("dimension"),
            "mode",m.get("mode"),"values",m.get("values"))).collect(Collectors.toList()));
    }

    private List<Map<String,Object>> admissions(Turn turn, String school, String major,String province,
                                                  String track,String city,int count) {
        Profile p=smart.profile(turn.owner);
        String origin=SmartEngine.norm(province.isEmpty()?p.province:province);
        String rawTrack=track==null?"":track.trim().toUpperCase(Locale.ROOT);
        if(rawTrack.startsWith("PHYS")||rawTrack.equals("物理")||rawTrack.equals("物理类")) track="PHYSICS";
        else if(rawTrack.startsWith("HIST")||rawTrack.equals("历史")||rawTrack.equals("历史类")) track="HISTORY";
        else if (rawTrack.isEmpty()) track="物理".equals(p.firstSubject)?"PHYSICS":"历史".equals(p.firstSubject)?"HISTORY":"";
        else track="";
        if(origin==null||origin.isEmpty()||!Arrays.asList("PHYSICS","HISTORY").contains(track))
            throw bad("请提供生源省份和物理/历史科类");
        if(policy.firstExamYear(origin)>2025) throw bad("该省2025年尚未适用3+1+2");
        StringBuilder query=new StringBuilder(
            "SELECT a.id,a.data_year,a.admission_track,a.min_score,a.min_rank,a.subject_requirement,a.batch,a.source_url,"+
            "s.school_name,sm.admission_name,sp.city,sp.ownership,pv.province_name AS candidate_province "+
            "FROM gaokao_admission a JOIN province pv ON pv.id=a.province_id JOIN school s ON s.id=a.school_id "+
            "JOIN school_major sm ON sm.id=a.school_major_id LEFT JOIN gaokao_school_profile sp ON sp.school_id=s.id "+
            "WHERE a.data_year=2025 AND pv.province_name=? AND a.admission_track=?");
        List<Object> bind=new ArrayList<>(Arrays.asList(origin,track));
        if (!school.isEmpty()) {query.append(" AND LOCATE(?,s.school_name)>0");bind.add(school);}
        if (!major.isEmpty()) {query.append(" AND LOCATE(?,sm.admission_name)>0");bind.add(major);}
        if (!city.isEmpty()) {query.append(" AND LOCATE(?,sp.city)>0");bind.add(SmartEngine.norm(city));}
        if (p.secondarySubjects.size()==2 && origin.equals(p.province) && track.equals("物理".equals(p.firstSubject)?"PHYSICS":"HISTORY")) {
            int bit=1<<(VolunteerService.subjectOption(p.firstSubject+String.join("",p.secondarySubjects))-1);
            query.append(" AND a.subject_mask BETWEEN 1 AND 4095 AND (a.subject_mask & ?) > 0");
            bind.add(bit);
        }
        query.append(" ORDER BY a.min_score DESC,a.id LIMIT ?");
        bind.add(count);
        return database.queryForList(query.toString(),bind.toArray());
    }

    private Object search(Turn turn,JsonNode args) {
        List<Map<String,Object>> rows=admissions(turn,text(args,"school"),text(args,"major"),text(args,"province"),
            text(args,"track"),text(args,"city"),value(args,"limit",8));
        turn.artifacts.put("admissions",rows);
        if(!rows.isEmpty()) turn.state.lastSchools=schoolNames(rows);
        return map("records",rows,"year",2025,"notice",rows.isEmpty()?"无符合记录，不能推断分数或位次":"分数与位次只适用于每行对应的省份、科类和招生记录");
    }

    private Object school(Turn turn,JsonNode args) {
        String school=text(args,"school");
        List<Map<String,Object>> schools=database.queryForList("SELECT s.school_name,p.city,p.ownership,p.education_level,p.is_985,p.is_211,p.is_double_first_class "+
            "FROM school s LEFT JOIN gaokao_school_profile p ON p.school_id=s.id WHERE LOCATE(?,s.school_name)>0 ORDER BY s.school_name LIMIT 8",school);
        if(schools.size()==1) {
            turn.state.lastSchools=schoolNames(schools);
            Profile p=smart.profile(turn.owner);
            List<?> rows=p.province.isEmpty()||p.firstSubject.isEmpty()?Collections.emptyList():admissions(turn,school,"","","","",5);
            turn.artifacts.put("admissions",rows);
            return map("schools",schools,"records",rows);
        }
        return map("schools",schools,"notice",schools.isEmpty()?"未匹配到学校":"多所学校名称相符，请确认具体学校");
    }

    private Object compare(Turn turn,JsonNode args) {
        List<String> schools=strings(args,"schools");
        if(schools.isEmpty()) schools=turn.state.lastSchools.stream().limit(3).collect(Collectors.toList());
        if(schools.size()<2) throw bad("需要两个或以上明确的学校名称");
        List<Map<String,Object>> result=new ArrayList<>();
        for(String school:schools) result.add(map("school",school,"records",admissions(turn,school,text(args,"major"),"","","",4)));
        turn.artifacts.put("comparison",result);
        return map("schools",result,"year",2025,"notice","未收录的学校或专业保留空项");
    }

    private List<String> schoolNames(List<Map<String,Object>> rows) {
        return rows.stream().map(r -> r.get("school_name").toString()).distinct().limit(12).collect(Collectors.toList());
    }

    private Object findKnowledge(Turn turn,JsonNode args) {
        String province=text(args,"province"), school=text(args,"school");
        boolean national=turn.question.matches("(?s).*(教育部|全国|国家统一|全国统一|国家政策).*");
        boolean nationalOnly=false;
        if(national&&school.isEmpty()) {
            @SuppressWarnings("unchecked") List<String> provinces=(List<String>)smart.catalog().get("provinces");
            nationalOnly=provinces.stream().noneMatch(turn.question::contains);
            if(nationalOnly) province="";
        }
        if(province.isEmpty()&&school.isEmpty()&&!nationalOnly) province=smart.profile(turn.owner).province;
        Map<String,Object> result=knowledge.search(text(args,"query"),province==null?"":province,school,turn.question);
        @SuppressWarnings("unchecked") List<Map<String,Object>> sources=(List<Map<String,Object>>)result.get("sources");
        List<Map<String,Object>> ref=new ArrayList<>();
        for(Map<String,Object> found:sources) {
            String id=found.get("id").toString();
            Map<String,Object> numbered=turn.citations.computeIfAbsent(id,ignored-> {
                Map<String,Object> copy=new LinkedHashMap<>(found);copy.put("number",turn.citations.size()+1);return copy;
            });
            ref.add(numbered);
        }
        turn.artifacts.put("sources",new ArrayList<>(turn.citations.values()));
        return map("mode",result.get("mode"),"sources",ref,"notice",result.get("notice"));
    }

    private Map<String,Object> loadPlan(Turn turn,JsonNode args,String idKey,String nameKey) {
        if(args.has(idKey)) return smart.plan(turn.owner,args.get(idKey).longValue());
        String name=text(args,nameKey);
        if(name.isEmpty()) return null;
        List<Map<String,Object>> matches=smart.plans(turn.owner).stream().filter(p->name.equals(p.get("name"))).collect(Collectors.toList());
        if(matches.size()!=1) throw bad("该名称未唯一匹配本人方案，请先列出本人方案并按ID选择");
        return smart.plan(turn.owner,((Number)matches.get(0).get("id")).longValue());
    }

    private Object getPlan(Turn turn,JsonNode args) {
        Map<String,Object> plan=loadPlan(turn,args,"planId","planName");
        return plan==null?map("plans",smart.plans(turn.owner).stream().limit(20).collect(Collectors.toList())):
            map("id",plan.get("id"),"name",plan.get("name"),"items",compact(((Preview)plan.get("snapshot")).items,15));
    }

    private Object analyze(Turn turn,JsonNode args) {
        Map<String,Object> plan=loadPlan(turn,args,"planId","planName");
        Map<String,Object> other=loadPlan(turn,args,"otherPlanId","otherPlanName");
        if(other!=null) {
            if(plan==null) throw bad("请指定两个本人方案");
            Map<String,Object> data=smart.compare(turn.owner,((Number)plan.get("id")).longValue(),((Number)other.get("id")).longValue());
            Map<String,Object> summary=map("type","planComparison","left",plan.get("name"),"right",other.get("name"),
                "common",((Collection<?>)data.get("common")).size(),"onlyLeft",((Collection<?>)data.get("onlyLeft")).size(),
                "onlyRight",((Collection<?>)data.get("onlyRight")).size(),"leftMetrics",data.get("leftMetrics"),"rightMetrics",data.get("rightMetrics"));
            turn.artifacts.put("diagnosis",summary);
            return summary;
        }
        Generate draft=plan==null?turn.state.settings:fromPlan(plan);
        if(draft.items.isEmpty()) throw bad("当前没有志愿表，请先生成，或指定本人已存方案");
        Profile p=effective(turn,turn.state);
        Preview check=smart.inspectDraft(turn.owner,draft,p);
        Map<String,Object> summary=diagnosis(check);
        turn.artifacts.put("diagnosis",summary);
        return summary;
    }

    private Map<String,Object> diagnosis(Preview preview) {
        Map<String,Long> cities=preview.items.stream().collect(Collectors.groupingBy(c->c.city==null?"未知":c.city,Collectors.counting()));
        Map<String,Long> majors=preview.items.stream().collect(Collectors.groupingBy(c->c.category==null?"未归类":c.category,Collectors.counting()));
        List<Integer> concentrated=new ArrayList<>();
        for(Map<String,Long> values:Arrays.asList(cities,majors)) concentrated.add((int)values.values().stream().mapToLong(Long::longValue).max().orElse(0));
        return map("type","diagnosis","total",preview.items.size()+preview.invalid.size(),"actual",preview.actual,"target",preview.requested,
            "missing",preview.missing,"invalid",compact(preview.invalid,10),"duplicates",0,"cities",cities,"categories",majors,
            "concentration",concentrated,"policyCheck","如需核对体检、外语或转专业等限制，请检索目标高校章程");
    }

    private Generate fromPlan(Map<String,Object> plan) {
        Preview saved=(Preview)plan.get("snapshot");
        Generate g=store.read(store.encode(saved.settings),Generate.class);
        g.items=items(saved.items);
        g.replaceId=null;
        return g;
    }

    private Object plan(Turn turn,JsonNode args,boolean edit) {
        State next=store.read(store.encode(turn.state),State.class);
        Map<String,Object> prior=edit?loadPlan(turn,args,"planId","planName"):null;
        if(prior!=null) {
            next.settings=fromPlan(prior);
            next.planId=((Number)prior.get("id")).longValue();
            next.planVersion=((Number)prior.get("version")).longValue();
        }
        Generate g=next.settings;
        g.profileVersion=smart.profile(turn.owner).version;
        g.replaceId=null;
        applyFilters(turn,next,args);
        if(args.has("k")) g.k=value(args,"k",20);
        if(args.has("risk")) g.risk=text(args,"risk");
        if(args.has("strategy")) g.strategy=text(args,"strategy");
        if(args.has("schoolCap")) g.schoolCap=value(args,"schoolCap",3);
        if(args.has("crossFill")) {
            if(args.path("crossFill").asBoolean()&&!turn.question.matches("(?s).*(同意|允许|可以|接受|用其他档|跨档|补齐|补足).*"))
                throw bad("跨档补齐需要用户明确同意");
            g.crossFill=args.path("crossFill").asBoolean();
        }
        int lockFirst=value(args,"lockFirst",0);
        if(lockFirst>g.items.size()) throw bad("当前志愿不足以锁定指定项数");
        for(int i=0;i<lockFirst;i++)g.items.get(i).locked=true;
        if(args.has("removePositions")) {
            Set<Integer> positions=new TreeSet<>(Comparator.reverseOrder());
            args.get("removePositions").forEach(n->positions.add(n.intValue()));
            for(int position:positions) {
                Item item=at(g,position);
                if(item.locked) throw bad("锁定项不可移除");
                g.items.remove(position-1);g.excluded.add(item.id);
            }
        }
        if(args.has("moveFrom")||args.has("moveTo")) {
            int from=value(args,"moveFrom",0),to=value(args,"moveTo",0);
            Item a=at(g,from);at(g,to);
            if(g.items.subList(Math.min(from,to)-1,Math.max(from,to)).stream().anyMatch(i->i.locked))
                throw bad("移动会改变锁定项的位置");
            g.items.remove(from-1);g.items.add(to-1,a);
        }
        if(args.has("addAdmissionId")) {
            long id=args.get("addAdmissionId").longValue();
            if(g.items.stream().anyMatch(i->i.id==id)) throw bad("该招生记录已在方案中");
            Item i=new Item();i.id=id;i.manual=true;g.items.add(i);g.excluded.remove(id);
            g.k=Math.max(g.k,g.items.size());
        }
        if(args.has("replacePosition")) g.replaceId=at(g,value(args,"replacePosition",0)).id;
        Profile effective=effective(turn,next);
        boolean regenerate=!edit||g.items.isEmpty()||g.replaceId!=null||args.path("regenerate").asBoolean()
            ||args.has("cities")||args.has("regions")||args.has("categories")||args.has("majors")||args.has("ownership")
            ||args.has("level")||args.has("k")||args.has("risk")||args.has("strategy")||args.has("crossFill")||args.has("schoolCap");
        Preview preview=regenerate?smart.generateForAgent(turn.owner,g,effective):smart.inspectDraft(turn.owner,g,effective);
        if(g.replaceId!=null && preview.invalid.isEmpty()) {
            Map<String,Object> difference=preview.diff;
            Generate replacement=store.read(store.encode(g),Generate.class);
            replacement.items=items(preview.items);
            preview=smart.inspectDraft(turn.owner,replacement,effective);
            preview.diff=difference;
        }
        if(!preview.items.isEmpty()&&preview.invalid.isEmpty()) {
            g.items=items(preview.items);g.replaceId=null;
            next.lastSchools=preview.items.stream().map(c->c.school).distinct().limit(12).collect(Collectors.toList());
            turn.state=next;
        }
        Save input=store.read(store.encode(g),Save.class);
        input.id=next.planId;input.version=next.planVersion;
        input.items=items(preview.items);
        boolean confirmable=!preview.items.isEmpty()&&preview.invalid.isEmpty();
        Map<String,Object> out=map("items",preview.items,"invalid",preview.invalid,"actual",preview.actual,"requested",preview.requested,
            "missing",preview.missing,"notices",preview.notices,"diff",preview.diff,"candidateCount",preview.candidates,
            "confirmable",confirmable,"input",input,"profile",effective,"existingPlanId",next.planId);
        turn.artifacts.put("preview",out);
        return map("items",compact(preview.items,12),"total",preview.items.size(),"actual",preview.actual,"missing",preview.missing,
            "target",preview.requested,"candidateCount",preview.candidates,"notices",preview.notices,
            "invalid",compact(preview.invalid,6),"confirmable",confirmable,"notice","等待用户在页面确认保存");
    }

    private Item at(Generate g,int position) {
        if(position<1||position>g.items.size()) throw bad("志愿位置超出当前列表");
        return g.items.get(position-1);
    }

    static List<Item> items(List<Candidate> candidates) {
        return candidates.stream().map(c->{Item i=new Item();i.id=c.id;i.manual=c.manual;i.locked=c.locked;return i;})
            .collect(Collectors.toCollection(ArrayList::new));
    }

    private List<Map<String,Object>> compact(List<Candidate> rows,int size) {
        return rows.stream().limit(size).map(c->map("admissionId",c.id,"school",c.school,"major",c.major,"city",c.city,"ownership",c.ownership,
            "minScore",c.minScore,"minRank",c.minRank,"risk",c.risk,"score",Math.round(c.score*10)/10.0,"reasons",c.reasons,
            "warnings",c.warnings,"locked",c.locked)).collect(Collectors.toList());
    }

    private Object memory(Turn turn,JsonNode args) {
        if(!turn.question.matches("(?s).*(记住|记下|以后|今后|长期|忘掉|忘记|清除|删除偏好).*")) throw bad("请由用户明确提出长期记忆需求");
        String dim=text(args,"dimension"),mode=text(args,"mode");
        List<String> values="forget".equals(mode)?Collections.emptyList():resolve(turn,dim,strings(args,"values"));
        if(!"forget".equals(mode)&&values.isEmpty()) throw bad("请选择有效偏好");
        Map<String,Object> result=map("dimension",dim,"mode",mode,"values",values,
            "labels","major".equals(dim)?majorLabels(turn,values):values);
        turn.artifacts.put("memory",result);
        return map("preview",result,"notice","用户确认后才会修改长期记忆");
    }

    private void applyFilters(Turn turn,State s,JsonNode args) {
        for(String[] entry:new String[][]{{"cities","city","requireRegion"},{"regions","province","requireRegion"},
            {"majors","major","requireMajor"},{"categories","category","requireMajor"},{"ownership","ownership","requireOwnership"},{"level","tags",""}}) {
            String key=entry[0],dim=entry[1];
            if(!args.has(key)) continue;
            List<String> requested=args.get(key).isArray()?strings(args,key):Collections.singletonList(text(args,key));
            List<String> values=resolve(turn,dim,requested);
            boolean append=args.path("appendRegion").asBoolean()&&("city".equals(dim)||"province".equals(dim));
            boolean hard=args.has(entry[2])?args.path(entry[2]).asBoolean():s.must.containsKey(dim);
            Set<String> combined=new LinkedHashSet<>();
            if(append) combined.addAll(s.must.getOrDefault(dim,s.prefer.getOrDefault(dim,Collections.emptyList())));
            combined.addAll(values);
            s.must.remove(dim);s.prefer.remove(dim);
            if(!combined.isEmpty()) (hard?s.must:s.prefer).put(dim,new ArrayList<>(combined));
        }
    }

    private Profile effective(Turn turn,State state) {
        Profile p=smart.profile(turn.owner);
        for(Map<String,Object> memory:store.memories(turn.owner)) {
            String dim=memory.get("dimension").toString(),mode=memory.get("mode").toString();
            if(p.must.containsKey(dim)&&!p.must.get(dim).isEmpty()||p.prefer.containsKey(dim)&&!p.prefer.get(dim).isEmpty()
                ||p.exclude.containsKey(dim)&&!p.exclude.get(dim).isEmpty()) continue;
            Map<String,List<String>> target="must".equals(mode)?p.must:"exclude".equals(mode)?p.exclude:p.prefer;
            @SuppressWarnings("unchecked") List<String> values=store.read(memory.get("values").toString(),List.class);
            target.put(dim,values);
        }
        Set<String> current=new HashSet<>(state.must.keySet());current.addAll(state.prefer.keySet());
        for(String dim:current) {p.must.remove(dim);p.exclude.remove(dim);p.prefer.remove(dim);}
        p.must.putAll(state.must);p.prefer.putAll(state.prefer);
        return p;
    }

    private List<String> resolve(Turn turn,String dim,List<String> requested) {
        if(requested.isEmpty())return Collections.emptyList();
        if(turn.catalog==null)turn.catalog=smart.catalog();
        Set<String> out=new LinkedHashSet<>();
        for(String raw:requested) {
            if("major".equals(dim)) {
                List<Map<String,Object>> matches=majors(turn).stream().filter(r->raw.equals(r.get("name"))||raw.equals(r.get("id").toString())).collect(Collectors.toList());
                if(matches.size()!=1) throw bad("未找到唯一的专业："+raw+"。如需相关方向，请使用专业大类");
                out.add(matches.get(0).get("id").toString());continue;
            }
            Collection<?> options;
            switch(dim) {
                case "province":options=(Collection<?>)turn.catalog.get("provinces");break;
                case "city":options=(Collection<?>)turn.catalog.get("cities");break;
                case "category":options=(Collection<?>)turn.catalog.get("categories");break;
                case "ownership":options=Arrays.asList("公办","民办","中外合作办学","内地与港澳台地区合作办学");break;
                case "tags":options=Arrays.asList("本科","专科","985","211","双一流");break;
                default:throw bad("未知偏好维度");
            }
            String matched=options.stream().map(Object::toString).filter(x->SmartEngine.norm(x).equals(SmartEngine.norm(raw)))
                .findFirst().orElseThrow(()->bad("未核实的偏好："+raw));
            out.add(matched);
        }
        return new ArrayList<>(out);
    }

    @SuppressWarnings("unchecked") private List<Map<String,Object>> majors(Turn turn) {return (List<Map<String,Object>>)turn.catalog.get("majors");}
    private List<String> majorLabels(Turn turn,List<String> ids) {
        if(ids.isEmpty()) return ids;
        return majors(turn).stream().filter(m->ids.contains(m.get("id").toString())).map(m->m.get("name").toString()).collect(Collectors.toList());
    }

    private void register(String name,String label,String description,Map<String,Object> parameters,String... required) {
        tools.put(name,new Spec(label,map("type","function","function",map("name",name,"description",description,"parameters",
            map("type","object","properties",parameters,"required",Arrays.asList(required),"additionalProperties",false))),parameters,required));
    }
    static String text(JsonNode n,String k){return n.path(k).asText("").trim();}
    static int value(JsonNode n,String k,int fallback){return n.path(k).asInt(fallback);}
    static List<String> strings(JsonNode n,String k){
        List<String> out=new ArrayList<>();n.path(k).forEach(v->out.add(v.asText().trim()));return out;
    }
    private static Map<String,Object> str(String help){return map("type","string","description",help,"minLength",1,"maxLength",250);}
    private static Map<String,Object> bool(String help){return map("type","boolean","description",help);}
    private static Map<String,Object> num(long min,long max){return map("type","integer","minimum",min,"maximum",max);}
    private static Map<String,Object> choice(String... values){return map("type","string","enum",Arrays.asList(values));}
    private static Map<String,Object> array(Map<String,Object> item,int count){return map("type","array","items",item,"maxItems",count);}

    private static final class Spec {
        final String label;
        final Map<String,Object> schema,properties;
        final String[] required;
        Spec(String label,Map<String,Object> schema,Map<String,Object> properties,String[] required){
            this.label=label;this.schema=schema;this.properties=properties;this.required=required;
        }
        @SuppressWarnings("unchecked") void validate(JsonNode args) {
            if(args==null||!args.isObject()) throw bad("工具参数必须是JSON对象");
            for(String key:required)if(!args.hasNonNull(key))throw bad("缺少参数："+key);
            args.fields().forEachRemaining(e-> {
                Object rule=properties.get(e.getKey());
                if(rule==null) throw bad("不支持的参数："+e.getKey());
                validateValue(e.getKey(),e.getValue(),(Map<String,Object>)rule);
            });
        }
        @SuppressWarnings("unchecked") void validateValue(String key,JsonNode value,Map<String,Object> rule) {
            switch(rule.get("type").toString()) {
                case "string":
                    if(!value.isTextual()||value.asText().trim().isEmpty()||value.asText().length()>250
                        ||rule.containsKey("enum")&&!((List<?>)rule.get("enum")).contains(value.asText()))
                        throw bad("无效文本参数："+key);
                    break;
                case "integer":
                    if(!value.isIntegralNumber()||!value.canConvertToLong()||value.longValue()<((Number)rule.get("minimum")).longValue()
                        ||value.longValue()>((Number)rule.get("maximum")).longValue())throw bad("无效数字参数："+key);
                    break;
                case "boolean":if(!value.isBoolean())throw bad("无效开关参数："+key);break;
                case "array":
                    if(!value.isArray()||value.size()>((Number)rule.get("maxItems")).intValue())throw bad("无效列表参数："+key);
                    value.forEach(item->validateValue(key,item,(Map<String,Object>)rule.get("items")));
                    break;
                default:throw bad("未知参数类型");
            }
        }
    }
}

