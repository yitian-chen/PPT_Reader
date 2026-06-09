package cn.edu.zju.chen.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class ImageRecognitionService {

    private final RestClient restClient;
    private final String apiKey;
    private final String model;

    public ImageRecognitionService(
            @Value("${VISION_API_KEY:}") String apiKey,
            @Value("${VISION_API_URL:https://dashscope.aliyuncs.com/compatible-mode/v1}") String apiUrl,
            @Value("${VISION_MODEL:qwen3.6-flash}") String model
    ) {
        this.apiKey = apiKey;
        this.model = model;
        this.restClient = RestClient.builder()
                .baseUrl(apiUrl)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, "application/json")
                .build();
    }

    /** 分析幻灯片整页截图，侧重公式和图表 */
    public String analyzeScreenshot(String base64Png) {
        if (apiKey == null || apiKey.isBlank()) {
            return "";
        }
        String dataUrl = "data:image/png;base64," + base64Png;
        return callVisionAPI(dataUrl, "这是一张PPT幻灯片的截图。请完成以下任务：\n"
                + "1. 如果幻灯片中包含数学公式，请用中文详细读出每个公式，让它听起来自然易懂。例如「E 等于 m c 平方」而不是「E=mc²」。\n"
                + "2. 如果包含图表，请描述图表的类型、关键数据和趋势。\n"
                + "3. 用简洁的中文总结这页幻灯片想要表达的核心内容。\n"
                + "请直接给出结果，不要使用 Markdown 格式。");
    }

    private String callVisionAPI(String dataUrl, String prompt) {
        Map<String, Object> requestBody = Map.of(
                "model", model,
                "messages", List.of(
                        Map.of("role", "user", "content", List.of(
                                Map.of("type", "image_url", "image_url",
                                        Map.of("url", dataUrl)),
                                Map.of("type", "text", "text", prompt)
                        ))
                ),
                "max_tokens", 800
        );

        VisionResponse response = restClient.post()
                .uri("/chat/completions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .body(requestBody)
                .retrieve()
                .body(VisionResponse.class);

        if (response == null || response.choices() == null || response.choices().isEmpty()) {
            return "[无内容]";
        }

        String content = response.choices().get(0).message().content();
        return content != null ? content.trim() : "[无内容]";
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record VisionResponse(List<Choice> choices) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Choice(Message message) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Message(String content) {
    }
}
