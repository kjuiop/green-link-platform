package com.greenlink.core.domain.sms.port;

import com.greenlink.core.domain.sms.model.MessageChannel;
import com.greenlink.core.domain.sms.model.SmsMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

public interface SmsMessageRepository {
    SmsMessage save(SmsMessage message);
    Optional<SmsMessage> findById(Long id);
    List<SmsMessage> findAllByOrderId(Long orderId);
    List<SmsMessage> findAllByOrderIdIn(List<Long> orderIds);
    List<SmsMessage> findAll();
    Page<SmsMessage> findAll(Pageable pageable);
    List<SmsMessage> findAllByOrderIdAndChannel(Long orderId, MessageChannel channel);
    List<SmsMessage> findAllByCompanyId(Long companyId);
}
