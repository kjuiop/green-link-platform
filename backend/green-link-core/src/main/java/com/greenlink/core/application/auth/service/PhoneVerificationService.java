package com.greenlink.core.application.auth.service;

import com.greenlink.core.application.auth.dto.FindIdResult;
import com.greenlink.core.application.auth.usecase.FindIdByPhoneUseCase;
import com.greenlink.core.application.auth.usecase.ResetPasswordUseCase;
import com.greenlink.core.application.auth.usecase.SendPhoneVerificationUseCase;
import com.greenlink.core.application.auth.usecase.VerifyPhoneCodeUseCase;
import com.greenlink.core.application.shopservice.usecase.SendShopVerificationSmsUseCase;
import com.greenlink.core.domain.sms.model.SmsAccount;
import com.greenlink.core.domain.sms.model.SmsMessage;
import com.greenlink.core.domain.sms.port.SmsMessageRepository;
import com.greenlink.core.domain.sms.model.SmsResult;
import com.greenlink.core.domain.admin.model.Admin;
import com.greenlink.core.domain.admin.port.AdminRepository;
import com.greenlink.core.domain.phoneverification.model.PhoneVerification;
import com.greenlink.core.domain.phoneverification.port.PhoneVerificationRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.auth.AuthErrorCode;
import com.greenlink.core.domain.sms.port.SmsClient;
import com.greenlink.core.domain.sms.port.SmsClientFactory;
import com.greenlink.core.domain.smssettings.model.SmsSettings;
import com.greenlink.core.domain.smssettings.port.SmsSettingsRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
@Transactional
public class PhoneVerificationService implements
        SendPhoneVerificationUseCase,
        VerifyPhoneCodeUseCase,
        FindIdByPhoneUseCase,
        ResetPasswordUseCase,
        SendShopVerificationSmsUseCase {

    private static final java.util.regex.Pattern PHONE = java.util.regex.Pattern.compile("^01\\d{8,9}$");
    private static final java.util.regex.Pattern CODE = java.util.regex.Pattern.compile("^\\d{6}$");
    private static final int BRAND_NAME_MAX = 20;

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(PhoneVerificationService.class);

    private static final DateTimeFormatter SENT_AT_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SmsMessageRepository smsMessageRepository;
    private final PhoneVerificationRepository verificationRepository;
    private final AdminRepository adminRepository;
    private final SmsClientFactory smsClientFactory;
    private final SmsSettingsRepository smsSettingsRepository;
    private final PasswordEncoder passwordEncoder;

    public PhoneVerificationService(PhoneVerificationRepository verificationRepository,
                                    AdminRepository adminRepository,
                                    SmsClientFactory smsClientFactory,
                                    SmsSettingsRepository smsSettingsRepository,
                                    SmsMessageRepository smsMessageRepository,
                                    PasswordEncoder passwordEncoder) {
        this.smsMessageRepository = smsMessageRepository;
        this.verificationRepository = verificationRepository;
        this.adminRepository = adminRepository;
        this.smsClientFactory = smsClientFactory;
        this.smsSettingsRepository = smsSettingsRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void send(String phone) {
        PhoneVerification verification = PhoneVerification.create(phone);
        verificationRepository.save(verification);
        sendVerificationText(phone, "[온우림] 인증번호: " + verification.getCode() + " (3분 이내 입력)");
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void sendShopVerification(String brandName, String phone, String code) {
        String brand = brandName == null ? "" : brandName.replaceAll("[\\[\\]\\r\\n]", "").strip();
        if (brand.isEmpty() || brand.length() > BRAND_NAME_MAX
                || phone == null || !PHONE.matcher(phone).matches()
                || code == null || !CODE.matcher(code).matches()) {
            throw new BusinessException(AuthErrorCode.SHOP_VERIFICATION_SMS_INVALID);
        }
        sendVerificationText(phone, "[" + brand + "] 인증번호: " + code + " (3분 이내 입력)");
    }

    /** 시스템 문자 계정으로 인증 문자를 보내고 본인인증 이력을 남긴다. 실패하면 SMS_SEND_FAILED. */
    private void sendVerificationText(String phone, String msg) {
        SmsSettings settings = smsSettingsRepository.get();
        SmsClient client = smsClientFactory.getByProvider(settings.getProvider());
        SmsResult result;
        boolean threw = false;
        try {
            if ("MESSAGEME".equalsIgnoreCase(settings.getProvider())) {
                result = client.sendWithCredentials(settings.getApiKey(), settings.getSenderNumber(),
                        phone, msg, null, "0", null);
            } else if ("BAROBILL".equalsIgnoreCase(settings.getProvider())) {
                SmsAccount account = new SmsAccount(settings.getProvider(), settings.getApiKey(),
                        settings.getSenderNumber(), settings.getUserId(), settings.getCorpNum());
                result = client.sendWithAccount(account, phone, msg, null, null, null, null);
            } else {
                result = client.send(phone, msg, null, settings.getSenderNumber(), null, null, null);
            }
        } catch (Exception e) {
            LOG.warn("[본인인증 문자 발송 실패] provider={} reason={}", settings.getProvider(), SmsResult.reasonOf(e), e);
            threw = true;
            result = new SmsResult(false, null, SmsResult.reasonOf(e));
        }
        recordHistory(phone, result);
        if (!result.success()) {
            if (!threw) {
                LOG.warn("[본인인증 문자 발송 실패] provider={} reason={}", settings.getProvider(), result.failReason());
            }
            throw new BusinessException(AuthErrorCode.SMS_SEND_FAILED);
        }
    }

    private void recordHistory(String phone, SmsResult result) {
        try {
            SmsMessage history = SmsMessage.createPhoneVerification(phone);
            String now = LocalDateTime.now().format(SENT_AT_FORMAT);
            if (result.success()) {
                history.markSuccess(result.msgId(), now);
            } else {
                history.markFail(result.failReason(), now);
            }
            smsMessageRepository.save(history);
        } catch (Exception e) {
            LOG.warn("[본인인증 문자 이력 저장 실패] reason={}", SmsResult.reasonOf(e), e);
        }
    }

    @Override
    public void verify(String phone, String code) {
        PhoneVerification verification = verificationRepository.findLatestByPhone(phone)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.PHONE_CODE_INVALID));

        if (!verification.matchesCode(code)) {
            throw new BusinessException(AuthErrorCode.PHONE_CODE_INVALID);
        }

        verification.markVerified();
        verificationRepository.save(verification);
    }

    @Override
    public FindIdResult findId(String phone) {
        PhoneVerification verification = verificationRepository.findLatestByPhone(phone)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.PHONE_NOT_VERIFIED));

        if (!verification.isVerifiedAndAvailable()) {
            throw new BusinessException(AuthErrorCode.PHONE_NOT_VERIFIED);
        }

        Admin admin = adminRepository.findByPhone(phone)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.MEMBER_NOT_FOUND_BY_PHONE));

        verification.markUsed();
        verificationRepository.save(verification);

        return new FindIdResult(admin.getLoginId(), admin.getCreatedAt());
    }

    @Override
    public void reset(String phone, String loginId, String newPassword) {
        PhoneVerification verification = verificationRepository.findLatestByPhone(phone)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.PHONE_NOT_VERIFIED));

        if (!verification.isVerifiedAndAvailable()) {
            throw new BusinessException(AuthErrorCode.PHONE_NOT_VERIFIED);
        }

        Admin admin = adminRepository.findByPhone(phone)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.MEMBER_NOT_FOUND_BY_PHONE));

        if (!admin.getLoginId().equals(loginId)) {
            throw new BusinessException(AuthErrorCode.MEMBER_NOT_FOUND_BY_PHONE);
        }

        adminRepository.updatePassword(admin.getId(), passwordEncoder.encode(newPassword));

        verification.markUsed();
        verificationRepository.save(verification);
    }
}
