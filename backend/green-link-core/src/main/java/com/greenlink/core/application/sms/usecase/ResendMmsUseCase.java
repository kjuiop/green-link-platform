package com.greenlink.core.application.sms.usecase;

public interface ResendMmsUseCase {
    void resend(Long orderId);
    void resendMessage(Long messageId);
}
