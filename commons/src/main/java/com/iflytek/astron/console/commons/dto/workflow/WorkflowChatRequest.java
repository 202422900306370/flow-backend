package com.iflytek.astron.console.commons.dto.workflow;

import com.iflytek.astron.console.commons.dto.llm.SparkChatRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;

/**
 * Workflow chat request DTO
 */
@Data
@Schema(description = "Workflow chat request")
public class WorkflowChatRequest {
    //流ID
    @NotBlank(message = "Workflow ID cannot be empty")
    @Schema(description = "Workflow ID", example = "workflow_123")
    private String flowId;
    //用户ID
    @NotBlank(message = "User ID cannot be empty")
    @Schema(description = "User ID", example = "user_456")
    private String userId;
    //会话ID
    @NotBlank(message = "Chat ID cannot be empty")
    @Schema(description = "Chat session ID", example = "chat_789")
    private String chatId;
    //消息队列 {“role”:{},"content":{} }
    @NotNull(message = "Message history cannot be empty")
    @Schema(description = "Chat history messages")
    private List<SparkChatRequest.MessageDto> messages;

    //是否流式传输
    @Schema(description = "Whether to enable streaming response", example = "true")
    private Boolean stream = true;
    //工作流参数
    @Schema(description = "Workflow custom parameters")
    private Map<String, Object> parameters;
    //扩展数据
    @Schema(description = "Extension data")
    private Map<String, Object> ext;
    //文件id列表，针对文件上传场景
    @Schema(description = "File ID list for file upload scenarios")
    private List<String> fileIds;
}
