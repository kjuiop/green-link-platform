package com.greenlink.shop.security;

import com.greenlink.shop.adapter.in.web.ClientIpResolver;
import com.greenlink.shopcore.application.audit.dto.AuditActor;
import com.greenlink.shopcore.application.audit.port.AuditActorProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** 감사 로그 행위자 = 현재 요청의 principal(#1066 으로 DB 기준 역할·회사) + 요청 IP. */
@Component
public class SecurityAuditActorProvider implements AuditActorProvider {

    private final ClientIpResolver ipResolver;

    public SecurityAuditActorProvider(ClientIpResolver ipResolver) {
        this.ipResolver = ipResolver;
    }

    @Override
    public AuditActor current() {
        String ip = null;
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            ip = ipResolver.resolve(attrs.getRequest());
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof ShopPrincipal p) {
            return new AuditActor(p.adminId(), p.role(), p.companyId(), ip);
        }
        return new AuditActor(null, null, null, ip);
    }
}
