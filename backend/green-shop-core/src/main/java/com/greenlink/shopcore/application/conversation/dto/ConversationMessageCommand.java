package com.greenlink.shopcore.application.conversation.dto;

/** wreath 가 보내는 화면 메시지 한 줄. stage: HOME|EVENT|VENDOR, role: CUSTOMER|AI, kind: MESSAGE(기본)|NOTICE_ACK. */
public record ConversationMessageCommand(String stage, String role, String kind, String text) {

    @Override
    public String toString() {
        return "ConversationMessageCommand[stage=" + stage + ", role=" + role + ", kind=" + kind + ", textLength="
            + (text == null ? 0 : text.length()) + "]";
    }
}
