package com.iflytek.astron.console.commons.dto.workflow;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;

/**
 * Workflow resume request DTO
 * 数据传输对象，用于恢复或处理处理 “中断” 和 “挂起”状态的工作流
 */
@Data
@Schema(description = "Workflow resume request")
public class WorkflowResumeReq {
    // 事件ID，标识工作流中断或挂起的具体事件，用于恢复时定位和处理
    @NotBlank(message = "Event ID cannot be empty")
    @Schema(description = "Event ID, used to resume interrupted workflows", example = "event_123")
    private String eventId;

    //事件类型
    @NotBlank(message = "Event type cannot be empty")
    @Schema(description = "Event type", example = "interrupt")
    private String eventType;
    //操作类型，resume表示恢复执行，ignore表示忽略继续执行，abort表示终止工作流
    @NotBlank(message = "Operation type cannot be empty")
    @Schema(description = "Operation type: resume, ignore, abort", example = "resume")
    private String operation;
    //内容，针对resume操作，content字段用于传递恢复执行所需的输入内容或参数，例如人工输入的回复消息、审批意见等
    @Schema(description = "Resume content, required when operation is resume")
    private String content;
    //用户ID
    @Schema(description = "User ID", example = "user_456")
    private String userId;
    //会话ID，session ID
    @Schema(description = "Chat ID", example = "chat_789")
    private String chatId;
}
