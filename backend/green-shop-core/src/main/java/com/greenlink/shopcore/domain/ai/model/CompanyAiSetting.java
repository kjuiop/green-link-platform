package com.greenlink.shopcore.domain.ai.model;

import java.time.LocalDateTime;

public class CompanyAiSetting {

    private Long id;
    private Long version;
    private Long companyId;
    private AiProvider provider;
    private String encryptedKey;
    private String keyLast4;
    private String model;
    private boolean enabled;
    private Long updatedByAdminId;
    private LocalDateTime updatedAt;

    private CompanyAiSetting() {}

    public static CompanyAiSetting register(Long companyId, AiProvider provider, String encryptedKey, String keyLast4,
                                            String model, boolean enabled, Long adminId, LocalDateTime now) {
        CompanyAiSetting s = new CompanyAiSetting();
        s.companyId = companyId;
        s.provider = provider;
        s.encryptedKey = encryptedKey;
        s.keyLast4 = keyLast4;
        s.model = model;
        s.enabled = enabled;
        s.updatedByAdminId = adminId;
        s.updatedAt = now;
        return s;
    }

    public static CompanyAiSetting of(Long id, Long version, Long companyId, AiProvider provider, String encryptedKey,
                                      String keyLast4, String model, boolean enabled, Long updatedByAdminId,
                                      LocalDateTime updatedAt) {
        CompanyAiSetting s = register(companyId, provider, encryptedKey, keyLast4, model, enabled, updatedByAdminId, updatedAt);
        s.id = id;
        s.version = version;
        return s;
    }

    public void replaceKey(String encryptedKey, String keyLast4, String model, boolean enabled, Long adminId,
                           LocalDateTime now) {
        this.encryptedKey = encryptedKey;
        this.keyLast4 = keyLast4;
        changeOptions(model, enabled, adminId, now);
    }

    public void changeOptions(String model, boolean enabled, Long adminId, LocalDateTime now) {
        this.model = model;
        this.enabled = enabled;
        this.updatedByAdminId = adminId;
        this.updatedAt = now;
    }

    public Long getId() { return id; }
    public Long getVersion() { return version; }
    public Long getCompanyId() { return companyId; }
    public AiProvider getProvider() { return provider; }
    public String getEncryptedKey() { return encryptedKey; }
    public String getKeyLast4() { return keyLast4; }
    public String getModel() { return model; }
    public boolean isEnabled() { return enabled; }
    public Long getUpdatedByAdminId() { return updatedByAdminId; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
