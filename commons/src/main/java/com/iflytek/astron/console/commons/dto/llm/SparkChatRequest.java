package com.iflytek.astron.console.commons.dto.llm;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

"""
前端发起对话请求时发送给后端的结构化数据
"""
@Data
@Schema(description = "Spark LLM chat request")
public class SparkChatRequest {
    //消息列表
    @Schema(description = "Chat message list")
    @Size(min = 1, message = "Message list cannot be empty")
    private List<MessageDto> messages;
    //会话ID
    @Schema(description = "Chat ID", example = "chat_123456")
    private String chatId;
    //用户ID
    @Schema(description = "User ID", example = "user_123")
    private String userId;
    //模型版本
    @Schema(description = "Model name, supports spark-x1, spark-lite, spark-pro, spark-max, spark-4.0-ultra", example = "spark-x1")
    private String model = "spark-x1";
    //是否允许AI联网检索
    @Schema(description = "Whether to enable web search")
    private Boolean enableWebSearch = false;
    //搜索模式，默认deep，表示深度搜索，simple表示简单搜索
    @Schema(description = "Search mode", example = "deep")
    private String searchMode = "deep";
    //是否显示参考标识
    @Schema(description = "Whether to show reference labels")
    private Boolean showRefLabel = true;

    //Message DTO
    @Data
    @Schema(description = "Message content")
    public static class MessageDto {
        //消息角色，必填项，值为"user"或"assistant"
        @Schema(description = "Role", example = "user")
        @NotBlank(message = "Role cannot be empty")
        private String role;
        //消息内容，必填项，不能为空字符串
        @Schema(description = "Message content")
        @NotBlank(message = "Message content cannot be empty")
        private String content;
    }
}
