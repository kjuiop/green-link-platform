package com.greenlink.core.application.onurimapplication.service;

import com.greenlink.core.application.onurimapplication.dto.OnurimApplicationResult;
import com.greenlink.core.application.onurimapplication.usecase.ManageOnurimApplicationUseCase;
import com.greenlink.core.domain.admin.model.Admin;
import com.greenlink.core.domain.admin.model.AdminRole;
import com.greenlink.core.domain.admin.model.AdminStatus;
import com.greenlink.core.domain.admin.port.AdminRepository;
import com.greenlink.core.domain.company.model.CompanyType;
import com.greenlink.core.domain.onurimapplication.model.OnurimApplicationStatus;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.auth.AuthErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ShopOnurimReviewServiceTest {

    private static final Long SUPER_ID = 9L;
    private static final Long APP_ID = 50L;

    @Mock ManageOnurimApplicationUseCase manage;
    @Mock AdminRepository adminRepository;

    private ShopOnurimReviewService service;

    @BeforeEach
    void setUp() {
        service = new ShopOnurimReviewService(manage, adminRepository);
    }

    private static Admin admin(Long id, AdminRole role, AdminStatus status, String deletedAt) {
        Admin a = Admin.of(id, "admin" + id, "pw", "관리자", "010-0000-0000", null, null, status, null, deletedAt);
        a.restoreAccess(role, false);
        return a;
    }

    private void operator(Admin a) {
        given(adminRepository.findById(a.getId())).willReturn(Optional.of(a));
    }

    private void assertForbidden(Runnable call) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(AuthErrorCode.SHOP_REVIEW_OPERATOR_FORBIDDEN));
    }

    @Test
    void 슈퍼관리자는_목록_상세_승인_반려를_기존_승인_로직으로_처리한다() {
        operator(admin(SUPER_ID, AdminRole.SUPER_ADMIN, AdminStatus.ACTIVE, null));
        OnurimApplicationResult result = mock(OnurimApplicationResult.class);
        PageRequest page = PageRequest.of(0, 20);
        given(manage.list(OnurimApplicationStatus.PENDING, page)).willReturn(Page.empty());
        given(manage.get(APP_ID)).willReturn(result);
        given(manage.approve(APP_ID, CompanyType.BOTH, SUPER_ID)).willReturn(result);
        given(manage.reject(APP_ID, "서류 불일치", SUPER_ID)).willReturn(result);

        assertThat(service.list(SUPER_ID, OnurimApplicationStatus.PENDING, page)).isEmpty();
        assertThat(service.get(SUPER_ID, APP_ID)).isSameAs(result);
        assertThat(service.approve(SUPER_ID, APP_ID, CompanyType.BOTH)).isSameAs(result);
        assertThat(service.reject(SUPER_ID, APP_ID, "서류 불일치")).isSameAs(result);
        verify(manage).approve(APP_ID, CompanyType.BOTH, SUPER_ID);
        verify(manage).reject(APP_ID, "서류 불일치", SUPER_ID);
    }

    @Test
    void 파트너관리자는_거절() {
        operator(admin(2L, AdminRole.PARTNER_ADMIN, AdminStatus.ACTIVE, null));
        assertForbidden(() -> service.approve(2L, APP_ID, CompanyType.BOTH));
        assertForbidden(() -> service.list(2L, OnurimApplicationStatus.PENDING, PageRequest.of(0, 20)));
        verifyNoInteractions(manage);
    }

    @Test
    void 삭제되거나_정지된_슈퍼관리자는_거절() {
        operator(admin(3L, AdminRole.SUPER_ADMIN, AdminStatus.ACTIVE, "2026-12-01T00:00:00"));
        operator(admin(4L, AdminRole.SUPER_ADMIN, AdminStatus.INACTIVE, null));
        assertForbidden(() -> service.reject(3L, APP_ID, "사유"));
        assertForbidden(() -> service.get(4L, APP_ID));
        verifyNoInteractions(manage);
    }

    @Test
    void 없는_계정이나_operatorId_없음은_거절() {
        given(adminRepository.findById(any())).willReturn(Optional.empty());
        assertForbidden(() -> service.approve(77L, APP_ID, CompanyType.ORDERING));
        assertForbidden(() -> service.approve(null, APP_ID, CompanyType.ORDERING));
        verifyNoInteractions(manage);
    }
}
