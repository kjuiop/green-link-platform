package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.domain.admin.model.Admin;
import com.greenlink.core.domain.admin.model.AdminStatus;
import com.greenlink.core.domain.admin.port.AdminRepository;
import com.greenlink.core.domain.company.model.BusinessStatus;
import com.greenlink.core.domain.company.model.Company;
import com.greenlink.core.domain.company.model.CompanyRegion;
import com.greenlink.core.domain.company.model.CompanyStatus;
import com.greenlink.core.domain.company.model.CompanyType;
import com.greenlink.core.domain.company.port.CompanyRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.shopservice.ShopServiceErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class ShopVendorResolverTest {

    @Mock CompanyRepository companyRepository;
    @Mock AdminRepository adminRepository;
    @InjectMocks ShopVendorResolver resolver;

    private Company company(Long id, CompanyType type, CompanyStatus status, boolean display, BusinessStatus biz) {
        return Company.of(id, null, "업체" + id, "대표", "02-0000-0000", null, "서울", "", type, status, display,
                null, null, null, null, null, biz);
    }

    private Company open(Long id) {
        return company(id, CompanyType.VENDOR, CompanyStatus.ACTIVE, true, BusinessStatus.OPEN);
    }

    private Admin admin(Long id, Long companyId) {
        return Admin.of(id, "login" + id, "pw", "이름", "010", null, companyId, AdminStatus.ACTIVE, null, null);
    }

    private void stub(Company company, List<Admin> admins, List<CompanyRegion> regions) {
        given(adminRepository.findAllActiveByCompanyIdIn(anyCollection())).willReturn(admins);
        given(companyRepository.findRegionsByCompanyIdIn(anyCollection()))
                .willReturn(Map.of(company.getId(), regions));
        given(companyRepository.findAllByIdIn(anyList())).willReturn(List.of(company));
    }

    @Test
    void 자격을_갖춘_수주사는_가장_작은_활성_Admin_id로_해석된다() {
        stub(open(1L), List.of(admin(9L, 1L), admin(4L, 1L)), List.of(new CompanyRegion(1L, 1L, "서울특별시", "전체")));

        ShopVendorResolver.Vendor vendor = resolver.require(1L, "서울특별시", "강남구");

        assertThat(vendor.adminId()).isEqualTo(4L);
    }

    @Test
    void 시군구가_일치하거나_전체면_지역이_맞는다() {
        List<CompanyRegion> regions = List.of(new CompanyRegion(1L, 1L, "경기도", "성남시"));

        assertThat(ShopVendorResolver.matchesRegion(regions, "경기도", "성남시")).isTrue();
        assertThat(ShopVendorResolver.matchesRegion(regions, "경기도", "수원시")).isFalse();
        assertThat(ShopVendorResolver.matchesRegion(regions, "서울특별시", "성남시")).isFalse();
        assertThat(ShopVendorResolver.matchesRegion(regions, null, null)).isTrue();
    }

    @Test
    void 영업중지_수주사는_거절된다() {
        stub(company(1L, CompanyType.VENDOR, CompanyStatus.ACTIVE, true, BusinessStatus.CLOSED),
                List.of(admin(4L, 1L)), List.of(new CompanyRegion(1L, 1L, "서울특별시", "전체")));

        assertThatThrownBy(() -> resolver.require(1L, "서울특별시", "강남구"))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ShopServiceErrorCode.VENDOR_NOT_AVAILABLE));
    }

    @Test
    void 비노출_비활성_발주사유형_수주사는_거절된다() {
        List<Company> invalid = List.of(
                company(1L, CompanyType.VENDOR, CompanyStatus.ACTIVE, false, BusinessStatus.OPEN),
                company(1L, CompanyType.VENDOR, CompanyStatus.INACTIVE, true, BusinessStatus.OPEN),
                company(1L, CompanyType.ORDERING, CompanyStatus.ACTIVE, true, BusinessStatus.OPEN));

        for (Company c : invalid) {
            given(adminRepository.findAllActiveByCompanyIdIn(anyCollection())).willReturn(List.of(admin(4L, 1L)));
            given(companyRepository.findRegionsByCompanyIdIn(anyCollection())).willReturn(Map.of());
            given(companyRepository.findAllByIdIn(anyList())).willReturn(List.of(c));

            assertThat(resolver.findAvailable(List.of(1L))).isEmpty();
        }
    }

    @Test
    void 활성_Admin이_없으면_거절된다() {
        stub(open(1L), List.of(), List.of(new CompanyRegion(1L, 1L, "서울특별시", "전체")));

        assertThatThrownBy(() -> resolver.require(1L, "서울특별시", "강남구"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 배송_지역이_맞지_않으면_거절된다() {
        stub(open(1L), List.of(admin(4L, 1L)), List.of(new CompanyRegion(1L, 1L, "부산광역시", "전체")));

        assertThatThrownBy(() -> resolver.require(1L, "서울특별시", "강남구"))
                .isInstanceOf(BusinessException.class);
    }
}
