package com.lyh.collegenavigation.ai;
import com.lyh.collegenavigation.config.AiSettings;
import org.springframework.stereotype.Service;
import java.util.*;
@Service
public class AiChatService {
 public static final int MAX_QUESTION_CHARACTERS=2000;
 private static final String SYSTEM="你是智报未来平台的高考志愿咨询助手。请用中文简明解释专业、选科、职业兴趣和志愿填报思路。你未接入实时招生政策和录取数据库，不要编造最新分数线、位次、招生计划或保录取承诺。具体录取信息请用户结合平台志愿查询与当地教育考试院、院校官方公告核对。不知道的信息请明确说明。";
 private final CloudAiClient client;private final int historyTurns;
 public AiChatService(CloudAiClient client,AiSettings settings){this.client=client;this.historyTurns=settings.getHistoryTurns();}
 public boolean configured(){return client.configured();} public String model(){return client.model();}
 public Conversation conversation(){return new Conversation();}
 public static String validate(String question){if(question==null||question.trim().isEmpty()||question.codePointCount(0,question.length())>MAX_QUESTION_CHARACTERS)throw new AiFailure("AI_INVALID_INPUT","问题应为1至2000个字符");return question.trim();}
 public String generate(Conversation conversation,String question,AiWork work,CloudAiClient.DeltaSink sink){
  question=validate(question);List<Map<String,String>> messages=new ArrayList<>();messages.add(message("system",SYSTEM));
  synchronized(conversation){if(conversation.closed)throw new AiFailure("AI_CANCELLED","连接已关闭");messages.addAll(conversation.history);}
  messages.add(message("user",question));return client.stream(messages,work,sink);
 }
 public void commit(Conversation conversation,String question,String answer,AiWork work){
  synchronized(conversation){work.check();if(conversation.closed)throw new AiFailure("AI_CANCELLED","连接已关闭");conversation.history.add(message("user",question));conversation.history.add(message("assistant",answer));while(conversation.history.size()>historyTurns*2)conversation.history.remove(0);}
 }
 private static Map<String,String> message(String role,String content){Map<String,String> m=new LinkedHashMap<>();m.put("role",role);m.put("content",content);return Collections.unmodifiableMap(m);}
 /** One per WebSocket connection, never indexed by a client-supplied username. */
 public static final class Conversation {
  private final LinkedList<Map<String,String>> history=new LinkedList<>();
  private boolean closed;
  public synchronized void clear(){closed=true;history.clear();}
 }
}
