package com.greenlink.core.application.companyfeature.service;

import com.greenlink.core.application.companyfeature.dto.CompanyFeatureResult;
import com.greenlink.core.domain.company.model.BusinessStatus;
import com.greenlink.core.domain.company.model.Company;
import com.greenlink.core.domain.company.model.CompanyStatus;
import com.greenlink.core.domain.company.model.CompanyType;
import com.greenlink.core.domain.company.port.CompanyRepository;
import com.greenlink.core.domain.companyfeature.model.CompanyFeature;
import com.greenlink.core.domain.companyfeature.model.CompanyFeatureSetting;
import com.greenlink.core.domain.companyfeature.port.CompanyFeatureRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.companyfeature.CompanyFeatureErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class CompanyFeatureServiceTest {

    @Mock CompanyFeatureRepository featureRepository;
    @Mock CompanyRepository companyRepository;
    @InjectMocks CompanyFeatureService service;

    private Company company(Long id, CompanyType type) {
        return Company.of(id, null, "회사", "대표", "02", null, "서울", "", type,
                CompanyStatus.ACTIVE, true, null, null, null, null, null, BusinessStatus.OPEN, 3000);
    }

    @Test
    void 행이_없으면_꺼짐이다() {
        given(featureRepository.isEnabled(13L, CompanyFeature.SHOP_ORDER)).willReturn(false);

        assertThat(service.isEnabled(13L, CompanyFeature.SHOP_ORDER)).isFalse();
    }

    @Test
    void 켜진_기능은_true이고_회사_id가_null이면_false다() {
        given(featureRepository.isEnabled(13L, CompanyFeature.SHOP_ORDER)).willReturn(true);

        assertThat(service.isEnabled(13L, CompanyFeature.SHOP_ORDER)).isTrue();
        assertThat(service.isEnabled(null, CompanyFeature.SHOP_ORDER)).isFalse();
        verify(featureRepository, never()).isEnabled(null, CompanyFeature.SHOP_ORDER);
    }

    @Test
    void 목록은_모든_기능을_보여주고_저장_안_된_기능은_꺼짐이다() {
        given(companyRepository.findById(13L)).willReturn(Optional.of(company(13L, CompanyType.ORDERING)));
        given(featureRepository.findAllByCompanyId(13L)).willReturn(List.of());

        List<CompanyFeatureResult> results = service.getFeatures(13L);

        assertThat(results).containsExactly(new CompanyFeatureResult("SHOP_ORDER", "shop 대리 발주", false, true));
    }

    @Test
    void 목록은_저장된_켜짐과_회사유형별_사용가능여부를_반영한다() {
        given(companyRepository.findById(5L)).willReturn(Optional.of(company(5L, CompanyType.VENDOR)));
        given(featureRepository.findAllByCompanyId(5L))
                .willReturn(List.of(new CompanyFeatureSetting(5L, CompanyFeature.SHOP_ORDER, true)));

        List<CompanyFeatureResult> results = service.getFeatures(5L);

        assertThat(results).containsExactly(new CompanyFeatureResult("SHOP_ORDER", "shop 대리 발주", true, false));
    }

    @Test
    void 없는_회사의_목록_조회는_CFEAT_001이다() {
        given(companyRepository.findById(99L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.getFeatures(99L))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CompanyFeatureErrorCode.COMPANY_NOT_FOUND));
    }

    @Test
    void 허용된_유형이면_켤_수_있다() {
        given(companyRepository.findById(13L)).willReturn(Optional.of(company(13L, CompanyType.BOTH)));
        given(featureRepository.upsert(13L, CompanyFeature.SHOP_ORDER, true))
                .willReturn(new CompanyFeatureSetting(13L, CompanyFeature.SHOP_ORDER, true));

        CompanyFeatureResult result = service.update(13L, "SHOP_ORDER", true);

        assertThat(result).isEqualTo(new CompanyFeatureResult("SHOP_ORDER", "shop 대리 발주", true, true));
    }

    @Test
    void 허용되지_않은_유형은_켤_수_없다() {
        given(companyRepository.findById(5L)).willReturn(Optional.of(company(5L, CompanyType.VENDOR)));

        assertThatThrownBy(() -> service.update(5L, "SHOP_ORDER", true))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CompanyFeatureErrorCode.FEATURE_TYPE_NOT_ALLOWED));
        verify(featureRepository, never()).upsert(any(), any(), anyBoolean());
    }

    @Test
    void 유형이_맞지_않아도_끄는_것은_허용한다() {
        given(companyRepository.findById(5L)).willReturn(Optional.of(company(5L, CompanyType.VENDOR)));
        given(featureRepository.upsert(5L, CompanyFeature.SHOP_ORDER, false))
                .willReturn(new CompanyFeatureSetting(5L, CompanyFeature.SHOP_ORDER, false));

        CompanyFeatureResult result = service.update(5L, "SHOP_ORDER", false);

        assertThat(result.enabled()).isFalse();
        assertThat(result.available()).isFalse();
    }

    @Test
    void 알_수_없는_기능_코드는_CFEAT_002다() {
        given(companyRepository.findById(13L)).willReturn(Optional.of(company(13L, CompanyType.ORDERING)));

        assertThatThrownBy(() -> service.update(13L, "NOPE", true))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CompanyFeatureErrorCode.FEATURE_NOT_FOUND));
    }

    @Test
    void 없는_회사의_변경은_CFEAT_001이다() {
        given(companyRepository.findById(99L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(99L, "SHOP_ORDER", true))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CompanyFeatureErrorCode.COMPANY_NOT_FOUND));
    }
}
