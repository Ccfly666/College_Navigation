package com.lyh.collegenavigation.agent;
import com.lyh.collegenavigation.agent.memory.AgentStore;
import com.lyh.collegenavigation.agent.rag.BgeEmbedding;
import com.lyh.collegenavigation.agent.rag.KnowledgeSearch;
import com.lyh.collegenavigation.agent.tool.AgentTools;
import com.lyh.collegenavigation.recommendation.SmartTypes;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lyh.collegenavigation.ai.AiWork;
import com.lyh.collegenavigation.ai.CloudAiClient;
import com.lyh.collegenavigation.recommendation.SmartService;
import com.lyh.collegenavigation.recommendation.SmartTypes.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;

import static com.lyh.collegenavigation.agent.memory.AgentStore.map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class VolunteerAgentHandoffTest {
    private static final String QUESTION = "贵州省 2025 年普通类本科批可以填多少个志愿？";
    private static final String OFFICIAL = "https://www.gyzkzx.cn/html/2025-06/26/content_938424.htm";
    private static final String TITLE = "贵州省2025年高考填报志愿规定";
    private static final String REGULAR = "（一）普通类。设置本科提前批、本科批、高职（专科）提前批、高职（专科）批四个批次。";
    private static final String CLAUSE = "2.本科批。除本科提前批以外的其他本科招生专业（含预科、民族班、国家专项计划和地方专项计划），设置96个专业（类）平行志愿。";
    private final ObjectMapper json = new ObjectMapper();
    private JdbcTemplate db;
    private AgentStore store;
    private KnowledgeSearch knowledge;

    @BeforeEach void fixture() throws Exception {
        DriverManagerDataSource ds = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID()
            + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
        db = new JdbcTemplate(ds);
        String ddl = new String(Files.readAllBytes(Paths.get("database/migration/V20261222_08__volunteer_agent.sql")), StandardCharsets.UTF_8);
        for (String statement : ddl.replace(" ENGINE=InnoDB DEFAULT CHARSET=utf8mb4", "").split(";"))
            if (!statement.trim().isEmpty()) db.execute(statement);
        store = new AgentStore(db, json, mock(StringRedisTemplate.class), new DataSourceTransactionManager(ds), "handoff-test");
        knowledge = new KnowledgeSearch(db, mock(BgeEmbedding.class));
        document("gz-rules", TITLE, "贵州", 2025);
        chunk("gz-rules", 2, "录取批次顺序", "贵州省普通类本科批2025年志愿填报时间。" + QUESTION + QUESTION);
        chunk("gz-rules", 3, "志愿概念", "普通类本科批志愿可以填哪些志愿？专业（类）平行志愿是指以1个专业（类）+1个院校为1个志愿。");
        chunk("gz-rules", 4, REGULAR, REGULAR + "\n本科提前批C段：设置60个专业（类）平行志愿。\n" + CLAUSE);
        chunk("gz-rules", 5, REGULAR, "4.高职（专科）批。除高职（专科）提前批以外的其他高职（专科）招生专业，设置96个专业（类）平行志愿。\n（二）艺术类。\n1.本科批。设置60个专业（类）平行志愿。");
        chunk("gz-rules", 6, "（三）体育类。", "1.本科批。设置60个专业（类）平行志愿。");
        document("gz-replenish", "贵州省2025年普通类本科批征集志愿规定", "贵州", 2025);
        chunk("gz-replenish", 1, REGULAR, "2.本科批。设置12个专业（类）平行志愿。");
        document("other", "其他省2025年本科批志愿规定", "四川", 2025);
        chunk("other", 1, REGULAR, "2.本科批。设置45个专业（类）平行志愿。");
        document("old", "贵州省2024年高考填报志愿规定", "贵州", 2024);
        chunk("old", 1, REGULAR, "2.本科批。设置93个专业（类）平行志愿。");
    }

    private void document(String id, String title, String province, int year) {
        db.update("INSERT INTO ai_knowledge_document VALUES (?,?,?,?,?,?,?,?,?,?,?)", id, year, province, "", "招生政策",
            title, OFFICIAL, "贵阳市招考网", year + "-06-26", "fixture", "");
    }

    private void chunk(String id, int index, String section, String content) {
        db.update("INSERT INTO ai_knowledge_chunk VALUES (?,?,?,?,?,?)", id + "-" + index, id, section, content, "test", new byte[4]);
    }

    private List<String> hits(String toolQuery, String userQuestion) {
        return json.valueToTree(knowledge.search(toolQuery, "贵州", "", userQuestion)).path("sources").findValuesAsText("id");
    }

    @Test void directClausePrecedesDescriptionsAndRespectsPolicyScope() {
        List<String> ids = hits("贵州省2025年普通类本科批志愿设置", QUESTION);
        assertEquals("gz-rules-4", ids.get(0));
        assertTrue(ids.stream().noneMatch(id -> id.startsWith("other-") || id.startsWith("old-")));
        assertTrue(ids.stream().filter(id -> id.startsWith("gz-rules-")).count() <= 2);
        assertEquals("gz-rules-5", hits("贵州省2025年普通类高职专科批志愿设置", "普通类高职（专科）批能填多少个志愿？").get(0));
        assertEquals("gz-rules-6", hits("贵州省2025年本科批志愿设置", "体育类本科批能填多少个志愿？").get(0));
    }

    @Test void provinceSuffixIsNormalizedForRetrieval() {
        List<String> ids = json.valueToTree(knowledge.search("贵州省2025年普通类本科批志愿数量", "贵州省", "", QUESTION)).path("sources").findValuesAsText("id");
        assertEquals("gz-rules-4", ids.get(0));
    }

    @Test void mockedModelReceivesNumberedEvidenceAndPersistsCitationsWithTurn() throws Exception {
        AgentTools tools = new AgentTools(null, knowledge, store, db, null);
        CloudAiClient provider = mock(CloudAiClient.class);
        when(provider.turn(anyList(), anyList(), any(AiWork.class), any(CloudAiClient.DeltaSink.class)))
            .thenAnswer(call -> {
                List<?> messages = call.getArgument(0);
                JsonNode last = json.valueToTree(messages.get(messages.size() - 1));
                if ("user".equals(last.path("role").asText())) return new CloudAiClient.ModelTurn("", Collections.singletonList(
                    new CloudAiClient.ToolCall("search-1", "searchKnowledge", "{\"province\":\"贵州\",\"query\":\"贵州省2025年普通类本科批志愿设置\"}")));
                assertEquals("search-1", last.path("tool_call_id").asText());
                JsonNode source = json.readTree(last.path("content").asText()).path("sources").get(0);
                assertEquals("gz-rules-4", source.path("id").asText());
                assertTrue(source.path("content").asText().contains(CLAUSE));
                String answer = "可以填写96个专业（类）平行志愿。";
                call.<CloudAiClient.DeltaSink>getArgument(3).accept(answer);
                return new CloudAiClient.ModelTurn(answer, Collections.emptyList());
            });
        String session = store.create("a").get("id").toString(), request = UUID.randomUUID().toString();
        List<String> events = new ArrayList<>();
        new VolunteerAgent(store, tools, provider).ask("a", session, request, QUESTION, null, new AiWork(request), (event, payload) -> events.add(event));
        assertEquals(Arrays.asList("tool", "tool", "delta", "delta", "done"), events);
        List<Map<String, Object>> messages = store.messages("a", session);
        assertTrue(messages.get(1).get("content").toString().contains("平行志愿[1]"));
        assertEquals(OFFICIAL, ((JsonNode) messages.get(1).get("artifacts")).path("sources").get(0).path("sourceUrl").asText());
        assertEquals(2, store.context("a", session).messages.size());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class, () -> store.context("b", session)).getStatus());
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM ai_tool_call_log WHERE session_id=? AND tool_name='searchKnowledge' AND outcome='done'", Integer.class, session));
    }

    @Test void noCitationIsInventedForWrongOrAmbiguousClaims() {
        Map<String,Object> source = map("title", TITLE, "section", REGULAR, "content", CLAUSE,
            "province", "贵州", "year", 2025, "number", 1);
        assertEquals("", KnowledgeSearch.missingQuotaCitation(QUESTION, "可以填196个专业（类）平行志愿。", Collections.singletonList(source)));
        assertEquals("", KnowledgeSearch.missingQuotaCitation(QUESTION, "可以填96个专业（类）平行志愿[1]。", Collections.singletonList(source)));
        Map<String,Object> conflicting = new LinkedHashMap<>(source);
        conflicting.put("content", CLAUSE.replace("96", "98"));
        conflicting.put("number", 2);
        assertEquals("", KnowledgeSearch.missingQuotaCitation(QUESTION, "可以填96个专业（类）平行志愿。", Arrays.asList(source, conflicting)));
    }

    @Test void currentPreviewUsesPersistedItemsWithoutLookingUpASavedPlan() {
        String session = store.create("a").get("id").toString();
        AgentStore.Context previous = new AgentStore.Context();
        Item item = new Item(); item.id = 42;
        previous.state.settings.items.add(item);
        store.commit("a", session, UUID.randomUUID().toString(), "生成一项", "仅预览", previous, map(), null, () -> {});
        SmartService smart = mock(SmartService.class);
        when(smart.profile("a")).thenReturn(new Profile());
        when(smart.inspectDraft(eq("a"), any(), any())).thenAnswer(call -> {
            Generate input = call.getArgument(1);
            assertEquals(42, input.items.get(0).id);
            assertTrue(input.items.get(0).locked);
            Preview out = new Preview();
            Candidate candidate = new Candidate(); candidate.id = 42; candidate.school = "测试大学"; candidate.locked = true;
            out.items.add(candidate);
            return out;
        });
        AgentTools tools = new AgentTools(smart, knowledge, store, db, null);
        AgentTools.Turn turn = new AgentTools.Turn("a", "锁定刚才第一项", store.context("a", session).state);
        tools.execute("lockCurrentPreview", json.createObjectNode().put("lockFirst", 1), turn);
        assertTrue(turn.state.settings.items.get(0).locked);
        assertThrows(ResponseStatusException.class, () -> tools.execute("lockCurrentPreview", json.createObjectNode().put("lockFirst", 1).put("regenerate", true), turn));
        assertThrows(ResponseStatusException.class, () -> tools.execute("editCurrentPreview", json.createObjectNode().put("planId", 42), turn));
        verify(smart, never()).generateForAgent(anyString(), any(), any());
        verify(smart, never()).plan(anyString(), anyLong());
        verify(smart, never()).saveForAgent(anyString(), any(), any());
    }

    @Test void unsupportedEditAndDiagnosisClaimsAreReplacedWithoutWrites() throws Exception {
        SmartService smart = mock(SmartService.class);
        AgentTools tools = new AgentTools(smart, knowledge, store, db, null);
        CloudAiClient provider = mock(CloudAiClient.class);
        when(provider.turn(anyList(), anyList(), any(AiWork.class), any(CloudAiClient.DeltaSink.class)))
            .thenAnswer(call -> {
                call.<CloudAiClient.DeltaSink>getArgument(3).accept("已将第3项移到第4项。");
                return new CloudAiClient.ModelTurn("已将第3项移到第4项。", Collections.emptyList());
            });
        VolunteerAgent agent = new VolunteerAgent(store, tools, provider);
        for (String question : Arrays.asList("把刚才预览中的第3项移到第4项，不要保存。", "检查刚才预览的冲稳保缺额和选科，不要保存。")) {
            String session = store.create("a").get("id").toString(), request = UUID.randomUUID().toString();
            agent.ask("a", session, request, question, null, new AiWork(request), (event, payload) -> {});
            String answer = store.messages("a", session).get(1).get("content").toString();
            assertTrue(answer.contains("没有实际执行"), answer);
            assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM ai_tool_call_log WHERE session_id=?", Integer.class, session));
        }
        verify(smart, never()).inspectDraft(anyString(), any(), any());
        verify(smart, never()).saveForAgent(anyString(), any(), any());
    }

    @Test void modelToolsKeepPlanReadsScopedToAuthenticatedOwner() {
        SmartService smart = mock(SmartService.class);
        when(smart.plan("b", 37L)).thenThrow(AgentStore.missing("方案不存在"));
        AgentTools tools = new AgentTools(smart, knowledge, store, db, null);
        AgentTools.Turn turn = new AgentTools.Turn("b", "查看方案", new AgentTools.State());
        JsonNode args = json.createObjectNode().put("planId", 37);
        for (String tool : Arrays.asList("getVolunteerPlan", "previewPlan", "analyzePlan"))
            assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class, () -> tools.execute(tool, args, turn)).getStatus());
        assertTrue(tools.schemas().stream().map(s -> json.valueToTree(s).path("function").path("name").asText())
            .noneMatch(name -> name.toLowerCase(Locale.ROOT).contains("save")));
        verify(smart, times(3)).plan("b", 37L);
        verify(smart, never()).saveForAgent(anyString(), any(), any());
    }
}
