package com.weiyou.mall.config;
import com.weiyou.mall.module.ai.service.AiService;

import com.weiyou.mall.module.ai.service.ShoppingTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.MetadataMode;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.OllamaEmbeddingModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.ai.ollama.api.OllamaEmbeddingOptions;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.redis.RedisVectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import redis.clients.jedis.JedisPooled;

/**
 * Spring AI 相关配置：对话客户端和 Redis 向量库。
 *
 * 对话模型由 app.ai.provider 在 Ollama 与 DeepSeek 之间切换，embedding 由
 * app.ai.embedding.provider 在 Ollama 与 OpenAI 兼容服务之间切换，默认都是本地 Ollama，不需要 API key。
 * 模型实例都在方法内构建，不注册成 bean，避免和 Spring AI 自动配置冲突。
 */
@Configuration
public class AiConfig {

    @Value("${app.ai.provider:ollama}")
    private String provider;

    @Value("${app.ai.ollama.base-url:http://localhost:11434}")
    private String ollamaBaseUrl;

    @Value("${app.ai.ollama.chat-model:qwen2.5:7b}")
    private String ollamaChatModel;

    @Value("${app.ai.ollama.embedding-model:nomic-embed-text}")
    private String ollamaEmbeddingModel;

    @Value("${app.ai.deepseek.base-url:https://api.deepseek.com}")
    private String deepseekBaseUrl;

    @Value("${app.ai.deepseek.api-key:}")
    private String deepseekApiKey;

    @Value("${app.ai.deepseek.chat-model:deepseek-chat}")
    private String deepseekChatModel;

    @Value("${app.ai.embedding.provider:ollama}")
    private String embeddingProvider;

    @Value("${app.ai.openai.base-url:https://api.openai.com}")
    private String openaiBaseUrl;

    @Value("${app.ai.openai.api-key:}")
    private String openaiApiKey;

    @Value("${app.ai.openai.embedding-model:text-embedding-3-small}")
    private String openaiEmbeddingModel;

    @Value("${app.ai.redis.index:weiyou_ai_vec}")
    private String vectorIndex;

    @Value("${app.ai.redis.prefix:weiyou:ai:vec:}")
    private String vectorPrefix;

    @Value("${spring.data.redis.host:localhost}")
    private String redisHost;

    @Value("${spring.data.redis.port:6379}")
    private int redisPort;

    @Value("${spring.data.redis.password:}")
    private String redisPassword;

    /**
     * 按 app.ai.provider 创建对话客户端，并挂上商城业务工具。
     *
     * 工具内的登录身份从 SecurityContext 取，不接收 userId 入参，避免越权。
     */
    @Bean
    public ChatClient aiChatClient(ShoppingTools shoppingTools) {
        ChatModel chatModel;
        if ("deepseek".equalsIgnoreCase(provider)) {
            OpenAiApi api = OpenAiApi.builder()
                    .baseUrl(deepseekBaseUrl)
                    .apiKey(deepseekApiKey)
                    .build();
            chatModel = OpenAiChatModel.builder()
                    .openAiApi(api)
                    .defaultOptions(OpenAiChatOptions.builder().model(deepseekChatModel).build())
                    .build();
        } else {
            OllamaApi api = OllamaApi.builder().baseUrl(ollamaBaseUrl).build();
            chatModel = OllamaChatModel.builder()
                    .ollamaApi(api)
                    .defaultOptions(OllamaChatOptions.builder().model(ollamaChatModel).build())
                    .build();
        }
        return ChatClient.builder(chatModel)
                .defaultSystem(DEFAULT_SYSTEM)
                .defaultTools(shoppingTools)
                .build();
    }

    /** 通用助手人设；具体任务（RAG 导购 / AIGC 文案）会在调用时用更强的 system 覆写。 */
    private static final String DEFAULT_SYSTEM = """
            你是 weiyou 商城的 AI 助手，请用简洁、友好的中文回答用户问题。
            不要编造商城中不存在的商品、价格或活动信息。
            """;

    /**
     * Redis Stack 向量库，首次使用时自动建索引。
     *
     * 底层是 JedisPooled，不走 RedisConnectionFactory，所以这里按 Redis 配置自己建连接；
     * 标注 @Lazy，应用启动时不会实例化，Redis Stack 没起也能正常启动。
     */
    @Lazy
    @Bean
    public VectorStore vectorStore() {
        JedisPooled jedisPooled = (redisPassword == null || redisPassword.isBlank())
                ? new JedisPooled(redisHost, redisPort)
                : new JedisPooled(redisHost, redisPort, "", redisPassword);

        OllamaApi ollamaApi = OllamaApi.builder().baseUrl(ollamaBaseUrl).build();
        EmbeddingModel embeddingModel;
        if ("openai".equalsIgnoreCase(embeddingProvider)) {
            OpenAiApi api = OpenAiApi.builder()
                    .baseUrl(openaiBaseUrl)
                    .apiKey(openaiApiKey)
                    .build();
            embeddingModel = new OpenAiEmbeddingModel(api,
                    MetadataMode.EMBED,
                    OpenAiEmbeddingOptions.builder().model(openaiEmbeddingModel).build());
        } else {
            embeddingModel = OllamaEmbeddingModel.builder()
                    .ollamaApi(ollamaApi)
                    .defaultOptions(OllamaEmbeddingOptions.builder().model(ollamaEmbeddingModel).build())
                    .build();
        }

        return RedisVectorStore.builder(jedisPooled, embeddingModel)
                .indexName(vectorIndex)
                .prefix(vectorPrefix)
                .initializeSchema(true)
                .build();
    }
}
