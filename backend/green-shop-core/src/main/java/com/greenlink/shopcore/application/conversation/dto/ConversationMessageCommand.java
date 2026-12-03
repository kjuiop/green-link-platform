package com.greenlink.shopcore.application.conversation.dto;

/** wreath 가 보내는 화면 메시지 한 줄. stage: HOME|EVENT|VENDOR, role: CUSTOMER|AI. */
public record ConversationMessageCommand(String stage, String role, String text) {

    @Override
    public String toString() {
        return "ConversationMessageCommand[stage=" + stage + ", role=" + role + ", textLength="
            + (text == null ? 0 : text.length()) + "]";
    }
}
