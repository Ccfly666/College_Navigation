package com.lyh.collegenavigation;
import com.lyh.collegenavigation.ai.*;
import com.lyh.collegenavigation.config.*;
import com.lyh.collegenavigation.controller.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class CloudAiClientTest {
 @TempDir Path dir;
 AiSettings settings(){AiSettings s=new AiSettings();s.setEndpoint("http://127.0.0.1:1/chat/completions");s.setApiKeyFile(dir.resolve("key.txt").toString());return s;}
 @Test void missingKeyDoesNotCallUpstream(){CloudAiClient client=new CloudAiClient(settings());assertFalse(client.configured());AiFailure e=assertThrows(AiFailure.class,()->client.complete(Collections.emptyList()));assertEquals("AI_NOT_CONFIGURED",e.getCode());}
 @Test void privateKeyFileCanBeConfiguredWithoutRestart()throws Exception{AiSettings s=settings();CloudAiClient client=new CloudAiClient(s);assertFalse(client.configured());Files.write(Paths.get(s.getApiKeyFile()),"\uFEFFfake-private-test-key\n".getBytes(StandardCharsets.UTF_8));assertTrue(client.configured());}
 @Test void malformedKeyFailsSafely()throws Exception{AiSettings s=settings();Files.write(Paths.get(s.getApiKeyFile()),"fake-first\nfake-second".getBytes(StandardCharsets.UTF_8));CloudAiClient client=new CloudAiClient(s);assertFalse(client.configured());AiFailure error=assertThrows(AiFailure.class,()->client.complete(Collections.emptyList()));assertEquals("AI_CONFIG_ERROR",error.getCode());assertFalse(error.getMessage().contains("fake-first"));}
 @Test void remotePlainHttpAndInvalidLimitsAreRejected(){AiSettings remote=settings();remote.setEndpoint("http://example.com/chat");assertThrows(IllegalArgumentException.class,()->new CloudAiClient(remote));AiSettings invalid=settings();invalid.setHistoryTurns(0);assertThrows(IllegalArgumentException.class,()->new CloudAiClient(invalid));}
}
