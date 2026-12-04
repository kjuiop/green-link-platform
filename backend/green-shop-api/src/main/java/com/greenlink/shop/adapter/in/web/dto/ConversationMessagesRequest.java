package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.conversation.dto.ConversationMessageCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** wreath 화면 메시지 묶음. 서버가 1,000자로 잘라 저장한다. kind 는 선택(MESSAGE 기본 | NOTICE_ACK). */
public record ConversationMessagesRequest(@NotEmpty @Size(max = 20) List<@Valid Message> messages) {

    public record Message(@NotBlank @Size(max = 10) String stage, @NotBlank @Size(max = 10) String role,
                          @Size(max = 20) String kind, @NotBlank @Size(max = 2000) String text) {}

    public List<ConversationMessageCommand> toCommands() {
        return messages.stream().map(m -> new ConversationMessageCommand(m.stage(), m.role(), m.kind(), m.text())).toList();
    }
}
