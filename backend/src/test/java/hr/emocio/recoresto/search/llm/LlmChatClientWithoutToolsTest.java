package hr.emocio.recoresto.search.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import hr.emocio.recoresto.search.config.LlmProperties;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/** A plain question to the model (no tool calling) declares no tools. */
class LlmChatClientWithoutToolsTest {

    @Test
    void aRequestWithoutToolsSendsNoToolsField() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        LlmChatClient client = new LlmChatClient(builder,
                new LlmProperties("https://llm.test/v1/", "secret", "nova-lite", 10000, 0.0),
                JsonMapper.builder().build());
        server.expect(requestTo("https://llm.test/v1/chat/completions"))
                .andExpect(jsonPath("$.messages[0].content").value("Bonjour !"))
                .andExpect(jsonPath("$.tools").doesNotExist())
                .andRespond(withSuccess("{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"done\"}}]}",
                        MediaType.APPLICATION_JSON));

        assertThat(client.chat(List.of(Map.of("role", "user", "content", "Bonjour !"))).path("content").asString())
                .isEqualTo("done");
        server.verify();
    }
}
