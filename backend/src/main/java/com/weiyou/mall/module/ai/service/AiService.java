package com.weiyou.mall.module.ai.service;

import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.ResultCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * AI 服务封装，提供对话、写入向量库和向量检索。
 *
 * Ollama、Redis Stack 不可用时统一捕获异常并抛 {@link ResultCode#AI_SERVICE_UNAVAILABLE}，
 * 接口拿到的是结构化错误而不是 500。向量库以 @Lazy 注入，启动不依赖 Redis Stack 是否就绪。
 */
@Service
public class AiService {

    private static final Logger log = LoggerFactory.getLogger(AiService.class);

    private final ChatClient chatClient;

    /** 惰性注入：仅首次调用 RAG 时才实例化向量库（触发建索引），启动不依赖 Redis Stack。 */
    @Lazy
    @Autowired
    private VectorStore vectorStore;

    public AiService(ChatClient aiChatClient) {
        this.chatClient = aiChatClient;
    }

    /** 纯对话（不检索知识库）。 */
    public String chat(String prompt) {
        try {
            return chatClient.prompt(prompt).call().content();
        } catch (Exception e) {
            log.warn("[ai] chat failed, ensure Ollama(local) / DeepSeek(key) reachable: {}", e.getMessage());
            throw new BizException(ResultCode.AI_SERVICE_UNAVAILABLE);
        }
    }

    /** 将文本写入向量库（RAG 建库）。 */
    public void ingest(String id, String text, Map<String, Object> metadata) {
        try {
            vectorStore.add(List.of(new Document(id, text, metadata == null ? Map.of() : metadata)));
        } catch (Exception e) {
            log.warn("[ai] ingest failed, ensure Redis Stack(RediSearch) reachable: {}", e.getMessage());
            throw new BizException(ResultCode.AI_SERVICE_UNAVAILABLE);
        }
    }

    /** 向量相似检索（RAG 取 TopK）。 */
    public List<Document> search(String query, int topK) {
        try {
            return vectorStore.similaritySearch(
                    SearchRequest.builder().query(query).topK(topK).build());
        } catch (Exception e) {
            log.warn("[ai] search failed, ensure Redis Stack(RediSearch) reachable: {}", e.getMessage());
            throw new BizException(ResultCode.AI_SERVICE_UNAVAILABLE);
        }
    }
}
