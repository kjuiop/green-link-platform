package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.global.exception.GlobalExceptionHandler;
import com.greenlink.shop.infrastructure.config.SecurityConfig;
import com.greenlink.shop.security.ShopJwtProvider;
import com.greenlink.shopcore.application.access.dto.MyAccess;
import com.greenlink.shopcore.application.access.usecase.AccessRequestUseCase;
import com.greenlink.shopcore.application.ai.dto.AiSettingSummary;
import com.greenlink.shopcore.application.ai.dto.EventKind;
import com.greenlink.shopcore.application.ai.dto.EventReadResult;
import com.greenlink.shopcore.application.ai.dto.ReadStatus;
import com.greenlink.shopcore.application.ai.usecase.AiReadUseCase;
import com.greenlink.shopcore.application.ai.usecase.AiInterpretUseCase;
import com.greenlink.shopcore.application.ai.usecase.AiSettingUseCase;
import com.greenlink.shopcore.domain.ai.model.AiProvider;
import com.greenlink.shopcore.application.admin.usecase.ShopAdminManagementUseCase;
import com.greenlink.shopcore.application.auth.dto.ShopSession;
import com.greenlink.shopcore.application.brand.usecase.BrandManagementUseCase;
import com.greenlink.shopcore.application.admin.dto.CreateMemberCommand;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.application.auth.dto.SignupResult;
import com.greenlink.shopcore.application.auth.usecase.ShopPasswordSetupUseCase;
import com.greenlink.shopcore.application.auth.usecase.ShopSignupUseCase;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import com.greenlink.shopcore.application.auth.usecase.RefreshTokenUseCase;
import com.greenlink.shopcore.application.auth.usecase.ShopLoginUseCase;
import com.greenlink.shopcore.application.admin.usecase.CompanyOverviewUseCase;
import com.greenlink.shopcore.application.menu.usecase.GetMenusUseCase;
import com.greenlink.shopcore.application.menu.usecase.MenuManagementUseCase;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplicationStatus;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplicationView;
import com.greenlink.shopcore.application.onurim.dto.OnurimCompanyType;
import com.greenlink.shopcore.application.onurim.usecase.OnurimApplicationUseCase;
import com.greenlink.shopcore.application.salesetting.dto.SaleSettingFilter;
import com.greenlink.shopcore.application.salesetting.dto.SaleSettingPage;
import com.greenlink.shopcore.application.salesetting.dto.SyncResult;
import com.greenlink.shopcore.application.salesetting.usecase.BrandSaleSettingManagementUseCase;
import com.greenlink.shopcore.application.order.usecase.ShopOrderManagementUseCase;
import com.greenlink.shopcore.application.customer.usecase.ShopCustomerManagementUseCase;
import com.greenlink.shopcore.application.order.usecase.ShopOrderUseCase;
import com.greenlink.shopcore.application.salesetting.usecase.BrandSaleSettingQueryUseCase;
import com.greenlink.shopcore.application.salesetting.usecase.BrandSaleSettingSyncUseCase;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.auth.AccessRequestType;
import com.greenlink.shopcore.domain.auth.AccessStatus;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.auth.TokenScope;
import com.greenlink.shopcore.domain.member.model.ShopAdminStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringJUnitWebConfig(ShopSecurityRulesTest.TestConfig.class)
@TestPropertySource(properties = {
    "jwt.secret=test-secret-test-secret-test-secret-0123",
    "jwt.expiration=60000"
})
class ShopSecurityRulesTest {

    @Configuration
    @EnableWebMvc
    @Import({SecurityConfig.class, ShopJwtProvider.class, GlobalExceptionHandler.class,
        ShopAuthController.class, ShopSignupController.class, ShopPasswordSetupController.class, ClientIpResolver.class, AccessRequestController.class, MemberController.class, BrandController.class, MenuController.class, OnurimApplicationController.class,
        MenuManagementController.class, CompanyOverviewController.class,
        BrandSaleSettingController.class, ShopCustomerProductController.class, ShopCustomerOrderController.class, ShopAdminOrderController.class, ShopAdminDashboardController.class, ShopAdminLedgerController.class, ShopAdminDepositController.class, ShopAdminInvoiceController.class, InvoiceExcelWriter.class, BrandBusinessInfoController.class, ShopAdminOrderPhotoController.class, ShopAdminPrintController.class, ShopAdminOrderDocumentController.class, ShopAdminOrderEvidenceController.class, ShopAdminStatementController.class, ShopAdminOrderPointController.class,
        ShopCustomerAiController.class, ShopAdminAiSettingController.class, ShopConversationLogController.class,
        ShopCustomerPlaceController.class, ShopAdminSiteSettingController.class, ShopCustomerVendorController.class,
        ShopAdminCustomerController.class, ShopAdminCustomerContactController.class, ShopCustomerSenderController.class,
        ShopAdminConversationController.class, ShopAdminProductController.class,
        ShopCustomerPhoneVerificationController.class, ShopCustomerAuthController.class,
        ShopCustomerPaymentController.class,
        com.greenlink.shop.security.ShopMenuAuthorizationManager.class, com.greenlink.shop.security.MenuApiAccessCache.class})
    static class TestConfig {
        // 메뉴 권한(#1064): 기본은 연결된 메뉴 없음 + 미연결 허용(ALLOW_LOG) → 기존 규칙 테스트는 그대로
        @Bean com.greenlink.shopcore.domain.menu.port.ShopMenuRepository shopMenuRepository() {
            return mock(com.greenlink.shopcore.domain.menu.port.ShopMenuRepository.class);
        }
        // 관리자 현재 상태(#1066): 기본은 토큰과 같은 승인 상태
        @Bean com.greenlink.shopcore.application.access.usecase.AdminAccessStateQuery adminAccessStateQuery() {
            return mock(com.greenlink.shopcore.application.access.usecase.AdminAccessStateQuery.class);
        }
        @Bean com.greenlink.shopcore.application.sitesetting.usecase.SiteSettingQuery siteSettingQuery() {
            return mock(com.greenlink.shopcore.application.sitesetting.usecase.SiteSettingQuery.class);
        }
        @Bean java.time.Clock clock() { return java.time.Clock.systemDefaultZone(); }
        @Bean ShopLoginUseCase shopLoginUseCase() { return mock(ShopLoginUseCase.class); }
        @Bean RefreshTokenUseCase refreshTokenUseCase() { return mock(RefreshTokenUseCase.class); }
        @Bean AccessRequestUseCase accessRequestUseCase() { return mock(AccessRequestUseCase.class); }
        @Bean ShopAdminManagementUseCase shopAdminManagementUseCase() { return mock(ShopAdminManagementUseCase.class); }
        @Bean BrandManagementUseCase brandManagementUseCase() { return mock(BrandManagementUseCase.class); }
        @Bean GetMenusUseCase getMenusUseCase() { return mock(GetMenusUseCase.class); }
        @Bean MenuManagementUseCase menuManagementUseCase() { return mock(MenuManagementUseCase.class); }
        @Bean CompanyOverviewUseCase companyOverviewUseCase() { return mock(CompanyOverviewUseCase.class); }
        @Bean ShopSignupUseCase shopSignupUseCase() { return mock(ShopSignupUseCase.class); }
        @Bean ShopPasswordSetupUseCase shopPasswordSetupUseCase() { return mock(ShopPasswordSetupUseCase.class); }
        @Bean OnurimApplicationUseCase onurimApplicationUseCase() { return mock(OnurimApplicationUseCase.class); }
        @Bean BrandSaleSettingManagementUseCase saleSettingManagementUseCase() { return mock(BrandSaleSettingManagementUseCase.class); }
        @Bean BrandSaleSettingSyncUseCase saleSettingSyncUseCase() { return mock(BrandSaleSettingSyncUseCase.class); }
        @Bean BrandSaleSettingQueryUseCase saleSettingQueryUseCase() { return mock(BrandSaleSettingQueryUseCase.class); }
        @Bean ShopOrderUseCase shopOrderUseCase() { return mock(ShopOrderUseCase.class); }
        @Bean ShopOrderManagementUseCase shopOrderManagementUseCase() { return mock(ShopOrderManagementUseCase.class); }
        @Bean ShopCustomerManagementUseCase shopCustomerManagementUseCase() { return mock(ShopCustomerManagementUseCase.class); }
        @Bean com.greenlink.shopcore.application.customer.usecase.ShopCustomerContactUseCase shopCustomerContactUseCase() {
            return mock(com.greenlink.shopcore.application.customer.usecase.ShopCustomerContactUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.customer.importing.CustomerImportUseCase customerImportUseCase() {
            return mock(com.greenlink.shopcore.application.customer.importing.CustomerImportUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.customer.usecase.ShopCustomerExtrasUseCase shopCustomerExtrasUseCase() {
            return mock(com.greenlink.shopcore.application.customer.usecase.ShopCustomerExtrasUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.customerauth.usecase.MemberSenderUseCase memberSenderUseCase() {
            return mock(com.greenlink.shopcore.application.customerauth.usecase.MemberSenderUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.ownproduct.usecase.OwnProductManagementUseCase ownProductManagementUseCase() {
            return mock(com.greenlink.shopcore.application.ownproduct.usecase.OwnProductManagementUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.ownproduct.port.ProductPhotoStorage productPhotoStorage() {
            return new com.greenlink.shopcore.application.ownproduct.port.ProductPhotoStorage() {
                @Override public String store(Long brandId, byte[] content) { throw new UnsupportedOperationException(); }
                @Override public void delete(String key) { throw new UnsupportedOperationException(); }
                @Override public String urlOf(String key) { return key == null ? null : "https://cdn.test/" + key; }
            };
        }
        @Bean com.greenlink.shopcore.application.point.usecase.CustomerPointUseCase customerPointUseCase() {
            return mock(com.greenlink.shopcore.application.point.usecase.CustomerPointUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.point.usecase.ShopPointManagementUseCase shopPointManagementUseCase() {
            return mock(com.greenlink.shopcore.application.point.usecase.ShopPointManagementUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.conversation.usecase.ConversationLogQueryUseCase conversationLogQueryUseCase() {
            return mock(com.greenlink.shopcore.application.conversation.usecase.ConversationLogQueryUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.deposit.usecase.ShopInvoiceUseCase shopInvoiceUseCase() {
            return mock(com.greenlink.shopcore.application.deposit.usecase.ShopInvoiceUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.print.usecase.ShopPrintUseCase shopPrintUseCase() {
            return mock(com.greenlink.shopcore.application.print.usecase.ShopPrintUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.document.usecase.ShopOrderDocumentUseCase shopOrderDocumentUseCase() {
            return mock(com.greenlink.shopcore.application.document.usecase.ShopOrderDocumentUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.order.usecase.ShopOrderPhotoUseCase shopOrderPhotoUseCase() {
            return mock(com.greenlink.shopcore.application.order.usecase.ShopOrderPhotoUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.brand.usecase.BrandBusinessInfoUseCase brandBusinessInfoUseCase() {
            return mock(com.greenlink.shopcore.application.brand.usecase.BrandBusinessInfoUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.deposit.usecase.ShopDepositUseCase shopDepositUseCase() {
            return mock(com.greenlink.shopcore.application.deposit.usecase.ShopDepositUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.ledger.usecase.ShopLedgerUseCase shopLedgerUseCase() {
            return mock(com.greenlink.shopcore.application.ledger.usecase.ShopLedgerUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.order.usecase.ShopDashboardUseCase shopDashboardUseCase() {
            return mock(com.greenlink.shopcore.application.order.usecase.ShopDashboardUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.order.usecase.ShopOrderReassignUseCase shopOrderReassignUseCase() {
            return mock(com.greenlink.shopcore.application.order.usecase.ShopOrderReassignUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.order.usecase.ShopOrderIntakeUseCase shopOrderIntakeUseCase() {
            return mock(com.greenlink.shopcore.application.order.usecase.ShopOrderIntakeUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.order.usecase.ShopOrderIntakeLookupUseCase shopOrderIntakeLookupUseCase() {
            return mock(com.greenlink.shopcore.application.order.usecase.ShopOrderIntakeLookupUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.order.usecase.ShopOrderReviseUseCase shopOrderReviseUseCase() {
            return mock(com.greenlink.shopcore.application.order.usecase.ShopOrderReviseUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.order.usecase.ShopOrderDispatchUseCase shopOrderDispatchUseCase() {
            return mock(com.greenlink.shopcore.application.order.usecase.ShopOrderDispatchUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.order.usecase.ShopOrderDeliveryChangeUseCase shopOrderDeliveryChangeUseCase() {
            return mock(com.greenlink.shopcore.application.order.usecase.ShopOrderDeliveryChangeUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.evidence.usecase.ShopOrderEvidenceUseCase shopOrderEvidenceUseCase() {
            return mock(com.greenlink.shopcore.application.evidence.usecase.ShopOrderEvidenceUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.point.usecase.ShopPointRateUseCase shopPointRateUseCase() {
            return mock(com.greenlink.shopcore.application.point.usecase.ShopPointRateUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.statement.usecase.ShopStatementUseCase shopStatementUseCase() {
            return mock(com.greenlink.shopcore.application.statement.usecase.ShopStatementUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.order.usecase.ShopOrderStatusChangeUseCase shopOrderStatusChangeUseCase() {
            return mock(com.greenlink.shopcore.application.order.usecase.ShopOrderStatusChangeUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.order.usecase.ShopOrderCheckUseCase shopOrderCheckUseCase() {
            return mock(com.greenlink.shopcore.application.order.usecase.ShopOrderCheckUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.order.usecase.ShopOrderHandOffUseCase shopOrderHandOffUseCase() {
            return mock(com.greenlink.shopcore.application.order.usecase.ShopOrderHandOffUseCase.class);
        }
        @Bean AiReadUseCase aiReadUseCase() { return mock(AiReadUseCase.class); }
        @Bean AiInterpretUseCase aiInterpretUseCase() { return mock(AiInterpretUseCase.class); }
        @Bean AiSettingUseCase aiSettingUseCase() { return mock(AiSettingUseCase.class); }
        @Bean com.greenlink.shopcore.application.conversation.usecase.ConversationLogUseCase conversationLogUseCase() {
            return mock(com.greenlink.shopcore.application.conversation.usecase.ConversationLogUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.sitesetting.usecase.SiteSettingUseCase siteSettingUseCase() {
            return mock(com.greenlink.shopcore.application.sitesetting.usecase.SiteSettingUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.vendor.usecase.CustomerVendorQueryUseCase customerVendorQueryUseCase() {
            return mock(com.greenlink.shopcore.application.vendor.usecase.CustomerVendorQueryUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.place.usecase.PlaceSearchUseCase placeSearchUseCase() {
            return mock(com.greenlink.shopcore.application.place.usecase.PlaceSearchUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.customerauth.usecase.CustomerAccountUseCase customerAccountUseCase() {
            return mock(com.greenlink.shopcore.application.customerauth.usecase.CustomerAccountUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.payment.usecase.ShopPaymentUseCase shopPaymentUseCase() {
            return mock(com.greenlink.shopcore.application.payment.usecase.ShopPaymentUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.customerauth.usecase.CustomerKakaoAuthUseCase customerKakaoAuthUseCase() {
            return mock(com.greenlink.shopcore.application.customerauth.usecase.CustomerKakaoAuthUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.customerauth.usecase.CustomerAuthUseCase customerAuthUseCase() {
            return mock(com.greenlink.shopcore.application.customerauth.usecase.CustomerAuthUseCase.class);
        }
        @Bean com.greenlink.shopcore.application.phoneverification.usecase.PhoneVerificationUseCase phoneVerificationUseCase() {
            return mock(com.greenlink.shopcore.application.phoneverification.usecase.PhoneVerificationUseCase.class);
        }
    }

    @Autowired WebApplicationContext context;
    @Autowired FilterChainProxy springSecurityFilterChain;
    @Autowired ShopJwtProvider jwt;
    @Autowired ShopLoginUseCase loginUseCase;
    @Autowired RefreshTokenUseCase refreshUseCase;
    @Autowired AccessRequestUseCase accessRequestUseCase;
    @Autowired ShopAdminManagementUseCase managementUseCase;
    @Autowired BrandManagementUseCase brandUseCase;
    @Autowired GetMenusUseCase menusUseCase;
    @Autowired MenuManagementUseCase menuManagementUseCase;
    @Autowired CompanyOverviewUseCase companyOverviewUseCase;
    @Autowired ShopSignupUseCase signupUseCase;
    @Autowired ShopPasswordSetupUseCase passwordSetupUseCase;
    @Autowired OnurimApplicationUseCase onurimUseCase;
    @Autowired BrandSaleSettingManagementUseCase saleSettingManagementUseCase;
    @Autowired BrandSaleSettingSyncUseCase saleSettingSyncUseCase;
    @Autowired BrandSaleSettingQueryUseCase saleSettingQueryUseCase;
    @Autowired ShopOrderUseCase orderUseCase;
    @Autowired ShopOrderManagementUseCase orderManagementUseCase;
    @Autowired ShopCustomerManagementUseCase customerUseCase;
    @Autowired com.greenlink.shopcore.application.customer.usecase.ShopCustomerContactUseCase contactUseCase;
    @Autowired com.greenlink.shopcore.application.customerauth.usecase.MemberSenderUseCase memberSenderUseCase;
    @Autowired com.greenlink.shopcore.application.point.usecase.CustomerPointUseCase customerPointUseCase;
    @Autowired com.greenlink.shopcore.application.point.usecase.ShopPointManagementUseCase pointManagementUseCase;
    @Autowired com.greenlink.shopcore.application.conversation.usecase.ConversationLogQueryUseCase conversationQueryUseCase;
    @Autowired com.greenlink.shopcore.application.order.usecase.ShopDashboardUseCase dashboardUseCase;
    @Autowired com.greenlink.shopcore.application.ledger.usecase.ShopLedgerUseCase ledgerUseCase;
    @Autowired com.greenlink.shopcore.application.deposit.usecase.ShopDepositUseCase depositUseCase;
    @Autowired com.greenlink.shopcore.application.deposit.usecase.ShopInvoiceUseCase invoiceUseCase;
    @Autowired com.greenlink.shopcore.application.brand.usecase.BrandBusinessInfoUseCase businessInfoUseCase;
    @Autowired com.greenlink.shopcore.application.order.usecase.ShopOrderPhotoUseCase orderPhotoUseCase;
    @Autowired com.greenlink.shopcore.application.print.usecase.ShopPrintUseCase printUseCase;
    @Autowired com.greenlink.shopcore.application.document.usecase.ShopOrderDocumentUseCase documentUseCase;
    @Autowired com.greenlink.shopcore.application.order.usecase.ShopOrderHandOffUseCase handOffUseCase;
    @Autowired AiReadUseCase aiReadUseCase;
    @Autowired AiInterpretUseCase aiInterpretUseCase;
    @Autowired com.greenlink.shopcore.application.conversation.usecase.ConversationLogUseCase conversationLogUseCase;
    @Autowired com.greenlink.shopcore.application.place.usecase.PlaceSearchUseCase placeSearchUseCase;
    @Autowired com.greenlink.shopcore.application.phoneverification.usecase.PhoneVerificationUseCase phoneVerificationUseCase;
    @Autowired com.greenlink.shopcore.application.customerauth.usecase.CustomerAuthUseCase customerAuthUseCase;
    @Autowired com.greenlink.shopcore.application.customerauth.usecase.CustomerKakaoAuthUseCase kakaoAuthUseCase;
    @Autowired com.greenlink.shopcore.application.payment.usecase.ShopPaymentUseCase paymentUseCase;
    @Autowired com.greenlink.shopcore.application.customerauth.usecase.CustomerAccountUseCase accountUseCase;
    @Autowired com.greenlink.shopcore.application.vendor.usecase.CustomerVendorQueryUseCase customerVendorQueryUseCase;
    @Autowired com.greenlink.shopcore.application.sitesetting.usecase.SiteSettingUseCase siteSettingUseCase;
    @Autowired AiSettingUseCase aiSettingUseCase;
    @Autowired com.greenlink.shopcore.domain.menu.port.ShopMenuRepository shopMenuRepository;
    @Autowired com.greenlink.shopcore.application.sitesetting.usecase.SiteSettingQuery siteSettingQuery;
    @Autowired com.greenlink.shop.security.MenuApiAccessCache menuApiAccessCache;
    @Autowired com.greenlink.shopcore.application.access.usecase.AdminAccessStateQuery adminAccessState;
    @Autowired com.greenlink.shopcore.application.order.usecase.ShopOrderIntakeUseCase intakeUseCase;
    @Autowired com.greenlink.shopcore.application.order.usecase.ShopOrderCheckUseCase orderCheckUseCase;
    @Autowired com.greenlink.shopcore.application.order.usecase.ShopOrderStatusChangeUseCase statusChangeUseCase;
    @Autowired com.greenlink.shopcore.application.order.usecase.ShopOrderReviseUseCase reviseUseCase;
    @Autowired com.greenlink.shopcore.application.order.usecase.ShopOrderDispatchUseCase dispatchUseCase;
    @Autowired com.greenlink.shopcore.application.order.usecase.ShopOrderDeliveryChangeUseCase deliveryChangeUseCase;
    @Autowired com.greenlink.shopcore.application.evidence.usecase.ShopOrderEvidenceUseCase evidenceUseCase;
    @Autowired com.greenlink.shopcore.application.statement.usecase.ShopStatementUseCase statementUseCase;
    @Autowired com.greenlink.shopcore.application.point.usecase.ShopPointRateUseCase pointRateUseCase;
    @Autowired com.greenlink.shopcore.application.order.usecase.ShopOrderIntakeLookupUseCase intakeLookupUseCase;
    @Autowired com.greenlink.shopcore.application.ownproduct.usecase.OwnProductManagementUseCase ownProductUseCase;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(springSecurityFilterChain).build();
        org.mockito.Mockito.reset(signupUseCase, managementUseCase, brandUseCase, passwordSetupUseCase, onurimUseCase,
            menuManagementUseCase, companyOverviewUseCase, saleSettingManagementUseCase, saleSettingSyncUseCase,
            saleSettingQueryUseCase, orderUseCase, orderManagementUseCase, aiReadUseCase, aiInterpretUseCase, aiSettingUseCase,
            conversationLogUseCase, placeSearchUseCase, siteSettingUseCase, customerVendorQueryUseCase, handOffUseCase, customerUseCase, conversationQueryUseCase,
            phoneVerificationUseCase, customerAuthUseCase, kakaoAuthUseCase, accountUseCase, paymentUseCase);
        org.mockito.Mockito.reset(shopMenuRepository, siteSettingQuery, adminAccessState, intakeUseCase, ownProductUseCase,
            intakeLookupUseCase, contactUseCase, memberSenderUseCase);
        adminState(5L, ShopRole.PARTNER_ADMIN, ShopAdminStatus.APPROVED);
        adminState(6L, ShopRole.BRAND_ADMIN, ShopAdminStatus.APPROVED);
        when(shopMenuRepository.findAll()).thenReturn(List.of());
        when(siteSettingQuery.value(any())).thenReturn(java.util.Optional.empty());
        menuApiAccessCache.onMenusChanged(new com.greenlink.shopcore.application.menu.dto.ShopMenusChangedEvent());
        when(menusUseCase.getMenus(any())).thenReturn(List.of());
        when(managementUseCase.list(any(), any(), any())).thenReturn(List.of());
        when(brandUseCase.list(any(), any())).thenReturn(List.of());
        when(menuManagementUseCase.list()).thenReturn(List.of());
        when(companyOverviewUseCase.list(any())).thenReturn(List.of());
        when(accessRequestUseCase.getMyAccess(anyLong(), anyBoolean()))
            .thenReturn(new MyAccess(AccessStatus.PENDING, null, AccessRequestType.COMPANY, ShopRole.PARTNER_ADMIN, java.util.Set.of()));
        when(accessRequestUseCase.apply(anyLong(), anyBoolean(), any(), any()))
            .thenReturn(new MyAccess(AccessStatus.PENDING, null, AccessRequestType.COMPANY, ShopRole.PARTNER_ADMIN, java.util.Set.of()));
        when(refreshUseCase.refresh(anyLong())).thenReturn(
            new ShopSession("t", "shop01", "홍길동", 7L, "업체", ShopRole.PARTNER_ADMIN, AccessStatus.APPROVED));
        when(loginUseCase.login(anyString(), anyString())).thenReturn(
            new ShopSession("t", "shop01", "홍길동", 7L, "업체", null, AccessStatus.NONE));
    }

    private static final String SIGNUP_BODY = "{\"loginId\":\"shop01\",\"password\":\"Passw0rd!\",\"name\":\"홍길동\","
        + "\"phone\":\"010-1234-5678\",\"businessNo\":\"123-45-67890\",\"companyName\":\"꽃집\"}";

    private String limited() { return "Bearer " + jwt.issue(5L, 7L, null, TokenScope.LIMITED); }
    private String partnerAdmin() { return "Bearer " + jwt.issue(5L, 7L, ShopRole.PARTNER_ADMIN, TokenScope.FULL); }
    private String brandAdmin() { return "Bearer " + jwt.issue(6L, 7L, ShopRole.BRAND_ADMIN, TokenScope.FULL); }
    private String superAdmin() { return "Bearer " + jwt.issue(1L, null, ShopRole.SUPER_ADMIN, TokenScope.FULL); }

    @Test
    void 로그인과_ping은_토큰없이_가능하다() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginId\":\"shop01\",\"password\":\"pw\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessStatus").value("NONE"))
            .andExpect(jsonPath("$.role").isEmpty())
            .andExpect(jsonPath("$.companyId").value(7));
    }

    @Test
    void 토큰이_없으면_보호된_API는_401_JSON() throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("SHOP_AUTH_401"));
        mvc.perform(get("/api/menus")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/refresh")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/members")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands")).andExpect(status().isUnauthorized());
    }

    @Test
    void 잘못된_토큰은_401() throws Exception {
        mvc.perform(get("/api/me").header("Authorization", "Bearer garbage")).andExpect(status().isUnauthorized());
    }

    @Test
    void LIMITED는_me_신청_갱신만_가능하다() throws Exception {
        mvc.perform(get("/api/me").header("Authorization", limited()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.accessStatus").value("PENDING"));
        mvc.perform(post("/api/access-requests").header("Authorization", limited())).andExpect(status().isOk());
        mvc.perform(get("/api/access-requests/brands").header("Authorization", limited())).andExpect(status().isOk());
        mvc.perform(get("/api/access-requests/brands")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/refresh").header("Authorization", limited())).andExpect(status().isOk());
        verify(refreshUseCase).refresh(5L);
    }

    @Test
    void LIMITED는_메뉴와_멤버_브랜드_API가_403() throws Exception {
        mvc.perform(get("/api/menus").header("Authorization", limited()))
            .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("SHOP_AUTH_403"));
        mvc.perform(get("/api/members").header("Authorization", limited())).andExpect(status().isForbidden());
        mvc.perform(post("/api/members/1/approve").header("Authorization", limited()))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/brands").header("Authorization", limited())).andExpect(status().isForbidden());
        mvc.perform(delete("/api/members/1").header("Authorization", limited())).andExpect(status().isForbidden());
        verifyNoInteractions(managementUseCase, brandUseCase);
    }

    @Test
    void FULL_토큰은_메뉴와_멤버_브랜드_API에_진입하고_권한_판단은_서비스에_맡긴다() throws Exception {
        mvc.perform(get("/api/menus").header("Authorization", partnerAdmin())).andExpect(status().isOk());
        mvc.perform(get("/api/members").header("Authorization", partnerAdmin())).andExpect(status().isOk());
        mvc.perform(get("/api/brands").header("Authorization", brandAdmin())).andExpect(status().isOk());
        verify(managementUseCase).list(new ManagementActor(5L, 7L, ShopRole.PARTNER_ADMIN), null, null);
        verify(brandUseCase).list(new ManagementActor(6L, 7L, ShopRole.BRAND_ADMIN), null);
    }

    @Test
    void 서비스가_거부하면_403_코드가_그대로_내려간다() throws Exception {
        doThrow(new ShopBusinessException(ShopErrorCode.ACCESS_MANAGE_FORBIDDEN))
            .when(managementUseCase).approve(any(), anyLong(), any(), any());

        mvc.perform(post("/api/members/1/approve").header("Authorization", brandAdmin()))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("SHOP_ACCESS_012"));
    }

    @Test
    void 이전_관리자_경로는_더_이상_열려있지_않다() throws Exception {
        mvc.perform(get("/api/admin/shop-admins").header("Authorization", partnerAdmin()))
            .andExpect(status().isForbidden());
    }

    @Test
    void SUPER_ADMIN_멤버_API_호출은_토큰으로_만든_행위자와_함께_전달된다() throws Exception {
        ManagementActor superActor = new ManagementActor(1L, null, ShopRole.SUPER_ADMIN);

        mvc.perform(get("/api/members").header("Authorization", superAdmin())).andExpect(status().isOk());
        mvc.perform(post("/api/members/9/approve").header("Authorization", superAdmin()))
            .andExpect(status().isNoContent());
        mvc.perform(post("/api/members/9/reject").header("Authorization", superAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"서류 미비\"}"))
            .andExpect(status().isNoContent());

        verify(managementUseCase).list(superActor, null, null);
        verify(managementUseCase).approve(superActor, 9L, null, null);
        verify(managementUseCase).reject(superActor, 9L, "서류 미비");
    }

    @Test
    void 목록_상태_필터가_전달된다() throws Exception {
        mvc.perform(get("/api/members?status=PENDING").header("Authorization", superAdmin()))
            .andExpect(status().isOk());
        verify(managementUseCase).list(new ManagementActor(1L, null, ShopRole.SUPER_ADMIN), ShopAdminStatus.PENDING, null);
        mvc.perform(get("/api/members?companyId=8").header("Authorization", superAdmin())).andExpect(status().isOk());
        verify(managementUseCase).list(new ManagementActor(1L, null, ShopRole.SUPER_ADMIN), null, 8L);
    }

    @Test
    void 거절_사유가_비어있으면_400() throws Exception {
        mvc.perform(post("/api/members/9/reject").header("Authorization", superAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\" \"}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void SUPER_ADMIN_토큰의_me는_superAdmin으로_전달된다() throws Exception {
        mvc.perform(get("/api/me").header("Authorization", superAdmin())).andExpect(status().isOk());
        verify(accessRequestUseCase).getMyAccess(1L, true);
    }

    @Test
    void 가입과_사업자번호_조회는_토큰없이_가능하다() throws Exception {
        when(signupUseCase.signup(any(), anyString())).thenReturn(new SignupResult(10L, true));
        when(signupUseCase.businessNoExists(anyString(), anyString())).thenReturn(true);

        mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(SIGNUP_BODY))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.founder").value(true));
        mvc.perform(get("/api/auth/business-numbers/123-45-67890/exists"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.exists").value(true));
    }

    @Test
    void 가입_입력이_규칙에_맞지_않으면_400이고_서비스를_호출하지_않는다() throws Exception {
        mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                .content(SIGNUP_BODY.replace("Passw0rd!", "short")))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                .content(SIGNUP_BODY.replace("shop01", "a b")))
            .andExpect(status().isBadRequest());
        verify(signupUseCase, never()).signup(any(), anyString());
    }

    @Test
    void 한도_초과는_429로_매핑된다() throws Exception {
        when(signupUseCase.signup(any(), anyString()))
            .thenThrow(new ShopBusinessException(ShopErrorCode.SIGNUP_RATE_LIMITED));

        mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(SIGNUP_BODY))
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.code").value("SHOP_SIGNUP_001"));
    }

    @Test
    void 시크릿이_없으면_X_Shop_Client_Ip를_믿지_않고_원격_주소를_쓴다() throws Exception {
        when(signupUseCase.signup(any(), anyString())).thenReturn(new SignupResult(10L, true));

        mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(SIGNUP_BODY)
            .header("X-Shop-Client-Ip", "9.9.9.9").header("X-Shop-Proxy-Secret", "anything"));

        verify(signupUseCase).signup(any(), org.mockito.ArgumentMatchers.eq("127.0.0.1"));
    }

    @Test
    void 승인_요청_본문의_역할과_브랜드가_유스케이스로_전달된다() throws Exception {
        mvc.perform(post("/api/members/9/approve").header("Authorization", partnerAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"BRAND_ADMIN\",\"brandIds\":[3,4]}"))
            .andExpect(status().isNoContent());
        verify(managementUseCase).approve(new ManagementActor(5L, 7L, ShopRole.PARTNER_ADMIN), 9L,
            ShopRole.BRAND_ADMIN, Set.of(3L, 4L));
    }

    @Test
    void 알_수_없는_역할로_승인하면_400() throws Exception {
        mvc.perform(post("/api/members/9/approve").header("Authorization", superAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"NOPE\"}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void 역할_변경은_본문의_역할이_필수다() throws Exception {
        mvc.perform(patch("/api/members/9/role").header("Authorization", superAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/members/9/role").header("Authorization", superAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"PARTNER_ADMIN\"}"))
            .andExpect(status().isNoContent());
        verify(managementUseCase).changeRole(new ManagementActor(1L, null, ShopRole.SUPER_ADMIN), 9L,
            ShopRole.PARTNER_ADMIN);
    }

    @Test
    void 브랜드_배정은_브랜드_목록이_필수이고_빈_목록은_허용된다() throws Exception {
        mvc.perform(put("/api/members/9/brands").header("Authorization", partnerAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest());
        mvc.perform(put("/api/members/9/brands").header("Authorization", partnerAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"brandIds\":[]}"))
            .andExpect(status().isNoContent());
        verify(managementUseCase).assignBrands(new ManagementActor(5L, 7L, ShopRole.PARTNER_ADMIN), 9L, Set.of());
    }

    @Test
    void 멤버_제거는_행위자와_함께_전달된다() throws Exception {
        mvc.perform(delete("/api/members/9").header("Authorization", partnerAdmin()))
            .andExpect(status().isNoContent());
        verify(managementUseCase).remove(new ManagementActor(5L, 7L, ShopRole.PARTNER_ADMIN), 9L);
    }

    @Test
    void 브랜드_생성은_201과_본문을_돌려주고_행위자와_회사_ID를_전달한다() throws Exception {
        when(brandUseCase.create(any(), any(), anyString())).thenReturn(ShopBrand.of(30L, 7L, "새 브랜드", null));

        mvc.perform(post("/api/brands").header("Authorization", partnerAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"새 브랜드\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(30))
            .andExpect(jsonPath("$.companyId").value(7))
            .andExpect(jsonPath("$.name").value("새 브랜드"));
        mvc.perform(post("/api/brands").header("Authorization", superAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"새 브랜드\",\"companyId\":8}"));

        verify(brandUseCase).create(new ManagementActor(5L, 7L, ShopRole.PARTNER_ADMIN), null, "새 브랜드");
        verify(brandUseCase).create(new ManagementActor(1L, null, ShopRole.SUPER_ADMIN), 8L, "새 브랜드");
    }

    @Test
    void 브랜드_이름이_비었거나_100자를_넘으면_400이고_서비스를_호출하지_않는다() throws Exception {
        mvc.perform(post("/api/brands").header("Authorization", partnerAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\" \"}"))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/api/brands").header("Authorization", partnerAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"" + "가".repeat(101) + "\"}"))
            .andExpect(status().isBadRequest());
        verify(brandUseCase, never()).create(any(), any(), anyString());
    }

    @Test
    void 브랜드_이름_변경과_삭제가_전달된다() throws Exception {
        when(brandUseCase.rename(any(), anyLong(), anyString())).thenReturn(ShopBrand.of(30L, 7L, "변경", null));

        mvc.perform(patch("/api/brands/30").header("Authorization", partnerAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"변경\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("변경"));
        mvc.perform(delete("/api/brands/30").header("Authorization", partnerAdmin()))
            .andExpect(status().isNoContent());

        ManagementActor actor = new ManagementActor(5L, 7L, ShopRole.PARTNER_ADMIN);
        verify(brandUseCase).rename(actor, 30L, "변경");
        verify(brandUseCase).delete(actor, 30L);
    }

    @Test
    void 접근_신청_본문의_요청_역할이_전달되고_본문이_없어도_된다() throws Exception {
        mvc.perform(post("/api/access-requests").header("Authorization", partnerAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"requestedRole\":\"BRAND_ADMIN\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.requestType").value("COMPANY"))
            .andExpect(jsonPath("$.requestedRole").value("PARTNER_ADMIN"));
        mvc.perform(post("/api/access-requests").header("Authorization", partnerAdmin()))
            .andExpect(status().isOk());
    }

    private static final String CREATE_BODY = "{\"loginId\":\"brand01\",\"name\":\"홍길동\",\"phone\":\"010-1234-5678\","
        + "\"role\":\"BRAND_ADMIN\",\"brandIds\":[3]}";

    @Test
    void 비밀번호_최초_설정은_토큰없이_가능하고_204() throws Exception {
        mvc.perform(post("/api/auth/password-setup").contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginId\":\"brand01\",\"phone\":\"010-1234-5678\",\"newPassword\":\"Passw0rd!\"}"))
            .andExpect(status().isNoContent());
        verify(passwordSetupUseCase).setup("brand01", "010-1234-5678", "Passw0rd!", "127.0.0.1");
    }

    @Test
    void 비밀번호_설정_입력이_규칙에_맞지_않으면_400이고_서비스를_호출하지_않는다() throws Exception {
        mvc.perform(post("/api/auth/password-setup").contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginId\":\"brand01\",\"phone\":\"010-1234-5678\",\"newPassword\":\"short\"}"))
            .andExpect(status().isBadRequest());
        verify(passwordSetupUseCase, never()).setup(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void 관리자_계정_생성은_FULL_토큰이_필요하고_행위자와_함께_전달된다() throws Exception {
        when(managementUseCase.create(any(), any())).thenReturn(88L);

        mvc.perform(post("/api/members").contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/members").header("Authorization", limited())
                .contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
            .andExpect(status().isForbidden());
        verifyNoInteractions(managementUseCase);

        mvc.perform(post("/api/members").header("Authorization", partnerAdmin())
                .contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(88));
        verify(managementUseCase).create(new ManagementActor(5L, 7L, ShopRole.PARTNER_ADMIN),
            new CreateMemberCommand("brand01", "홍길동", "010-1234-5678", null, ShopRole.BRAND_ADMIN, null, Set.of(3L)));
    }

    @Test
    void 관리자_계정_생성_입력이_규칙에_맞지_않으면_400이다() throws Exception {
        mvc.perform(post("/api/members").header("Authorization", partnerAdmin())
                .contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY.replace("brand01", "a b")))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/api/members").header("Authorization", partnerAdmin())
                .contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY.replace("010-1234-5678", "abc")))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/api/members").header("Authorization", partnerAdmin())
                .contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY.replace("\"role\":\"BRAND_ADMIN\",", "")))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(managementUseCase);
    }

    @Test
    void 브랜드_관리자의_계정_생성은_서비스가_거부한_403이_내려간다() throws Exception {
        when(managementUseCase.create(any(), any()))
            .thenThrow(new ShopBusinessException(ShopErrorCode.ACCESS_MANAGE_FORBIDDEN));

        mvc.perform(post("/api/members").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("SHOP_ACCESS_012"));
    }

    @Test
    void 비밀번호_설정_재발급은_FULL_토큰이_필요하고_행위자와_함께_전달된다() throws Exception {
        mvc.perform(post("/api/members/9/password-setup/reissue")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/members/9/password-setup/reissue").header("Authorization", limited()))
            .andExpect(status().isForbidden());
        verifyNoInteractions(managementUseCase);

        mvc.perform(post("/api/members/9/password-setup/reissue").header("Authorization", partnerAdmin()))
            .andExpect(status().isNoContent());
        verify(managementUseCase).reissuePasswordSetup(new ManagementActor(5L, 7L, ShopRole.PARTNER_ADMIN), 9L);
    }

    private static final String ONURIM_BODY = "{\"desiredType\":\"ORDERING\",\"companyPhone\":\"02-111-2222\","
        + "\"address\":\"서울시 강남구\"}";

    private static org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder onurimApply(
            String authorization, String json, org.springframework.mock.web.MockMultipartFile... files) {
        var builder = multipart("/api/onurim-application").header("Authorization", authorization)
            .file(new org.springframework.mock.web.MockMultipartFile(
                "data", "", MediaType.APPLICATION_JSON_VALUE, json.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        for (var file : files) {
            builder.file(file);
        }
        return builder;
    }

    @Test
    void 온우림_신청_API는_토큰이_없으면_401_LIMITED는_403() throws Exception {
        mvc.perform(get("/api/onurim-application")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/onurim-application").header("Authorization", limited())).andExpect(status().isForbidden());
        mvc.perform(onurimApply(limited(), ONURIM_BODY))
            .andExpect(status().isForbidden());
        verifyNoInteractions(onurimUseCase);
    }

    @Test
    void 온우림_신청은_토큰으로_만든_행위자와_함께_전달된다() throws Exception {
        ManagementActor actor = new ManagementActor(5L, 7L, ShopRole.PARTNER_ADMIN);
        when(onurimUseCase.apply(any(), any())).thenReturn(new OnurimApplicationView(
            3L, OnurimApplicationStatus.PENDING, OnurimCompanyType.ORDERING, null, null, null, null));

        mvc.perform(onurimApply(partnerAdmin(), ONURIM_BODY))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.desiredType").value("ORDERING"));

        verify(onurimUseCase).apply(org.mockito.ArgumentMatchers.eq(actor), any());
    }

    @Test
    void 온우림_신청의_서류_파트는_명령으로_변환되어_전달된다() throws Exception {
        when(onurimUseCase.apply(any(), any())).thenReturn(new OnurimApplicationView(
            3L, OnurimApplicationStatus.PENDING, OnurimCompanyType.ORDERING, null, null, null, null));
        var biz = new org.springframework.mock.web.MockMultipartFile("businessDoc", "biz.png", "image/png", new byte[]{1, 2});
        var empty = new org.springframework.mock.web.MockMultipartFile("bankDoc", "", "application/octet-stream", new byte[0]);

        mvc.perform(onurimApply(partnerAdmin(), ONURIM_BODY, biz, empty)).andExpect(status().isCreated());

        var captor = org.mockito.ArgumentCaptor.forClass(com.greenlink.shopcore.application.onurim.dto.OnurimApplyCommand.class);
        verify(onurimUseCase).apply(any(), captor.capture());
        org.assertj.core.api.Assertions.assertThat(captor.getValue().businessDoc().fileName()).isEqualTo("biz.png");
        org.assertj.core.api.Assertions.assertThat(captor.getValue().businessDoc().contentType()).isEqualTo("image/png");
        org.assertj.core.api.Assertions.assertThat(captor.getValue().businessDoc().content()).containsExactly(1, 2);
        org.assertj.core.api.Assertions.assertThat(captor.getValue().bankDoc()).isNull();
    }

    @Test
    void 온우림_신청은_data_파트가_없으면_400() throws Exception {
        mvc.perform(multipart("/api/onurim-application").header("Authorization", partnerAdmin())
                .file(new org.springframework.mock.web.MockMultipartFile("businessDoc", "biz.png", "image/png", new byte[]{1})))
            .andExpect(status().isBadRequest());
        verify(onurimUseCase, never()).apply(any(), any());
    }

    @Test
    void 서류_필요_여부_API는_토큰이_필요하고_결과를_돌려준다() throws Exception {
        mvc.perform(get("/api/onurim-application/documents")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/onurim-application/documents").header("Authorization", limited()))
            .andExpect(status().isForbidden());

        when(onurimUseCase.getDocumentRequirement(any()))
            .thenReturn(new com.greenlink.shopcore.application.onurim.dto.OnurimDocumentRequirement(true, false));
        mvc.perform(get("/api/onurim-application/documents").header("Authorization", partnerAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.needsBusinessReg").value(true))
            .andExpect(jsonPath("$.needsBankBook").value(false));
    }

    @Test
    void 온우림_신청_입력이_규칙에_맞지_않으면_400이고_서비스를_호출하지_않는다() throws Exception {
        mvc.perform(onurimApply(partnerAdmin(), ONURIM_BODY.replace("02-111-2222", " ")))
            .andExpect(status().isBadRequest());
        mvc.perform(onurimApply(partnerAdmin(), ONURIM_BODY.replace("ORDERING", "UNKNOWN")))
            .andExpect(status().isBadRequest());
        mvc.perform(onurimApply(partnerAdmin(), ONURIM_BODY.replace("}", ",\"regions\":[{\"sido\":\"서울,경기\"}]}")))
            .andExpect(status().isBadRequest());
        mvc.perform(onurimApply(partnerAdmin(), ONURIM_BODY.replace("}", ",\"taxInvoiceEmail\":\"not-email\"}")))
            .andExpect(status().isBadRequest());
        verify(onurimUseCase, never()).apply(any(), any());
    }

    @Test
    void 브랜드_관리자는_서비스가_403으로_거부한다() throws Exception {
        when(onurimUseCase.getLatest(any())).thenThrow(new ShopBusinessException(ShopErrorCode.ACCESS_MANAGE_FORBIDDEN));

        mvc.perform(get("/api/onurim-application").header("Authorization", brandAdmin()))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("SHOP_ACCESS_012"));
    }

    @Test
    void 온우림_신청_이력이_없으면_204() throws Exception {
        when(onurimUseCase.getLatest(any())).thenReturn(java.util.Optional.empty());

        mvc.perform(get("/api/onurim-application").header("Authorization", partnerAdmin()))
            .andExpect(status().isNoContent());
    }

    @Test
    void 멤버_중지와_재개는_행위자와_함께_전달된다() throws Exception {
        mvc.perform(post("/api/members/9/suspend").header("Authorization", partnerAdmin()))
            .andExpect(status().isNoContent());
        mvc.perform(post("/api/members/9/resume").header("Authorization", partnerAdmin()))
            .andExpect(status().isNoContent());
        verify(managementUseCase).suspend(new ManagementActor(5L, 7L, ShopRole.PARTNER_ADMIN), 9L);
        verify(managementUseCase).resume(new ManagementActor(5L, 7L, ShopRole.PARTNER_ADMIN), 9L);
    }

    @Test
    void LIMITED는_멤버_중지_API가_403() throws Exception {
        mvc.perform(post("/api/members/9/suspend").header("Authorization", limited()))
            .andExpect(status().isForbidden());
        verifyNoInteractions(managementUseCase);
    }

    private static final String MENU_BODY = "{\"name\":\"새 메뉴\",\"url\":\"/new\",\"roles\":[\"PARTNER_ADMIN\"]}";

    @Test
    void 메뉴_관리와_업체_계정_API는_슈퍼관리자만_쓸_수_있다() throws Exception {
        for (String token : new String[] {partnerAdmin(), brandAdmin(), limited()}) {
            mvc.perform(get("/api/admin/menus").header("Authorization", token)).andExpect(status().isForbidden());
            mvc.perform(post("/api/admin/menus").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(MENU_BODY)).andExpect(status().isForbidden());
            mvc.perform(put("/api/admin/menus/1").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(MENU_BODY)).andExpect(status().isForbidden());
            mvc.perform(delete("/api/admin/menus/1").header("Authorization", token)).andExpect(status().isForbidden());
            mvc.perform(get("/api/admin/companies").header("Authorization", token)).andExpect(status().isForbidden());
        }
        verifyNoInteractions(menuManagementUseCase, companyOverviewUseCase);
    }

    @Test
    void 슈퍼관리자는_메뉴_관리_API를_쓸_수_있다() throws Exception {
        when(menuManagementUseCase.create(any())).thenReturn(30L);

        mvc.perform(get("/api/admin/menus").header("Authorization", superAdmin())).andExpect(status().isOk());
        mvc.perform(post("/api/admin/menus").header("Authorization", superAdmin())
                .contentType(MediaType.APPLICATION_JSON).content(MENU_BODY))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(30));
        mvc.perform(put("/api/admin/menus/30").header("Authorization", superAdmin())
            .contentType(MediaType.APPLICATION_JSON).content(MENU_BODY)).andExpect(status().isNoContent());
        mvc.perform(put("/api/admin/menus/order").header("Authorization", superAdmin())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"items\":[{\"id\":1,\"parentId\":null,\"sortOrder\":2}]}")).andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/menus/30").header("Authorization", superAdmin()))
            .andExpect(status().isNoContent());

        verify(menuManagementUseCase).update(org.mockito.ArgumentMatchers.eq(30L), any());
        verify(menuManagementUseCase).reorder(any());
        verify(menuManagementUseCase).delete(30L);
    }

    @Test
    void 메뉴_이름이_비었으면_400이고_서비스를_호출하지_않는다() throws Exception {
        mvc.perform(post("/api/admin/menus").header("Authorization", superAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\" \",\"url\":\"/a\",\"roles\":[\"PARTNER_ADMIN\"]}"))
            .andExpect(status().isBadRequest());
        verify(menuManagementUseCase, never()).create(any());
    }

    @Test
    void 슈퍼관리자는_업체_계정_목록을_조회할_수_있다() throws Exception {
        mvc.perform(get("/api/admin/companies").header("Authorization", superAdmin())).andExpect(status().isOk());
        verify(companyOverviewUseCase).list(new ManagementActor(1L, null, ShopRole.SUPER_ADMIN));
    }

    private static BrandSaleSetting saleSetting(long id, Long salePrice, boolean display) {
        return BrandSaleSetting.of(id, 1L, 100 + id, 3L, salePrice, display, "가게A", "근조화환", "MEMORIAL", 1,
            "내부 메모", 50000, true, false, true, true, java.time.LocalDateTime.of(2026, 12, 1, 10, 0));
    }

    @Test
    void 고객_상품_목록은_토큰_없이_조회되고_온우림_내부_정보는_숨긴다() throws Exception {
        when(saleSettingQueryUseCase.listForCustomer("ai-flower")).thenReturn(List.of(saleSetting(1, 60000L, true)));

        mvc.perform(get("/api/shop/brands/ai-flower/products"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].name").value("근조화환"))
            .andExpect(jsonPath("$[0].salePrice").value(60000))
            .andExpect(jsonPath("$[0].vendorName").value("가게A"))
            .andExpect(jsonPath("$[0].memo").doesNotExist())
            .andExpect(jsonPath("$[0].onurimPrice").doesNotExist())
            .andExpect(jsonPath("$[0].displayYn").doesNotExist());
    }

    @Test
    void 알_수_없는_슬러그는_404이고_다른_고객_경로는_열려있지_않다() throws Exception {
        when(saleSettingQueryUseCase.listForCustomer("nope"))
            .thenThrow(new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND));

        mvc.perform(get("/api/shop/brands/nope/products")).andExpect(status().isNotFound());
        mvc.perform(post("/api/shop/brands/ai-flower/products")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/shop/brands/ai-flower/orders")).andExpect(status().isUnauthorized());
    }

    private static com.greenlink.shopcore.domain.order.model.ShopOrder order() {
        var now = java.time.LocalDateTime.of(2026, 12, 2, 10, 0);
        var details = new com.greenlink.shopcore.domain.order.model.ShopOrderDetails("홍길동", "01012345678", "김철수",
            "01099998888", "서울시 강남구", null, now.plusDays(1), "축 발전", null, "가상장례식장", "서울", "강남구", "FUNERAL", null);
        return com.greenlink.shopcore.domain.order.model.ShopOrder.place(1L, 7L, "S-20261202-ABC234", details,
            List.of(com.greenlink.shopcore.domain.order.model.ShopOrderItem.of(saleSetting(1, 60000L, true), 2)), now, 30);
    }

    private static final String ORDER_BODY = """
        {"ordererName":"홍길동","ordererPhone":"010-1234-5678","receiverName":"김철수","receiverPhone":"010-9999-8888",
         "deliveryAddress":"서울시 강남구","deliveryAt":"2026-12-03T10:00:00","items":[{"productId":1,"quantity":2}]}
        """;

    @Test
    void 고객_주문_접수는_토큰_없이_가능하고_응답에_내부_정보가_없다() throws Exception {
        when(orderUseCase.place(eq("ai-flower"), any(), anyString(), any(), any())).thenReturn(order());

        mvc.perform(post("/api/shop/brands/ai-flower/orders").contentType(MediaType.APPLICATION_JSON).content(ORDER_BODY))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.orderNo").value("S-20261202-ABC234"))
            .andExpect(jsonPath("$.status").value("PAYMENT_PENDING"))
            .andExpect(jsonPath("$.totalAmount").value(120000))
            .andExpect(jsonPath("$.items[0].lineAmount").value(120000))
            .andExpect(jsonPath("$.companyId").doesNotExist())
            .andExpect(jsonPath("$.ordererPhone").doesNotExist())
            .andExpect(jsonPath("$.receiverPhone").doesNotExist())
            .andExpect(jsonPath("$.items[0].onurimPrice").doesNotExist())
            .andExpect(jsonPath("$.items[0].vendorCompanyId").doesNotExist());
    }

    @Test
    void 받는_분_휴대폰_없이_행사_정보와_함께_주문하고_대화에_주문을_잇는다() throws Exception {
        when(orderUseCase.place(eq("ai-flower"), any(), anyString(), any(), any())).thenReturn(order());
        String body = ORDER_BODY.replace("\"receiverPhone\":\"010-9999-8888\",", "")
            .replace("\"items\"", "\"placeName\":\"가상장례식장\",\"sido\":\"서울\",\"sigungu\":\"구로구\",\"eventKind\":\"FUNERAL\",\"memo\":\"빈소 3호\",\"items\"");

        mvc.perform(post("/api/shop/brands/ai-flower/orders").contentType(MediaType.APPLICATION_JSON)
                .header("X-Wreath-Conversation", "0f8fad5b-d9cb-469f-a165-70867728950e").content(body))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.receiverPhone").doesNotExist());

        verify(orderUseCase).place(eq("ai-flower"), argThat(c -> c.receiverPhone() == null && "가상장례식장".equals(c.placeName())
            && "FUNERAL".equals(c.eventKind()) && "빈소 3호".equals(c.memo())), anyString(), any(), org.mockito.ArgumentMatchers.isNull());
        verify(conversationLogUseCase).recordOrder(eq("ai-flower"), eq("0f8fad5b-d9cb-469f-a165-70867728950e"), any(),
            eq("S-20261202-ABC234"), eq(120000L));
    }

    @Test
    void 고객_주문_접수는_본문이_올바르지_않으면_400이다() throws Exception {
        mvc.perform(post("/api/shop/brands/ai-flower/orders").contentType(MediaType.APPLICATION_JSON)
            .content("{\"items\":[]}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/shop/brands/ai-flower/orders").contentType(MediaType.APPLICATION_JSON)
            .content(ORDER_BODY.replace("\"quantity\":2", "\"quantity\":100"))).andExpect(status().isBadRequest());
        verifyNoInteractions(orderUseCase);
    }

    @Test
    void 고객_주문_조회는_토큰_없이_가능하고_없으면_404이다() throws Exception {
        when(orderUseCase.lookup(eq("ai-flower"), eq("S-20261202-ABC234"), eq("01012345678"), anyString())).thenReturn(order());
        when(orderUseCase.lookup(eq("ai-flower"), eq("S-NONE"), anyString(), anyString()))
            .thenThrow(new ShopBusinessException(ShopErrorCode.ORDER_NOT_FOUND));

        mvc.perform(post("/api/shop/brands/ai-flower/orders/lookup").contentType(MediaType.APPLICATION_JSON)
            .content("{\"orderNo\":\"S-20261202-ABC234\",\"phone\":\"01012345678\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.orderNo").value("S-20261202-ABC234"))
            .andExpect(jsonPath("$.progress").value("PAYMENT_PENDING"))
            .andExpect(jsonPath("$.onurimOrderNumber").doesNotExist())
            .andExpect(jsonPath("$.onurimStatus").doesNotExist());
        mvc.perform(post("/api/shop/brands/ai-flower/orders/lookup").contentType(MediaType.APPLICATION_JSON)
            .content("{\"orderNo\":\"S-NONE\",\"phone\":\"01012345678\"}"))
            .andExpect(status().isNotFound());
    }

    @Test
    void 주문_한도를_넘으면_429이고_다른_주문_경로는_열려있지_않다() throws Exception {
        when(orderUseCase.place(anyString(), any(), anyString(), any(), any()))
            .thenThrow(new ShopBusinessException(ShopErrorCode.ORDER_RATE_LIMITED));

        mvc.perform(post("/api/shop/brands/ai-flower/orders").contentType(MediaType.APPLICATION_JSON).content(ORDER_BODY))
            .andExpect(status().isTooManyRequests());
        mvc.perform(get("/api/shop/brands/ai-flower/orders/lookup")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/shop/brands/ai-flower/orders/1/cancel")).andExpect(status().isUnauthorized());
    }

    @Test
    void 운영자_주문_API는_인증이_필요하다() throws Exception {
        mvc.perform(get("/api/brands/1/orders")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/orders/5")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/orders").header("Authorization", limited())).andExpect(status().isForbidden());
        verifyNoInteractions(orderManagementUseCase);
    }

    @Test
    void 운영자_주문_목록은_연락처_없이_요약만_내려주고_필터를_전달한다() throws Exception {
        var page = new com.greenlink.shopcore.domain.order.model.ShopOrderPage(List.of(order()), 1, 0, 20);
        var query = new com.greenlink.shopcore.application.order.dto.OrderListQuery(
            com.greenlink.shopcore.domain.order.model.ShopOrderStatus.ORDERED,
            com.greenlink.shopcore.domain.order.model.ShopOrderProgressFilter.ATTENTION, "홍",
            com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus.RECEIVED,
            com.greenlink.shopcore.domain.order.model.OrderChannel.KAKAO,
            java.time.LocalDate.of(2026, 12, 10), java.time.LocalDate.of(2026, 12, 11), true);
        when(orderManagementUseCase.list(any(), eq(1L), eq(query), eq(0), eq(20)))
            .thenReturn(new com.greenlink.shopcore.application.order.dto.OrderListResult(page, 130000, 2));

        mvc.perform(get("/api/brands/1/orders?status=ORDERED&progress=ATTENTION&keyword=홍&orderStatus=RECEIVED"
                + "&channel=KAKAO&deliveryFrom=2026-12-10&deliveryTo=2026-12-11&uncheckedOnly=true")
                .header("Authorization", partnerAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total").value(1))
            .andExpect(jsonPath("$.totalAmount").value(130000))
            .andExpect(jsonPath("$.uncheckedCount").value(2))
            .andExpect(jsonPath("$.items[0].orderNo").value("S-20261202-ABC234"))
            .andExpect(jsonPath("$.items[0].itemSummary").value("근조화환"))
            .andExpect(jsonPath("$.items[0].vendorName").value("가게A"))
            .andExpect(jsonPath("$.items[0].ordererPhone").doesNotExist())
            .andExpect(jsonPath("$.items[0].evidenceStatus").value("PENDING"));

        // 증빙 미처리만(#1200)도 함께 넘기고, 처리한 주문은 그 상태로
        var pendingOnly = new com.greenlink.shopcore.application.order.dto.OrderListQuery(null, null, null, null, null,
            null, null, false, true);
        when(orderManagementUseCase.list(any(), eq(1L), eq(pendingOnly), eq(0), eq(20)))
            .thenReturn(new com.greenlink.shopcore.application.order.dto.OrderListResult(page, 130000, 0));
        when(evidenceUseCase.statuses(eq(1L), any())).thenReturn(java.util.Collections.singletonMap(order().getId(), // 이 테스트 주문은 id 가 없다
            com.greenlink.shopcore.domain.evidence.model.EvidenceStatus.NOT_REQUIRED));
        mvc.perform(get("/api/brands/1/orders?evidencePendingOnly=true").header("Authorization", partnerAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].evidenceStatus").value("NOT_REQUIRED"));
    }

    @Test
    void 장부는_인증_필요하고_월_형식을_검사하고_월_합계와_주문별_행을_준다() throws Exception {
        var totals = new com.greenlink.shopcore.domain.ledger.model.OrderLedger.Totals(100000, 70000);
        when(ledgerUseCase.monthly(any(), eq(1L), eq(java.time.YearMonth.of(2026, 12)), eq(0), eq(50))).thenReturn(
            new com.greenlink.shopcore.domain.ledger.model.MonthlyLedger(java.time.YearMonth.of(2026, 12), 100000, 70000,
                1, 2, List.of(new com.greenlink.shopcore.domain.ledger.model.MonthlyLedger.Row(5L, "S-20261211-AAA111",
                    java.time.LocalDateTime.of(2026, 12, 11, 9, 0), java.time.LocalDateTime.of(2026, 12, 12, 10, 0),
                    "홍길동", "RECEIVED", 100000, 70000, totals)), 30000));
        when(ledgerUseCase.orderTotals(any(), eq(1L), eq(5L)))
            .thenReturn(new com.greenlink.shopcore.domain.ledger.model.OrderLedger.Totals(90000, 0));

        mvc.perform(get("/api/brands/1/ledger/monthly?month=2026-12")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/ledger/monthly?month=2026-12").header("Authorization", limited()))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/brands/1/ledger/monthly?month=2026-13").header("Authorization", partnerAdmin()))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("SHOP_LEDGER_001"));
        mvc.perform(get("/api/brands/1/ledger/monthly?month=2026-12").header("Authorization", partnerAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.month").value("2026-12"))
            .andExpect(jsonPath("$.grossProfit").value(30000))
            .andExpect(jsonPath("$.profitConfirmed").value(false))
            .andExpect(jsonPath("$.costMissingCount").value(1))
            .andExpect(jsonPath("$.depositTotal").value(30000))
            .andExpect(jsonPath("$.rows[0].orderNo").value("S-20261211-AAA111"))
            .andExpect(jsonPath("$.rows[0].total.profit").value(30000))
            .andExpect(jsonPath("$.rows[0].ordererPhone").doesNotExist());
        mvc.perform(get("/api/brands/1/ledger/orders/5")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/ledger/orders/5").header("Authorization", partnerAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.sale").value(90000))
            .andExpect(jsonPath("$.costMissing").value(true));
    }

    @Test
    void 입금은_인증_필요하고_등록_요청을_명령으로_넘기고_배분과_미수를_준다() throws Exception {
        var deposit = com.greenlink.shopcore.domain.deposit.model.ShopDeposit.restore(9L, 1L, 7L, 3L,
            java.time.LocalDate.of(2026, 12, 11), com.greenlink.shopcore.domain.deposit.model.DepositMethod.TRANSFER,
            200000, "홍길동", null, 5L, "직원", com.greenlink.shopcore.domain.deposit.model.DepositStatus.ACTIVE, null, null,
            java.time.LocalDateTime.of(2026, 12, 11, 9, 0),
            List.of(new com.greenlink.shopcore.domain.deposit.model.DepositAllocation(21L, 9L, 5L, 150000,
                java.time.LocalDateTime.of(2026, 12, 11, 9, 0), null)), List.of());
        var view = new com.greenlink.shopcore.application.deposit.dto.DepositView(deposit, "홍길동",
            List.of(new com.greenlink.shopcore.application.deposit.dto.DepositView.Allocation(
                deposit.getAllocations().getFirst(), "S-20261211-AAA111")));
        when(depositUseCase.register(any(), eq(1L), any())).thenReturn(view);
        when(depositUseCase.order(any(), eq(1L), eq(5L))).thenReturn(
            new com.greenlink.shopcore.application.deposit.dto.OrderDepositView(5L,
                new com.greenlink.shopcore.domain.deposit.model.OrderReceivable(5L, 200000, 150000),
                com.greenlink.shopcore.domain.deposit.model.ReceivableStatus.PARTIAL, List.of(), 120000));

        String body = "{\"customerId\":3,\"receivedOn\":\"2026-12-11\",\"method\":\"TRANSFER\",\"amount\":200000,"
            + "\"depositorName\":\"홍길동\",\"allocations\":[{\"orderId\":5,\"amount\":150000}]}";
        mvc.perform(post("/api/brands/1/deposits").contentType("application/json").content(body))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/brands/1/deposits").header("Authorization", limited())
                .contentType("application/json").content(body))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/brands/1/deposits").header("Authorization", partnerAdmin())
                .contentType("application/json").content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.allocatedAmount").value(150000))
            .andExpect(jsonPath("$.unallocatedAmount").value(50000))
            .andExpect(jsonPath("$.allocations[0].orderNo").value("S-20261211-AAA111"))
            .andExpect(jsonPath("$.allocations[0].active").value(true));
        var captor = org.mockito.ArgumentCaptor.forClass(com.greenlink.shopcore.application.deposit.dto.DepositCommand.class);
        org.mockito.Mockito.verify(depositUseCase).register(any(), eq(1L), captor.capture());
        org.assertj.core.api.Assertions.assertThat(captor.getValue().allocations())
            .containsExactly(new com.greenlink.shopcore.application.deposit.dto.AllocationLine(5L, 150000));
        org.assertj.core.api.Assertions.assertThat(captor.getValue().method())
            .isEqualTo(com.greenlink.shopcore.domain.deposit.model.DepositMethod.TRANSFER);

        mvc.perform(get("/api/brands/1/deposits/orders/5")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/deposits/orders/5").header("Authorization", partnerAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.outstanding").value(50000))
            .andExpect(jsonPath("$.status").value("PARTIAL"))
            .andExpect(jsonPath("$.prepaidBalance").value(120000));

        // 선수금 사용(#1119): 요청 금액을 넘기고, 사용 뒤 주문 입금 상태를 다시 읽어 돌려준다
        mvc.perform(post("/api/brands/1/deposits/orders/5/use-prepaid").contentType("application/json").content("{}"))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/brands/1/deposits/orders/5/use-prepaid").header("Authorization", partnerAdmin())
                .contentType("application/json").content("{\"amount\":30000}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.orderId").value(5));
        org.mockito.Mockito.verify(depositUseCase).usePrepaid(any(), eq(1L), eq(5L), eq(30000L));

        // 환불 기록 요청 변환
        when(depositUseCase.refund(any(), eq(1L), eq(9L), any())).thenReturn(view);
        mvc.perform(post("/api/brands/1/deposits/9/refunds").header("Authorization", partnerAdmin())
                .contentType("application/json")
                .content("{\"refundedOn\":\"2026-12-11\",\"method\":\"TRANSFER\",\"amount\":5000,\"reason\":\"과입금\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.refundedAmount").value(0));
        var refund = org.mockito.ArgumentCaptor.forClass(com.greenlink.shopcore.application.deposit.dto.RefundCommand.class);
        org.mockito.Mockito.verify(depositUseCase).refund(any(), eq(1L), eq(9L), refund.capture());
        org.assertj.core.api.Assertions.assertThat(refund.getValue().amount()).isEqualTo(5000);
        org.assertj.core.api.Assertions.assertThat(refund.getValue().reason()).isEqualTo("과입금");
        mvc.perform(get("/api/brands/1/deposits?month=2026-13").header("Authorization", partnerAdmin()))
            .andExpect(status().isBadRequest());
    }

    @Test
    void 대시보드는_인증_필요하고_확인_필요_합계와_최근_주문을_연락처_없이_준다() throws Exception {
        when(dashboardUseCase.summary(any(), eq(1L))).thenReturn(new com.greenlink.shopcore.domain.order.model.ShopDashboard(
            3, 180000, 1, 2, 4, 5, 6, 7, 8, 1, List.of(order()),
            new com.greenlink.shopcore.domain.order.model.OrderSummary(2, 1, 4, 7)));

        mvc.perform(get("/api/brands/1/dashboard")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/dashboard").header("Authorization", limited())).andExpect(status().isForbidden());
        mvc.perform(get("/api/brands/1/dashboard").header("Authorization", partnerAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.todayOrders").value(3))
            .andExpect(jsonPath("$.attention").value(7))
            .andExpect(jsonPath("$.recentOrders[0].orderNo").value("S-20261202-ABC234"))
            .andExpect(jsonPath("$.recentOrders[0].ordererPhone").doesNotExist())
            .andExpect(jsonPath("$.todayDelivery").value(2))
            .andExpect(jsonPath("$.unchecked").value(1))
            .andExpect(jsonPath("$.notDispatched").value(4));
    }

    @Test
    void 주문_요약은_인증이_필요하고_주문_관리_권한으로_본다() throws Exception {
        when(orderManagementUseCase.summary(any(), eq(1L)))
            .thenReturn(new com.greenlink.shopcore.domain.order.model.OrderSummary(2, 1, 4, 3));

        mvc.perform(get("/api/brands/1/orders/summary")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/orders/summary").header("Authorization", brandAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.todayDelivery").value(2))
            .andExpect(jsonPath("$.unchecked").value(1))
            .andExpect(jsonPath("$.notDispatched").value(4))
            .andExpect(jsonPath("$.attention").value(3));
    }

    @Test
    void 운영자_주문_상세는_연락처와_원가를_주고_회사_식별자는_숨긴다() throws Exception {
        when(orderManagementUseCase.get(any(), eq(1L), eq(5L))).thenReturn(order());

        mvc.perform(get("/api/brands/1/orders/5").header("Authorization", superAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ordererPhone").value("01012345678"))
            .andExpect(jsonPath("$.receiverPhone").value("01099998888"))
            .andExpect(jsonPath("$.items[0].onurimPrice").value(50000))
            .andExpect(jsonPath("$.companyId").doesNotExist())
            .andExpect(jsonPath("$.items[0].vendorCompanyId").doesNotExist());
    }

    @Test
    void 주문_확인은_인증이_필요하고_브랜드_관리자도_할_수_있다() throws Exception {
        mvc.perform(post("/api/brands/1/orders/5/check")).andExpect(status().isUnauthorized());
        verifyNoInteractions(orderCheckUseCase);

        when(orderCheckUseCase.check(any(), eq(1L), eq(5L))).thenReturn(order());
        mvc.perform(post("/api/brands/1/orders/5/check").header("Authorization", brandAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.orderNo").value("S-20261202-ABC234"));
    }

    @Test
    void 주문_팝업_고객_거래_정보는_인증이_필요하고_최근_판매가를_준다() throws Exception {
        mvc.perform(get("/api/brands/1/orders/intake/customers/5")).andExpect(status().isUnauthorized());
        verifyNoInteractions(intakeLookupUseCase);
        var now = java.time.LocalDateTime.of(2026, 12, 10, 10, 0);
        when(intakeLookupUseCase.customerContext(any(), eq(1L), eq(5L))).thenReturn(
            new com.greenlink.shopcore.application.order.dto.IntakeCustomerContext(5L, "한빛건설", "BUSINESS", "한빛건설(주)",
                com.greenlink.shopcore.domain.order.model.PaymentTerms.MONTHLY, "리본 확인",
                List.of(new com.greenlink.shopcore.application.order.dto.IntakeCustomerContext.RecentOrder(9L,
                    "S-1", now, now.plusDays(1), "근조 3단", 85000L, "NOT_DISPATCHED", "RECEIVED")),
                List.of(new com.greenlink.shopcore.domain.order.model.RecentPrices.Price(11L, null, "근조 3단", null, 85000L,
                    now, "S-1")),
                List.of(new com.greenlink.shopcore.domain.customer.model.SenderSuggestion("김대리", "01011112222",
                    com.greenlink.shopcore.domain.customer.model.SenderSuggestion.Source.ORDER)),
                com.greenlink.shopcore.domain.customer.model.CashReceiptType.EXPENSE_PROOF, "1234567890"));

        mvc.perform(get("/api/brands/1/orders/intake/customers/5").header("Authorization", brandAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.customerName").value("한빛건설"))
            .andExpect(jsonPath("$.senders[0].phone").value("01011112222"))
            .andExpect(jsonPath("$.senders[0].source").value("ORDER"))
            .andExpect(jsonPath("$.paymentTerms").value("MONTHLY"))
            .andExpect(jsonPath("$.recentOrders[0].orderNo").value("S-1"))
            .andExpect(jsonPath("$.recentPrices[0].saleSettingId").value(11))
            .andExpect(jsonPath("$.recentPrices[0].unitPrice").value(85000));
    }

    @Test
    void 자체_상품_API는_인증이_필요하고_목록_등록_수정_사용_변경을_한다() throws Exception {
        mvc.perform(get("/api/brands/1/products")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/brands/1/products").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/brands/1/products/3").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/brands/1/products/3/active").contentType(MediaType.APPLICATION_JSON)
            .content("{\"active\":false}")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/products").header("Authorization", limited())).andExpect(status().isForbidden());
        verifyNoInteractions(ownProductUseCase);

        var now = java.time.LocalDateTime.of(2026, 12, 10, 10, 0);
        var p = com.greenlink.shopcore.domain.ownproduct.model.OwnProduct.restore(3L, 1L, "W-01", "근조 3단 특대",
            com.greenlink.shopcore.domain.ownproduct.model.OwnProductCategory.FUNERAL_WREATH, "특대", 120000L, 80000L,
            null, true, now, now, "김관리");
        when(ownProductUseCase.list(any(), eq(1L), any(), eq(0), eq(50))).thenReturn(
            new com.greenlink.shopcore.domain.ownproduct.model.OwnProductPage(List.of(p), 1, 0, 50));
        when(ownProductUseCase.create(any(), eq(1L), argThat(f -> "근조 3단 특대".equals(f.name())
            && f.category() == com.greenlink.shopcore.domain.ownproduct.model.OwnProductCategory.FUNERAL_WREATH
            && f.salePrice() == 120000L))).thenReturn(p);
        when(ownProductUseCase.update(any(), eq(1L), eq(3L), any())).thenReturn(p);
        when(ownProductUseCase.setActive(any(), eq(1L), eq(3L), eq(false))).thenReturn(p);

        mvc.perform(get("/api/brands/1/products?category=FUNERAL_WREATH&priceBand=10&active=true&keyword=근조")
                .header("Authorization", brandAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].code").value("W-01"))
            .andExpect(jsonPath("$.items[0].categoryLabel").value("근조화환"))
            .andExpect(jsonPath("$.items[0].priceBand").value(10))
            .andExpect(jsonPath("$.total").value(1));
        verify(ownProductUseCase).list(any(), eq(1L), argThat(f -> f.priceBand() == 10 && Boolean.TRUE.equals(f.active())
            && "근조".equals(f.keyword())
            && f.category() == com.greenlink.shopcore.domain.ownproduct.model.OwnProductCategory.FUNERAL_WREATH),
            eq(0), eq(50));
        mvc.perform(post("/api/brands/1/products").header("Authorization", partnerAdmin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"근조 3단 특대\",\"category\":\"FUNERAL_WREATH\",\"salePrice\":120000}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(3));
        mvc.perform(put("/api/brands/1/products/3").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"근조 3단 특대\",\"category\":\"FUNERAL_WREATH\",\"salePrice\":130000}"))
            .andExpect(status().isOk());
        mvc.perform(post("/api/brands/1/products/3/active").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}"))
            .andExpect(status().isOk());
        mvc.perform(post("/api/brands/1/products/3/active").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void 자체_상품_사진은_인증이_필요하고_올리면_사진_주소를_돌려준다() throws Exception {
        var file = new org.springframework.mock.web.MockMultipartFile("file", "a.png", "image/png", new byte[]{1, 2, 3});
        mvc.perform(multipart("/api/brands/1/products/3/photo").file(file)).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/brands/1/products/3/photo")).andExpect(status().isUnauthorized());
        mvc.perform(multipart("/api/brands/1/products/3/photo").file(file).header("Authorization", limited()))
            .andExpect(status().isForbidden());
        verifyNoInteractions(ownProductUseCase);

        var now = java.time.LocalDateTime.of(2026, 12, 10, 10, 0);
        var withPhoto = com.greenlink.shopcore.domain.ownproduct.model.OwnProduct.restore(3L, 1L, "W-01", "근조 3단",
            com.greenlink.shopcore.domain.ownproduct.model.OwnProductCategory.FUNERAL_WREATH, "특대", 120000L, null,
            null, true, now, now, "김관리", "shop/own-products/1/a.jpg");
        var noPhoto = com.greenlink.shopcore.domain.ownproduct.model.OwnProduct.restore(3L, 1L, "W-01", "근조 3단",
            com.greenlink.shopcore.domain.ownproduct.model.OwnProductCategory.FUNERAL_WREATH, "특대", 120000L, null,
            null, true, now, now, "김관리", null);
        when(ownProductUseCase.uploadPhoto(any(), eq(1L), eq(3L), argThat(b -> b.length == 3))).thenReturn(withPhoto);
        when(ownProductUseCase.deletePhoto(any(), eq(1L), eq(3L))).thenReturn(noPhoto);

        mvc.perform(multipart("/api/brands/1/products/3/photo").file(file).header("Authorization", brandAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.photoUrl").value("https://cdn.test/shop/own-products/1/a.jpg"));
        mvc.perform(delete("/api/brands/1/products/3/photo").header("Authorization", partnerAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.photoUrl").doesNotExist());
        mvc.perform(multipart("/api/brands/1/products/3/photo").header("Authorization", brandAdmin()))
            .andExpect(status().isBadRequest());
    }

    @Test
    void 주문_팝업_자체_상품_검색은_인증이_필요하고_사용_중_상품을_준다() throws Exception {
        mvc.perform(get("/api/brands/1/orders/intake/own-products?q=근조")).andExpect(status().isUnauthorized());
        verifyNoInteractions(intakeLookupUseCase);
        when(intakeLookupUseCase.ownProducts(any(), eq(1L), eq("근조"))).thenReturn(List.of(
            new com.greenlink.shopcore.application.order.dto.IntakeOwnProductOption(3L, "W-01", "근조 3단 특대", "근조화환",
                "특대", 120000L, null)));
        mvc.perform(get("/api/brands/1/orders/intake/own-products?q=근조").header("Authorization", brandAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].ownProductId").value(3))
            .andExpect(jsonPath("$[0].salePrice").value(120000));
    }

    @Test
    void 발주_창과_발주_확정은_인증이_필요하고_줄이_없으면_400() throws Exception {
        String body = "{\"version\":3,\"vendorCompanyId\":4,\"lines\":[{\"itemId\":31,\"productSettingId\":41}]}";
        mvc.perform(get("/api/brands/1/orders/5/dispatch-options")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/brands/1/orders/5/dispatch").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isUnauthorized());
        verifyNoInteractions(dispatchUseCase);

        mvc.perform(post("/api/brands/1/orders/5/dispatch").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"version\":3,\"vendorCompanyId\":4,\"lines\":[]}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(dispatchUseCase);

        var options = new com.greenlink.shopcore.application.order.usecase.ShopOrderDispatchUseCase.DispatchOptions(
            List.of(), List.of(new com.greenlink.shopcore.application.order.usecase.ShopOrderDispatchUseCase.DispatchOptions.Vendor(
                4L, "서울꽃집", List.of(new com.greenlink.shopcore.application.order.usecase.ShopOrderDispatchUseCase.DispatchOptions.Product(
                    41L, 101L, "근조 3단", null, 53000L)))), false, List.of());
        when(dispatchUseCase.options(any(), eq(1L), eq(5L))).thenReturn(options);
        mvc.perform(get("/api/brands/1/orders/5/dispatch-options").header("Authorization", brandAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.vendors[0].name").value("서울꽃집"))
            .andExpect(jsonPath("$.vendors[0].products[0].onurimPrice").value(53000));

        when(dispatchUseCase.dispatch(any(), eq(1L), eq(5L), eq(
            new com.greenlink.shopcore.application.order.usecase.ShopOrderDispatchUseCase.DispatchCommand(3L, 4L, List.of(
                new com.greenlink.shopcore.application.order.usecase.ShopOrderDispatchUseCase.DispatchCommand.Line(31L, 41L))))))
            .thenReturn(order());
        mvc.perform(post("/api/brands/1/orders/5/dispatch").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.orderNo").value("S-20261202-ABC234"));
    }

    @Test
    void 주문_수정은_인증이_필요하고_version_을_넘기고_다시_읽은_상세를_준다() throws Exception {
        String body = "{\"channel\":\"PHONE\",\"ordererName\":\"한빛\",\"ordererPhone\":\"0255551234\","
            + "\"receiverName\":\"김\",\"placeName\":\"장례식장\",\"deliveryAt\":\"2026-12-11T10:00:00\","
            + "\"items\":[{\"name\":\"근조\",\"quantity\":1,\"unitPrice\":70000}],\"version\":3}";
        mvc.perform(put("/api/brands/1/orders/5").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isUnauthorized());
        verifyNoInteractions(reviseUseCase);

        when(reviseUseCase.revise(any(), eq(1L), eq(5L), any(), eq(3L))).thenReturn(order());
        when(orderManagementUseCase.get(any(), eq(1L), eq(5L))).thenReturn(order());
        mvc.perform(put("/api/brands/1/orders/5").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.orderNo").value("S-20261202-ABC234"));
        verify(orderManagementUseCase).get(any(), eq(1L), eq(5L));
    }

    @Test
    void 월말_거래명세표는_인증이_필요하고_주문이_없으면_400_발행하면_목록을_준다() throws Exception {
        var st = com.greenlink.shopcore.domain.statement.model.ShopStatement.restore(9L, 1L, 3L,
            java.time.YearMonth.of(2026, 12), "ST-202612-0001", 2, 150000,
            com.greenlink.shopcore.domain.statement.model.StatementStatus.ISSUED, null, null,
            java.time.LocalDateTime.of(2026, 12, 31, 18, 0), 5L, "김대표", null, null, null, null, null);
        var view = new com.greenlink.shopcore.application.statement.dto.StatementListView(
            List.of(new com.greenlink.shopcore.application.statement.dto.StatementListView.Statement(st,
                List.of(new com.greenlink.shopcore.application.statement.dto.StatementListView.Line(5L, "S-5", 100000, 120000, false)),
                true)),
            java.util.Map.of(5L, "ST-202612-0001"), true);
        when(statementUseCase.issue(any(), eq(1L), eq(3L), eq(java.time.YearMonth.of(2026, 12)), eq(List.of(5L, 6L)),
            eq(null), eq(null))).thenReturn(view);
        String body = "{\"month\":\"2026-12\",\"orderIds\":[5,6]}";

        mvc.perform(get("/api/brands/1/deposits/customers/3/statements?month=2026-12")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/brands/1/deposits/customers/3/statements").contentType(MediaType.APPLICATION_JSON)
            .content(body)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/brands/1/deposits/customers/3/statements").header("Authorization", limited())
            .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        mvc.perform(post("/api/brands/1/deposits/customers/3/statements").header("Authorization", partnerAdmin())
            .contentType(MediaType.APPLICATION_JSON).content("{\"month\":\"2026-12\",\"orderIds\":[]}"))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/api/brands/1/deposits/customers/3/statements").header("Authorization", partnerAdmin())
            .contentType(MediaType.APPLICATION_JSON).content("{\"month\":\"2026-13\",\"orderIds\":[5]}"))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/api/brands/1/deposits/customers/3/statements").header("Authorization", partnerAdmin())
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.statements[0].statementNo").value("ST-202612-0001"))
            .andExpect(jsonPath("$.statements[0].changed").value(true))
            .andExpect(jsonPath("$.statements[0].lines[0].currentSale").value(120000))
            .andExpect(jsonPath("$.lockedOrders.5").value("ST-202612-0001"))
            .andExpect(jsonPath("$.canVoid").value(true));
        mvc.perform(post("/api/brands/1/deposits/statements/9/void").contentType(MediaType.APPLICATION_JSON)
            .content("{\"reason\":\"x\"}")).andExpect(status().isUnauthorized());
    }

    @Test
    void 증빙처리는_인증이_필요하고_종류가_없으면_400_처리하면_상태를_준다() throws Exception {
        mvc.perform(get("/api/brands/1/orders/5/evidence")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/brands/1/orders/5/evidence/issue").contentType(MediaType.APPLICATION_JSON)
            .content("{\"type\":\"TAX_INVOICE\"}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/brands/1/orders/5/evidence/issue").header("Authorization", brandAdmin())
            .contentType(MediaType.APPLICATION_JSON).content("{\"externalNo\":\"1\"}")).andExpect(status().isBadRequest());
        verify(evidenceUseCase, org.mockito.Mockito.never()).get(any(), any(), any());
        verify(evidenceUseCase, org.mockito.Mockito.never()).markIssued(any(), any(), any(), any(), any(), any());

        var evidence = com.greenlink.shopcore.domain.evidence.model.OrderEvidence.restore(1L, 0L, 1L, 5L,
            com.greenlink.shopcore.domain.evidence.model.EvidenceStatus.ISSUED, 10L, "김담당",
            java.time.LocalDateTime.of(2026, 12, 26, 15, 0), null);
        when(evidenceUseCase.markIssued(any(), eq(1L), eq(5L),
                eq(com.greenlink.shopcore.domain.evidence.model.EvidenceType.TAX_INVOICE), eq("2026-001"), eq(null)))
            .thenReturn(new com.greenlink.shopcore.application.evidence.usecase.ShopOrderEvidenceUseCase.EvidenceView(
                evidence, List.of(), false, false, null));
        mvc.perform(post("/api/brands/1/orders/5/evidence/issue").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"TAX_INVOICE\",\"externalNo\":\"2026-001\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ISSUED"))
            .andExpect(jsonPath("$.changedByName").value("김담당"))
            .andExpect(jsonPath("$.canRevert").value(false));
    }

    @Test
    void 배송지_수정은_인증이_필요하고_배송지가_비면_400_결과에_꽃집_수락_여부를_준다() throws Exception {
        String body = "{\"deliveryPlace\":\"서울 서초구 강남성모병원\",\"addressDetail\":\"3호실\",\"version\":3}";
        mvc.perform(put("/api/brands/1/orders/5/delivery").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/brands/1/orders/5/delivery").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"deliveryPlace\":\" \",\"version\":3}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(deliveryChangeUseCase);

        when(deliveryChangeUseCase.changeDelivery(any(), eq(1L), eq(5L), eq("서울 서초구 강남성모병원"), eq("3호실"), eq(3L)))
            .thenReturn(new com.greenlink.shopcore.application.order.usecase.ShopOrderDeliveryChangeUseCase.DeliveryChanged(
                order(), List.of("배송지"), true));
        when(orderManagementUseCase.get(any(), eq(1L), eq(5L))).thenReturn(order());
        mvc.perform(put("/api/brands/1/orders/5/delivery").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.order.orderNo").value("S-20261202-ABC234"))
            .andExpect(jsonPath("$.changes[0]").value("배송지"))
            .andExpect(jsonPath("$.vendorAccepted").value(true));
    }

    @Test
    void 주문_상태_변경과_이력은_인증이_필요하고_변경_종류가_없으면_400() throws Exception {
        mvc.perform(post("/api/brands/1/orders/5/status").contentType(MediaType.APPLICATION_JSON)
            .content("{\"change\":\"HOLD\"}")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/orders/5/history")).andExpect(status().isUnauthorized());
        verifyNoInteractions(statusChangeUseCase);

        mvc.perform(post("/api/brands/1/orders/5/status").header("Authorization", brandAdmin())
            .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest());

        when(statusChangeUseCase.change(any(), eq(1L), eq(5L),
            eq(com.greenlink.shopcore.domain.order.model.ShopOrderStatusChange.CANCEL), eq("고객 변심"))).thenReturn(order());
        mvc.perform(post("/api/brands/1/orders/5/status").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"change\":\"CANCEL\",\"reason\":\"고객 변심\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.orderNo").value("S-20261202-ABC234"));

        when(statusChangeUseCase.history(any(), eq(1L), eq(5L))).thenReturn(List.of(
            new com.greenlink.shopcore.application.audit.dto.OrderHistoryEntry(java.time.LocalDateTime.of(2026, 12, 10, 9, 0),
                com.greenlink.shopcore.domain.audit.model.AuditAction.ORDER_STATUS_CHANGE, "김직원", "접수 → 보류")));
        mvc.perform(get("/api/brands/1/orders/5/history").header("Authorization", brandAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].actionLabel").value("주문 상태 변경"))
            .andExpect(jsonPath("$[0].actorName").value("김직원"))
            .andExpect(jsonPath("$[0].summary").value("접수 → 보류"));
    }

    @Test
    void 테스트_결제와_발주_재시도는_인증이_필요하고_서비스_결과를_그대로_준다() throws Exception {
        mvc.perform(post("/api/brands/1/orders/5/test-payment")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/brands/1/orders/5/retry-onurim")).andExpect(status().isUnauthorized());
        verifyNoInteractions(handOffUseCase);

        when(handOffUseCase.markPaidForTest(any(), eq(1L), eq(5L)))
            .thenThrow(new ShopBusinessException(ShopErrorCode.ORDER_TEST_PAYMENT_DISABLED));
        mvc.perform(post("/api/brands/1/orders/5/test-payment").header("Authorization", brandAdmin()))
            .andExpect(status().isForbidden());

        when(handOffUseCase.retryFailed(any(), eq(1L), eq(5L))).thenReturn(order());
        when(handOffUseCase.testPaymentEnabled()).thenReturn(true);
        mvc.perform(post("/api/brands/1/orders/5/retry-onurim").header("Authorization", superAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.testPaymentEnabled").value(true))
            .andExpect(jsonPath("$.orderAttempts").value(0));
    }

    private static com.greenlink.shopcore.domain.customer.model.ShopCustomer customer() {
        var now = java.time.LocalDateTime.of(2026, 12, 2, 10, 0);
        return com.greenlink.shopcore.domain.customer.model.ShopCustomer.restore(55L, 1L, 7L, "01012345678", "홍길동",
            com.greenlink.shopcore.domain.customer.model.ShopCustomerType.GUEST, "리본 문구 꼭 확인\n전화 선호", 9L, "김관리",
            now, now.minusDays(3), now);
    }

    @Test
    void 고객_관리_API는_인증이_필요하다() throws Exception {
        mvc.perform(get("/api/brands/1/customers")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/customers/55")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/brands/1/customers/55/memo").contentType(MediaType.APPLICATION_JSON).content("{\"memo\":\"x\"}"))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/customers").header("Authorization", limited())).andExpect(status().isForbidden());
        verifyNoInteractions(customerUseCase);
    }

    @Test
    void 고객_연락처_API는_관리자_인증이_필요하고_회원_토큰은_거부한다() throws Exception {
        mvc.perform(get("/api/brands/1/customers/55/contacts")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/brands/1/customers/55/contacts").contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"김대리\",\"phone\":\"01011112222\"}")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/brands/1/customers/55/contacts/3")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/customers/55/contacts").header("Authorization", limited()))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/brands/1/customers/55/contacts").header("Authorization", customer(9L, 1L)))
            .andExpect(status().isForbidden());
        verifyNoInteractions(contactUseCase);
    }

    @Test
    void 고객_연락처_추가는_201_과_숫자만_번호를_준다() throws Exception {
        var contact = com.greenlink.shopcore.domain.customer.model.CustomerContact.restore(3L, 1L, 55L, "김대리",
            "01011112222", "총무팀", LocalDateTime.of(2026, 12, 25, 10, 0), LocalDateTime.of(2026, 12, 25, 10, 0));
        when(contactUseCase.add(any(), eq(1L), eq(55L), argThat(c -> "김대리".equals(c.name())))).thenReturn(contact);

        mvc.perform(post("/api/brands/1/customers/55/contacts").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"김대리\",\"phone\":\"010-1111-2222\",\"memo\":\"총무팀\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(3))
            .andExpect(jsonPath("$.phone").value("01011112222"))
            .andExpect(jsonPath("$.memo").value("총무팀"));
        mvc.perform(delete("/api/brands/1/customers/55/contacts/3").header("Authorization", brandAdmin()))
            .andExpect(status().isNoContent());
        verify(contactUseCase).delete(any(), eq(1L), eq(55L), eq(3L));
    }

    @Test
    void 내_보내는_분_추천은_회원_토큰으로만_본다() throws Exception {
        when(memberSenderUseCase.mySenders(eq("ai-flower"), argThat(t -> t.customerId() == 9L && t.brandId() == 1L)))
            .thenReturn(List.of(new com.greenlink.shopcore.domain.customer.model.SenderSuggestion("김대리",
                "01011112222", com.greenlink.shopcore.domain.customer.model.SenderSuggestion.Source.CONTACT)));

        mvc.perform(get("/api/shop/brands/ai-flower/customers/me/senders").header("Authorization", customer(9L, 1L)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].name").value("김대리"))
            .andExpect(jsonPath("$[0].phone").value("01011112222"))
            .andExpect(jsonPath("$[0].source").value("CONTACT"));
        mvc.perform(get("/api/shop/brands/ai-flower/customers/me/senders")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/shop/brands/ai-flower/customers/me/senders").header("Authorization", superAdmin()))
            .andExpect(status().isForbidden());
    }

    @Test
    void 고객_목록은_전체_휴대폰과_결제_합계_메모_첫_줄을_준다() throws Exception {
        var stats = new com.greenlink.shopcore.domain.customer.model.CustomerOrderStats(2, 140000);
        when(customerUseCase.list(any(), eq(1L), eq("1234"),
            isNull(), eq(0), eq(20))).thenReturn(new com.greenlink.shopcore.application.customer.dto.CustomerListView(
                List.of(new com.greenlink.shopcore.application.customer.dto.CustomerSummary(customer(), stats)), 1, 0, 20));

        mvc.perform(get("/api/brands/1/customers?keyword=1234").header("Authorization", brandAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].phone").value("01012345678"))
            .andExpect(jsonPath("$.items[0].type").value("GUEST"))
            .andExpect(jsonPath("$.items[0].orderCount").value(2))
            .andExpect(jsonPath("$.items[0].paidAmount").value(140000))
            .andExpect(jsonPath("$.items[0].memoPreview").value("리본 문구 꼭 확인"))
            .andExpect(jsonPath("$.items[0].companyId").doesNotExist());
    }

    @Test
    void 고객_상세와_메모_저장은_메모_수정자와_주문_목록을_준다() throws Exception {
        var view = new com.greenlink.shopcore.application.customer.dto.CustomerDetailView(customer(),
            com.greenlink.shopcore.domain.customer.model.CustomerOrderStats.EMPTY, List.of(order()));
        when(customerUseCase.get(any(), eq(1L), eq(55L))).thenReturn(view);
        when(customerUseCase.updateMemo(any(), eq(1L), eq(55L), eq("전화 선호"))).thenReturn(view);

        mvc.perform(get("/api/brands/1/customers/55").header("Authorization", partnerAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.memo").value("리본 문구 꼭 확인\n전화 선호"))
            .andExpect(jsonPath("$.memoUpdatedByName").value("김관리"))
            .andExpect(jsonPath("$.orders[0].orderNo").value("S-20261202-ABC234"));
        mvc.perform(put("/api/brands/1/customers/55/memo").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"memo\":\"전화 선호\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(55));
    }

    @Test
    void 고객_등록_정보_수정_중복_찾기는_인증이_필요하고_거래처_정보를_준다() throws Exception {
        mvc.perform(post("/api/brands/1/customers").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/brands/1/customers/55/profile").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/customers/duplicates?phone=0255551234")).andExpect(status().isUnauthorized());
        verifyNoInteractions(customerUseCase);

        var c = customer().withProfile(com.greenlink.shopcore.domain.customer.model.CustomerProfile.basic(
                com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment.BUSINESS, "한빛건설(주)", "김과장",
                "1234567890", null, com.greenlink.shopcore.domain.order.model.PaymentTerms.MONTHLY),
            9L, "김관리", java.time.LocalDateTime.of(2026, 12, 10, 10, 0));
        var view = new com.greenlink.shopcore.application.customer.dto.CustomerDetailView(c,
            com.greenlink.shopcore.domain.customer.model.CustomerOrderStats.EMPTY, List.of());
        when(customerUseCase.register(any(), eq(1L), argThat(cmd -> "02-555-1234".equals(cmd.phone())
            && cmd.profile().segment() == com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment.BUSINESS)))
            .thenReturn(view);
        when(customerUseCase.updateProfile(any(), eq(1L), eq(55L), any())).thenReturn(view);
        when(customerUseCase.duplicates(any(), eq(1L), eq("0255551234"), eq("1234567890"))).thenReturn(
            new com.greenlink.shopcore.application.customer.dto.CustomerDuplicates(null, List.of(c)));

        mvc.perform(post("/api/brands/1/customers").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"phone\":\"02-555-1234\",\"name\":\"한빛건설\",\"segment\":\"BUSINESS\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.profile.segment").value("BUSINESS"))
            .andExpect(jsonPath("$.profile.companyName").value("한빛건설(주)"))
            .andExpect(jsonPath("$.profile.paymentTerms").value("MONTHLY"))
            .andExpect(jsonPath("$.profile.updatedByName").value("김관리"));
        mvc.perform(put("/api/brands/1/customers/55/profile").header("Authorization", partnerAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"한빛건설\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(55));
        mvc.perform(get("/api/brands/1/customers/duplicates?phone=0255551234&bizNo=1234567890")
                .header("Authorization", brandAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.samePhone").doesNotExist())
            .andExpect(jsonPath("$.sameBizNo[0].companyName").value("한빛건설(주)"));
        when(customerUseCase.list(any(), eq(1L), any(), any(), eq(0), eq(20))).thenReturn(
            new com.greenlink.shopcore.application.customer.dto.CustomerListView(List.of(), 0, 0, 20));
        mvc.perform(get("/api/brands/1/customers?segment=BUSINESS").header("Authorization", brandAdmin()))
            .andExpect(status().isOk());
        verify(customerUseCase).list(any(), eq(1L), any(),
            eq(com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment.BUSINESS), eq(0), eq(20));
    }

    @Test
    void 고객_메모가_너무_길거나_권한이_없으면_거부한다() throws Exception {
        mvc.perform(put("/api/brands/1/customers/55/memo").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"memo\":\"" + "가".repeat(2001) + "\"}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(customerUseCase);

        when(customerUseCase.get(any(), eq(2L), anyLong()))
            .thenThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED));
        when(customerUseCase.get(any(), eq(1L), eq(99L)))
            .thenThrow(new ShopBusinessException(ShopErrorCode.CUSTOMER_NOT_FOUND));
        mvc.perform(get("/api/brands/2/customers/55").header("Authorization", brandAdmin())).andExpect(status().isForbidden());
        mvc.perform(get("/api/brands/1/customers/99").header("Authorization", brandAdmin())).andExpect(status().isNotFound());
    }

    @Test
    void 상담_기록_API는_인증이_필요하고_접속_식별자는_내리지_않는다() throws Exception {
        String cid = "11111111-2222-3333-4444-555555555555";
        String base = "/api/brands/1/customers/55/conversations";
        mvc.perform(get(base)).andExpect(status().isUnauthorized());
        mvc.perform(get(base + "/" + cid)).andExpect(status().isUnauthorized());
        mvc.perform(get(base).header("Authorization", limited())).andExpect(status().isForbidden());
        verifyNoInteractions(conversationQueryUseCase);

        var now = java.time.LocalDateTime.of(2026, 12, 5, 10, 0);
        when(conversationQueryUseCase.listForCustomer(any(), eq(1L), eq(55L), eq(0), eq(20)))
            .thenReturn(new com.greenlink.shopcore.domain.conversation.model.ConversationSummaryPage(List.of(
                new com.greenlink.shopcore.domain.conversation.model.ConversationSummary(cid, now, now.plusMinutes(3), 12,
                    "S-20261205-ABC234", 1, "[부고] 가상의 고 홍길순님")), 1, 0, 20));
        mvc.perform(get(base).header("Authorization", brandAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].conversationId").value(cid))
            .andExpect(jsonPath("$.items[0].problemCount").value(1))
            .andExpect(jsonPath("$.items[0].orderNo").value("S-20261205-ABC234"));

        when(conversationQueryUseCase.getForCustomer(any(), eq(1L), eq(55L), eq(cid))).thenReturn(List.of(
            new com.greenlink.shopcore.domain.conversation.model.ConversationLog(1L, 1L, cid, "session:secret",
                com.greenlink.shopcore.domain.conversation.model.ConversationStage.HOME,
                com.greenlink.shopcore.domain.conversation.model.ConversationRole.CUSTOMER,
                com.greenlink.shopcore.domain.conversation.model.ConversationLogKind.READ_EVENT, "부고 문자",
                "{\"status\":\"READ\"}", null, now)));
        mvc.perform(get(base + "/" + cid).header("Authorization", partnerAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.lines[0].kind").value("READ_EVENT"))
            .andExpect(jsonPath("$.lines[0].detail").value("{\"status\":\"READ\"}"))
            .andExpect(jsonPath("$.lines[0].userKey").doesNotExist());

        when(conversationQueryUseCase.getForCustomer(any(), eq(2L), any(), any()))
            .thenThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED));
        mvc.perform(get("/api/brands/2/customers/55/conversations/" + cid).header("Authorization", brandAdmin()))
            .andExpect(status().isForbidden());
    }

    @Test
    void 운영자_주문_조회는_접근_불가_브랜드면_403_없는_주문이면_404이다() throws Exception {
        when(orderManagementUseCase.get(any(), eq(2L), anyLong()))
            .thenThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED));
        when(orderManagementUseCase.get(any(), eq(1L), eq(99L)))
            .thenThrow(new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));

        mvc.perform(get("/api/brands/2/orders/5").header("Authorization", brandAdmin())).andExpect(status().isForbidden());
        mvc.perform(get("/api/brands/1/orders/99").header("Authorization", brandAdmin())).andExpect(status().isNotFound());
    }

    @Test
    void 온우림_상품_관리_API는_인증이_필요하다() throws Exception {
        mvc.perform(get("/api/brands/1/onurim-products")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/onurim-products/vendors")).andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/brands/1/onurim-products/5").contentType(MediaType.APPLICATION_JSON)
            .content("{\"salePrice\":1000,\"displayYn\":false}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/brands/1/onurim-products/refresh")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/brands/1/onurim-products/bulk-margin/apply")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/onurim-products").header("Authorization", limited()))
            .andExpect(status().isForbidden());
        verifyNoInteractions(saleSettingManagementUseCase, saleSettingSyncUseCase);
    }

    @Test
    void 온우림_상품_목록은_필터를_넘기고_관리자_정보를_담은_actor로_호출한다() throws Exception {
        when(saleSettingManagementUseCase.list(any(), anyLong(), any()))
            .thenReturn(new SaleSettingPage(List.of(saleSetting(1, null, false)), 1, 0, 50));

        mvc.perform(get("/api/brands/1/onurim-products?vendorCompanyId=3&status=NO_SALE_PRICE&keyword=근조")
                .header("Authorization", partnerAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total").value(1))
            .andExpect(jsonPath("$.items[0].onurimPrice").value(50000));

        verify(saleSettingManagementUseCase).list(new ManagementActor(5L, 7L, ShopRole.PARTNER_ADMIN), 1L,
            new SaleSettingFilter(3L, SaleSettingFilter.Status.NO_SALE_PRICE, "근조", 0, 50));
    }

    @Test
    void 판매금액이_0이하거나_너무_크면_400이고_서비스를_호출하지_않는다() throws Exception {
        for (String body : new String[] {"{\"salePrice\":0,\"displayYn\":false}",
            "{\"salePrice\":-1,\"displayYn\":false}", "{\"salePrice\":2000000000,\"displayYn\":false}"}) {
            mvc.perform(patch("/api/brands/1/onurim-products/5").header("Authorization", partnerAdmin())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        }
        verify(saleSettingManagementUseCase, never()).updateSale(any(), anyLong(), anyLong(), any(), anyBoolean());
    }

    @Test
    void 새로고침은_동기화를_호출하고_결과_건수를_돌려준다() throws Exception {
        when(saleSettingSyncUseCase.syncBrand(any(), anyLong())).thenReturn(new SyncResult(2, 1, 0, 0, 0));

        mvc.perform(post("/api/brands/1/onurim-products/refresh").header("Authorization", partnerAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.created").value(2));

        verify(saleSettingSyncUseCase).syncBrand(new ManagementActor(5L, 7L, ShopRole.PARTNER_ADMIN), 1L);
    }

    @Test
    void 동기화가_이미_진행_중이면_409다() throws Exception {
        when(saleSettingSyncUseCase.syncBrand(any(), anyLong()))
            .thenThrow(new ShopBusinessException(ShopErrorCode.SALE_SETTING_SYNC_RUNNING));

        mvc.perform(post("/api/brands/1/onurim-products/refresh").header("Authorization", partnerAdmin()))
            .andExpect(status().isConflict());
    }

    @Test
    void 판매금액_저장이_동시_수정과_충돌하면_409와_안내_코드를_돌려준다() throws Exception {
        when(saleSettingManagementUseCase.updateSale(any(), anyLong(), anyLong(), any(), anyBoolean()))
            .thenThrow(new org.springframework.orm.ObjectOptimisticLockingFailureException(
                BrandSaleSetting.class, 5L));

        mvc.perform(patch("/api/brands/1/onurim-products/5").header("Authorization", partnerAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"salePrice\":1000,\"displayYn\":false}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("SHOP_SALE_007"));
    }

    private static final String AI_KEY = "sk-ant-api03-abcdefghijklmnopqrstuvwxyz1234";

    @Test
    void 행사_읽기는_토큰없이_POST만_열려있다() throws Exception {
        when(aiReadUseCase.readEvent(eq("ai-flower"), anyString(), anyString(), any())).thenReturn(new EventReadResult(
            ReadStatus.READ, EventKind.FUNERAL, "서울아산병원 장례식장", "", "2026-12-05T09:00", "김영희", "",
            List.of(), java.util.Map.of(), List.of("address"),
            com.greenlink.shopcore.application.ai.dto.ReadSource.TEXT, null));

        mvc.perform(post("/api/shop/brands/ai-flower/ai/read-event").contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\":\"빈소 서울아산병원 장례식장\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("READ"))
            .andExpect(jsonPath("$.source").value("TEXT"))
            .andExpect(jsonPath("$.failureReason").doesNotExist())
            .andExpect(jsonPath("$.event.venueName").value("서울아산병원 장례식장"))
            .andExpect(jsonPath("$.event.missingFields[0]").value("address"));
        mvc.perform(get("/api/shop/brands/ai-flower/ai/read-event")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/shop/brands/ai-flower/ai/other")).andExpect(status().isUnauthorized());
    }

    @Test
    void 행사_읽기는_빈_본문과_너무_긴_본문을_400으로_거부한다() throws Exception {
        mvc.perform(post("/api/shop/brands/ai-flower/ai/read-event").contentType(MediaType.APPLICATION_JSON)
            .content("{\"text\":\"\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/shop/brands/ai-flower/ai/read-event").contentType(MediaType.APPLICATION_JSON)
            .content("{\"text\":\"" + "가".repeat(2001) + "\"}")).andExpect(status().isBadRequest());
        verifyNoInteractions(aiReadUseCase);
    }

    @Test
    void 행사_읽기_한도_초과와_미설정은_429_503으로_매핑된다() throws Exception {
        when(aiReadUseCase.readEvent(eq("limited"), anyString(), anyString(), any()))
            .thenThrow(new ShopBusinessException(ShopErrorCode.AI_RATE_LIMITED));
        when(aiReadUseCase.readEvent(eq("nokey"), anyString(), anyString(), any()))
            .thenThrow(new ShopBusinessException(ShopErrorCode.AI_NOT_CONFIGURED));

        mvc.perform(post("/api/shop/brands/limited/ai/read-event").contentType(MediaType.APPLICATION_JSON)
            .content("{\"text\":\"x\"}")).andExpect(status().isTooManyRequests());
        mvc.perform(post("/api/shop/brands/nokey/ai/read-event").contentType(MediaType.APPLICATION_JSON)
            .content("{\"text\":\"x\"}")).andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.code").value("SHOP_AI_004"));
    }

    @Test
    void 캡처_이미지_읽기는_공개이고_대화_기록에는_이미지_대신_표시만_남긴다() throws Exception {
        when(aiReadUseCase.readEventImage(eq("ai-flower"), eq("/9j/4AAQ"), eq("3호실이요"), anyString(), any()))
            .thenReturn(new com.greenlink.shopcore.application.ai.dto.EventReadResult(
                com.greenlink.shopcore.application.ai.dto.ReadStatus.PARTIAL,
                com.greenlink.shopcore.application.ai.dto.EventKind.FUNERAL, "가상 장례식장", "", "", "", "",
                List.of(), java.util.Map.of(), List.of("address", "scheduledAt", "targetName"),
                com.greenlink.shopcore.application.ai.dto.ReadSource.IMAGE, null));

        mvc.perform(post("/api/shop/brands/ai-flower/ai/read-event-image").header("X-Wreath-Conversation", CONVERSATION)
                .contentType(MediaType.APPLICATION_JSON).content("{\"image\":\"/9j/4AAQ\",\"text\":\"3호실이요\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.source").value("IMAGE"))
            .andExpect(jsonPath("$.event.venueName").value("가상 장례식장"));

        verify(conversationLogUseCase).recordAi(eq("ai-flower"), eq(CONVERSATION), isNull(),
            eq(com.greenlink.shopcore.domain.conversation.model.ConversationStage.HOME),
            eq(com.greenlink.shopcore.domain.conversation.model.ConversationLogKind.READ_EVENT), eq("[이미지] 3호실이요"),
            argThat(d -> !d.contains("/9j/4AAQ")));
    }

    @Test
    void 캡처_이미지_읽기는_빈_이미지와_너무_긴_문구를_400으로_거부하고_잘못된_이미지는_400() throws Exception {
        mvc.perform(post("/api/shop/brands/ai-flower/ai/read-event-image").contentType(MediaType.APPLICATION_JSON)
            .content("{\"image\":\"\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/shop/brands/ai-flower/ai/read-event-image").contentType(MediaType.APPLICATION_JSON)
            .content("{\"image\":\"abc\",\"text\":\"" + "가".repeat(2001) + "\"}")).andExpect(status().isBadRequest());
        verifyNoInteractions(aiReadUseCase);

        when(aiReadUseCase.readEventImage(eq("ai-flower"), eq("bad"), any(), anyString(), any()))
            .thenThrow(new ShopBusinessException(ShopErrorCode.AI_IMAGE_INVALID));
        mvc.perform(post("/api/shop/brands/ai-flower/ai/read-event-image").contentType(MediaType.APPLICATION_JSON)
                .content("{\"image\":\"bad\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("SHOP_AI_009"));
    }

    @Test
    void 대화_해석은_공개이고_결과를_그대로_돌려준다() throws Exception {
        when(aiInterpretUseCase.interpret(eq("ai-flower"), any(), anyString(), any())).thenReturn(
            com.greenlink.shopcore.application.ai.dto.InterpretResult.schedule("2026-12-05T10:00", "모레 오전 열 시"));

        mvc.perform(post("/api/shop/brands/ai-flower/ai/interpret").contentType(MediaType.APPLICATION_JSON)
                .content("{\"kind\":\"SCHEDULE\",\"text\":\"모레 오전 열 시까지요\",\"eventKind\":\"FUNERAL\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.kind").value("SCHEDULE"))
            .andExpect(jsonPath("$.understood").value(true))
            .andExpect(jsonPath("$.scheduledAt").value("2026-12-05T10:00"));
        mvc.perform(get("/api/shop/brands/ai-flower/ai/interpret")).andExpect(status().isUnauthorized());
    }

    @Test
    void 대화_해석은_종류_누락_빈_문장_긴_문장_맥락_초과를_400으로_거부한다() throws Exception {
        mvc.perform(post("/api/shop/brands/ai-flower/ai/interpret").contentType(MediaType.APPLICATION_JSON)
            .content("{\"text\":\"모레\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/shop/brands/ai-flower/ai/interpret").contentType(MediaType.APPLICATION_JSON)
            .content("{\"kind\":\"SCHEDULE\",\"text\":\"\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/shop/brands/ai-flower/ai/interpret").contentType(MediaType.APPLICATION_JSON)
            .content("{\"kind\":\"PREFERENCE\",\"text\":\"" + "가".repeat(301) + "\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/shop/brands/ai-flower/ai/interpret").contentType(MediaType.APPLICATION_JSON)
            .content("{\"kind\":\"SCHEDULE\",\"text\":\"모레\",\"knownSchedules\":[\"a\",\"b\",\"c\",\"d\",\"e\"]}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(aiInterpretUseCase);
    }

    @Test
    void AI_설정_API는_인증이_필요하고_LIMITED는_403이다() throws Exception {
        mvc.perform(get("/api/companies/7/ai-settings")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/companies/7/ai-settings").contentType(MediaType.APPLICATION_JSON)
            .content("{\"enabled\":true}")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/companies/7/ai-settings")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/companies/7/ai-settings/verify")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/companies/7/ai-settings/verify").header("Authorization", limited())).andExpect(status().isForbidden());
        mvc.perform(get("/api/companies/7/ai-settings").header("Authorization", limited())).andExpect(status().isForbidden());
        verifyNoInteractions(aiSettingUseCase);
    }

    @Test
    void AI_설정_응답에는_키_원문이_없고_마지막_4자리만_있다() throws Exception {
        when(aiSettingUseCase.put(any(), eq(7L), eq(AI_KEY), any(), eq(true)))
            .thenReturn(new AiSettingSummary(true, AiProvider.ANTHROPIC, "1234", null, true, java.time.LocalDateTime.of(2026, 12, 3, 10, 0), null));

        mvc.perform(put("/api/companies/7/ai-settings").header("Authorization", partnerAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"apiKey\":\"" + AI_KEY + "\",\"enabled\":true}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.configured").value(true))
            .andExpect(jsonPath("$.keyLast4").value("1234"))
            .andExpect(jsonPath("$.apiKey").doesNotExist())
            .andExpect(jsonPath("$.encryptedKey").doesNotExist())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(AI_KEY))));

        verify(aiSettingUseCase).put(new ManagementActor(5L, 7L, ShopRole.PARTNER_ADMIN), 7L, AI_KEY, null, true);
    }

    @Test
    void AI_설정_키_확인_응답에는_검증_결과가_담긴다() throws Exception {
        when(aiSettingUseCase.verify(any(), eq(7L)))
            .thenReturn(new AiSettingSummary(true, AiProvider.ANTHROPIC, "1234", null, true, java.time.LocalDateTime.of(2026, 12, 3, 10, 0),
                com.greenlink.shopcore.application.ai.dto.AiVerification.failure(ShopErrorCode.AI_CREDIT_LOW)));

        mvc.perform(post("/api/companies/7/ai-settings/verify").header("Authorization", partnerAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.verification.ok").value(false))
            .andExpect(jsonPath("$.verification.code").value("SHOP_AI_008"));
    }

    @Test
    void AI_설정_권한_거부는_403으로_매핑되고_삭제는_204다() throws Exception {
        when(aiSettingUseCase.get(any(), eq(9L))).thenThrow(new ShopBusinessException(ShopErrorCode.AI_SETTING_FORBIDDEN));

        mvc.perform(get("/api/companies/9/ai-settings").header("Authorization", brandAdmin()))
            .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("SHOP_AI_005"));
        mvc.perform(delete("/api/companies/7/ai-settings").header("Authorization", superAdmin()))
            .andExpect(status().isNoContent());
        verify(aiSettingUseCase).delete(new ManagementActor(1L, null, ShopRole.SUPER_ADMIN), 7L);
    }

    private static final String CONVERSATION = "0f8fad5b-d9cb-469f-a165-70867728950e";

    @Test
    void 행사_읽기는_원문과_응답을_대화_기록에_남기고_실패면_오류_코드를_남긴다() throws Exception {
        when(aiReadUseCase.readEvent(eq("ai-flower"), anyString(), anyString(), any())).thenReturn(new EventReadResult(
            ReadStatus.READ, EventKind.FUNERAL, "가상 장례식장", "", "2026-12-05T09:00", "故 가상", "",
            List.of(), java.util.Map.of(), List.of(), com.greenlink.shopcore.application.ai.dto.ReadSource.PARSER, null));
        when(aiReadUseCase.readEvent(eq("limited"), anyString(), anyString(), any()))
            .thenThrow(new ShopBusinessException(ShopErrorCode.AI_RATE_LIMITED));

        mvc.perform(post("/api/shop/brands/ai-flower/ai/read-event").header("X-Wreath-Conversation", CONVERSATION)
            .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"빈소 가상 장례식장\"}")).andExpect(status().isOk());
        mvc.perform(post("/api/shop/brands/limited/ai/read-event").header("X-Wreath-Conversation", CONVERSATION)
            .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"x\"}")).andExpect(status().isTooManyRequests());

        verify(conversationLogUseCase).recordAi(eq("ai-flower"), eq(CONVERSATION), isNull(),
            eq(com.greenlink.shopcore.domain.conversation.model.ConversationStage.HOME),
            eq(com.greenlink.shopcore.domain.conversation.model.ConversationLogKind.READ_EVENT), eq("빈소 가상 장례식장"),
            argThat(d -> d.contains("\"source\":\"PARSER\"") && d.contains("가상 장례식장")));
        verify(conversationLogUseCase).recordAi(eq("limited"), eq(CONVERSATION), isNull(), any(), any(), eq("x"),
            eq("{\"error\":\"SHOP_AI_002\"}"));
    }

    @Test
    void 일시_해석은_행사_확인_단계로_선호_해석은_꽃집_추천_단계로_기록한다() throws Exception {
        when(aiInterpretUseCase.interpret(eq("ai-flower"), any(), anyString(), any())).thenReturn(
            com.greenlink.shopcore.application.ai.dto.InterpretResult.schedule("2026-12-05T10:00", "모레"));

        mvc.perform(post("/api/shop/brands/ai-flower/ai/interpret").header("X-Wreath-Conversation", CONVERSATION)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"kind\":\"SCHEDULE\",\"text\":\"모레요\",\"eventKind\":\"FUNERAL\",\"knownSchedules\":[\"발인: 2026-12-06T09:00\"]}"))
            .andExpect(status().isOk());
        mvc.perform(post("/api/shop/brands/ai-flower/ai/interpret").header("X-Wreath-Conversation", CONVERSATION)
            .contentType(MediaType.APPLICATION_JSON).content("{\"kind\":\"PREFERENCE\",\"text\":\"싼 데\"}"))
            .andExpect(status().isOk());

        verify(conversationLogUseCase).recordAi(any(), any(), any(),
            eq(com.greenlink.shopcore.domain.conversation.model.ConversationStage.EVENT),
            eq(com.greenlink.shopcore.domain.conversation.model.ConversationLogKind.INTERPRET), eq("모레요"),
            argThat(d -> d.startsWith("{\"context\":{\"eventKind\":\"FUNERAL\",\"knownSchedules\":[\"발인: 2026-12-06T09:00\"]}")
                && d.contains("\"response\":{") && d.contains("\"scheduledAt\":\"2026-12-05T10:00\"")));
        verify(conversationLogUseCase).recordAi(any(), any(), any(),
            eq(com.greenlink.shopcore.domain.conversation.model.ConversationStage.VENDOR),
            eq(com.greenlink.shopcore.domain.conversation.model.ConversationLogKind.INTERPRET), eq("싼 데"), any());
    }

    @Test
    void 대화_메시지_저장은_토큰없이_POST만_열려있고_204를_준다() throws Exception {
        mvc.perform(post("/api/shop/brands/ai-flower/conversations/" + CONVERSATION + "/messages")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"messages\":[{\"stage\":\"EVENT\",\"role\":\"CUSTOMER\",\"text\":\"내일 오후 3시\"},"
                    + "{\"stage\":\"EVENT\",\"role\":\"CUSTOMER\",\"kind\":\"NOTICE_ACK\",\"text\":\"[v1] 안내\"}]}"))
            .andExpect(status().isNoContent());
        verify(conversationLogUseCase).recordMessages(eq("ai-flower"), eq(CONVERSATION), isNull(), anyString(),
            argThat(list -> list.size() == 2 && list.get(0).text().equals("내일 오후 3시") && list.get(0).kind() == null
                && "NOTICE_ACK".equals(list.get(1).kind())));
        mvc.perform(get("/api/shop/brands/ai-flower/conversations/" + CONVERSATION + "/messages"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void 대화_메시지는_빈_목록_21개_긴_문장을_400으로_거부한다() throws Exception {
        String url = "/api/shop/brands/ai-flower/conversations/" + CONVERSATION + "/messages";
        String one = "{\"stage\":\"EVENT\",\"role\":\"AI\",\"text\":\"a\"}";
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{\"messages\":[]}"))
            .andExpect(status().isBadRequest());
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
            .content("{\"messages\":[" + String.join(",", java.util.Collections.nCopies(21, one)) + "]}"))
            .andExpect(status().isBadRequest());
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
            .content("{\"messages\":[{\"stage\":\"EVENT\",\"role\":\"AI\",\"text\":\"" + "가".repeat(2001) + "\"}]}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(conversationLogUseCase);
    }

    @Test
    void 장소_검색은_토큰없이_POST만_열려있고_후보를_준다() throws Exception {
        when(placeSearchUseCase.search(eq("ai-flower"), eq("가상 호텔 예식장"), anyString())).thenReturn(List.of(
            new com.greenlink.shopcore.application.place.dto.PlaceCandidate("가상호텔", "서울 구로구 가상동 1",
                "서울 구로구 가상로 10", "서울", "구로구", "웨딩홀")));

        mvc.perform(post("/api/shop/brands/ai-flower/places/search")
                .contentType(MediaType.APPLICATION_JSON).content("{\"query\":\"가상 호텔 예식장\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.places[0].name").value("가상호텔"))
            .andExpect(jsonPath("$.places[0].sigungu").value("구로구"))
            .andExpect(jsonPath("$.places[0].category").doesNotExist());
        mvc.perform(get("/api/shop/brands/ai-flower/places/search")).andExpect(status().isUnauthorized());
    }

    private String customer(long customerId, long brandId) { return "Bearer " + jwt.issueCustomer(customerId, brandId); }

    private static com.greenlink.shopcore.application.customerauth.dto.CustomerMember member() {
        return new com.greenlink.shopcore.application.customerauth.dto.CustomerMember(9L, "minsu01", "김민수", "01012345678",
            null, null, null, null, false, true, false, null);
    }

    @Test
    void 회원_가입과_로그인은_토큰없이_가능하고_토큰과_회원을_준다() throws Exception {
        var session = new com.greenlink.shopcore.application.customerauth.dto.CustomerSession("tok", member());
        when(customerAuthUseCase.signup(eq("ai-flower"), any(), anyString())).thenReturn(session);
        when(customerAuthUseCase.login(eq("ai-flower"), eq("minsu01"), eq("abcd1234"), anyString())).thenReturn(session);

        mvc.perform(post("/api/shop/brands/ai-flower/customers/signup").contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginId\":\"minsu01\",\"password\":\"abcd1234\",\"name\":\"김민수\",\"phone\":\"010-1234-5678\","
                    + "\"verificationToken\":\"v\",\"age14Agreed\":true,\"termsAgreed\":true,\"privacyAgreed\":true,"
                    + "\"termsVersion\":\"v1\",\"privacyVersion\":\"v1\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.accessToken").value("tok"))
            .andExpect(jsonPath("$.member.loginId").value("minsu01"))
            .andExpect(jsonPath("$.member.passwordHash").doesNotExist());
        mvc.perform(post("/api/shop/brands/ai-flower/customers/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginId\":\"minsu01\",\"password\":\"abcd1234\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.member.name").value("김민수"));
    }

    @Test
    void 카카오_인가_주소와_카카오_로그인은_토큰없이_가능하다() throws Exception {
        when(kakaoAuthUseCase.authorizeUrl("ai-flower", "https://w/auth/kakao/callback", "st")).thenReturn("https://kauth.kakao.com/x");
        when(kakaoAuthUseCase.login(eq("ai-flower"), eq("code"), eq("https://w/auth/kakao/callback"), anyString()))
            .thenReturn(com.greenlink.shopcore.application.customerauth.dto.KakaoLoginResult.signedIn(
                new com.greenlink.shopcore.application.customerauth.dto.CustomerSession("tok", member())));

        mvc.perform(get("/api/shop/brands/ai-flower/customers/kakao/authorize-url")
                .param("redirectUri", "https://w/auth/kakao/callback").param("state", "st"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.url").value("https://kauth.kakao.com/x"));
        mvc.perform(post("/api/shop/brands/ai-flower/customers/kakao/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"code\",\"redirectUri\":\"https://w/auth/kakao/callback\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").value("tok"))
            .andExpect(jsonPath("$.phoneRequired").value(false));
    }

    @Test
    void 카카오_번호_없음은_가입_대기표를_주고_가입_마치기는_토큰없이_가능하다() throws Exception {
        when(kakaoAuthUseCase.login(eq("ai-flower"), eq("code"), eq("https://w/auth/kakao/callback"), anyString()))
            .thenReturn(com.greenlink.shopcore.application.customerauth.dto.KakaoLoginResult.signupRequired(true, false, "ticket"));
        when(kakaoAuthUseCase.completeSignup(eq("ai-flower"), eq("ticket"), isNull(), eq("010-1234-5678"), eq("vt"), anyString()))
            .thenReturn(new com.greenlink.shopcore.application.customerauth.dto.CustomerSession("tok", member()));

        mvc.perform(post("/api/shop/brands/ai-flower/customers/kakao/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"code\",\"redirectUri\":\"https://w/auth/kakao/callback\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.signupRequired").value(true))
            .andExpect(jsonPath("$.phoneRequired").value(true))
            .andExpect(jsonPath("$.nameRequired").value(false))
            .andExpect(jsonPath("$.signupTicket").value("ticket"))
            .andExpect(jsonPath("$.accessToken").doesNotExist());
        mvc.perform(post("/api/shop/brands/ai-flower/customers/kakao/complete").contentType(MediaType.APPLICATION_JSON)
                .content("{\"signupTicket\":\"ticket\",\"phone\":\"010-1234-5678\",\"verificationToken\":\"vt\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").value("tok"));
        mvc.perform(post("/api/shop/brands/ai-flower/customers/kakao/complete").contentType(MediaType.APPLICATION_JSON)
                .content("{\"signupTicket\":\"\",\"phone\":\"010-1234-5678\",\"verificationToken\":\"vt\"}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void 비밀번호_재설정은_토큰없이_가능하고_아이디를_준다() throws Exception {
        when(customerAuthUseCase.resetPassword(eq("ai-flower"), eq("01012345678"), eq("vt"), eq("abcd1234"), anyString()))
            .thenReturn("minsu01");

        mvc.perform(post("/api/shop/brands/ai-flower/customers/password-reset").contentType(MediaType.APPLICATION_JSON)
                .content("{\"phone\":\"01012345678\",\"verificationToken\":\"vt\",\"newPassword\":\"abcd1234\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.loginId").value("minsu01"))
            .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    @Test
    void 회원_가입은_필수_값이_비면_400이다() throws Exception {
        mvc.perform(post("/api/shop/brands/ai-flower/customers/signup").contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginId\":\"minsu01\",\"password\":\"abcd1234\"}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(customerAuthUseCase);
    }

    @Test
    void 내_정보는_회원_토큰으로만_볼_수_있다() throws Exception {
        when(customerAuthUseCase.me(eq("ai-flower"), argThat(t -> t.customerId() == 9L && t.brandId() == 1L))).thenReturn(member());

        mvc.perform(get("/api/shop/brands/ai-flower/customers/me").header("Authorization", customer(9L, 1L)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(9));
        mvc.perform(get("/api/shop/brands/ai-flower/customers/me")).andExpect(status().isUnauthorized());
        // 관리자 토큰으로는 회원 API 불가
        mvc.perform(get("/api/shop/brands/ai-flower/customers/me").header("Authorization", superAdmin()))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/shop/brands/ai-flower/customers/me/orders").header("Authorization", partnerAdmin()))
            .andExpect(status().isForbidden());
    }

    @Test
    void 내_정보_수정_비밀번호_변경_탈퇴는_회원_토큰으로만_한다() throws Exception {
        when(accountUseCase.updateProfile(eq("ai-flower"), argThat(t -> t.customerId() == 9L), any())).thenReturn(member());

        mvc.perform(patch("/api/shop/brands/ai-flower/customers/me").header("Authorization", customer(9L, 1L))
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"김민수\",\"marketingAgreed\":true}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.hasPassword").value(true));
        verify(accountUseCase).updateProfile(eq("ai-flower"), any(), argThat(c -> c.marketingAgreed() && !c.optionalAgreed()));
        when(accountUseCase.changePassword(eq("ai-flower"), any(), eq("abcd1234"), eq("efgh5678"), anyString()))
            .thenReturn("new-token");
        mvc.perform(post("/api/shop/brands/ai-flower/customers/me/password").header("Authorization", customer(9L, 1L))
                .contentType(MediaType.APPLICATION_JSON).content("{\"currentPassword\":\"abcd1234\",\"newPassword\":\"efgh5678\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").value("new-token"));
        mvc.perform(post("/api/shop/brands/ai-flower/customers/me/withdraw").header("Authorization", customer(9L, 1L))
                .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"abcd1234\"}"))
            .andExpect(status().isNoContent());
        verify(accountUseCase).withdraw(eq("ai-flower"), argThat(t -> t.customerId() == 9L), eq("abcd1234"), anyString());

        // 토큰 없으면 401, 관리자 토큰이면 403
        mvc.perform(patch("/api/shop/brands/ai-flower/customers/me").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"김민수\"}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/shop/brands/ai-flower/customers/me/withdraw").header("Authorization", superAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
        mvc.perform(post("/api/shop/brands/ai-flower/customers/me/password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"a\",\"newPassword\":\"b\"}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/shop/brands/ai-flower/customers/me/phone").contentType(MediaType.APPLICATION_JSON)
                .content("{\"phone\":\"01098765432\",\"verificationToken\":\"t\"}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/shop/brands/ai-flower/customers/me/phone").header("Authorization", superAdmin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"phone\":\"01098765432\",\"verificationToken\":\"t\"}")).andExpect(status().isForbidden());
    }

    @Test
    void 내_주문은_회원_토큰의_고객과_브랜드로_조회한다() throws Exception {
        when(customerAuthUseCase.myOrders(eq("ai-flower"), argThat(t -> t.customerId() == 9L && t.brandId() == 1L))).thenReturn(List.of(order()));

        mvc.perform(get("/api/shop/brands/ai-flower/customers/me/orders").header("Authorization", customer(9L, 1L)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].order.orderNo").value("S-20261202-ABC234"))
            // 본인 주문이라 진행 상태 재조회용 휴대폰은 있고, 원가·온우림 정보는 없다
            .andExpect(jsonPath("$[0].ordererPhone").exists())
            .andExpect(jsonPath("$[0].itemRefs").doesNotExist())
            .andExpect(jsonPath("$[0].order.items[0].onurimPrice").doesNotExist());
    }

    @Test
    void 회원_토큰으로는_관리자_API를_쓸_수_없다() throws Exception {
        String token = customer(9L, 1L);
        mvc.perform(get("/api/me").header("Authorization", token)).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/refresh").header("Authorization", token)).andExpect(status().isForbidden());
        mvc.perform(get("/api/menus").header("Authorization", token)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/brands").header("Authorization", token)).andExpect(status().isForbidden());
    }

    @Test
    void 로그인한_회원의_주문은_회원_고객과_브랜드를_넘긴다() throws Exception {
        when(orderUseCase.place(eq("ai-flower"), any(), anyString(), any(), any())).thenReturn(order());

        mvc.perform(post("/api/shop/brands/ai-flower/orders").header("Authorization", customer(9L, 1L))
                .contentType(MediaType.APPLICATION_JSON).content(ORDER_BODY))
            .andExpect(status().isCreated());

        verify(orderUseCase).place(eq("ai-flower"), any(), anyString(), any(),
            argThat(t -> t.customerId() == 9L && t.brandId() == 1L && t.issuedAt() != null));
    }

    @Test
    void 휴대폰_인증은_토큰없이_POST로_발송과_확인을_한다() throws Exception {
        when(phoneVerificationUseCase.confirm(eq("ai-flower"), eq("010-1234-5678"), eq("123456"), anyString()))
            .thenReturn(new com.greenlink.shopcore.application.phoneverification.dto.PhoneVerificationConfirmed("tok", 600));

        mvc.perform(post("/api/shop/brands/ai-flower/phone-verifications")
                .contentType(MediaType.APPLICATION_JSON).content("{\"phone\":\"010-1234-5678\"}"))
            .andExpect(status().isNoContent());
        org.mockito.Mockito.verify(phoneVerificationUseCase).send(eq("ai-flower"), eq("010-1234-5678"), anyString());
        mvc.perform(post("/api/shop/brands/ai-flower/phone-verifications/confirm")
                .contentType(MediaType.APPLICATION_JSON).content("{\"phone\":\"010-1234-5678\",\"code\":\"123456\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.verificationToken").value("tok"))
            .andExpect(jsonPath("$.expiresInSeconds").value(600));
        mvc.perform(get("/api/shop/brands/ai-flower/phone-verifications")).andExpect(status().isUnauthorized());
    }

    @Test
    void 휴대폰_인증_확인은_번호가_비면_400이다() throws Exception {
        mvc.perform(post("/api/shop/brands/ai-flower/phone-verifications/confirm")
                .contentType(MediaType.APPLICATION_JSON).content("{\"phone\":\"010-1234-5678\",\"code\":\" \"}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(phoneVerificationUseCase);
    }

    @Test
    void 장소_검색은_빈_검색어와_101자를_400으로_거부한다() throws Exception {
        String url = "/api/shop/brands/ai-flower/places/search";
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{\"query\":\" \"}"))
            .andExpect(status().isBadRequest());
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{\"query\":\"" + "가".repeat(101) + "\"}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(placeSearchUseCase);
    }

    @Test
    void 지역_꽃집_조회는_공개이고_원가_메모를_내려보내지_않는다() throws Exception {
        var product = com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting.of(11L, 1L, 1011L, 3L, 70000L, true,
            "가게A", "근조 3단", "MEMORIAL", 1, "내부 메모", 50000, true, false, true, true, null);
        when(customerVendorQueryUseCase.vendors("ai-flower", "서울", "구로구")).thenReturn(List.of(
            new com.greenlink.shopcore.application.vendor.dto.CustomerVendor(3L, "가게A", 70000, List.of(product))));
        when(customerVendorQueryUseCase.regions("ai-flower")).thenReturn(List.of(
            new com.greenlink.shopcore.application.vendor.dto.RegionGroup("서울", false, List.of("구로구"))));

        mvc.perform(get("/api/shop/brands/ai-flower/vendors").param("sido", "서울").param("sigungu", "구로구"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(3))
            .andExpect(jsonPath("$[0].minPrice").value(70000))
            .andExpect(jsonPath("$[0].products[0].id").value(11))
            .andExpect(jsonPath("$[0].products[0].salePrice").value(70000))
            .andExpect(jsonPath("$[0].products[0].memo").doesNotExist())
            .andExpect(jsonPath("$[0].products[0].onurimPrice").doesNotExist());
        mvc.perform(get("/api/shop/brands/ai-flower/regions"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].sido").value("서울"))
            .andExpect(jsonPath("$[0].whole").value(false))
            .andExpect(jsonPath("$[0].sigunguList[0]").value("구로구"));
    }

    @Test
    void 꽃집_조회에서_시도가_없으면_400() throws Exception {
        when(customerVendorQueryUseCase.vendors(eq("ai-flower"), isNull(), isNull()))
            .thenThrow(new ShopBusinessException(com.greenlink.shopcore.global.exception.ShopErrorCode.VENDOR_REGION_INVALID));

        mvc.perform(get("/api/shop/brands/ai-flower/vendors")).andExpect(status().isBadRequest());
    }

    @Test
    void 사이트_설정은_슈퍼관리자만_쓰고_응답에_원문이_없다() throws Exception {
        var kakao = com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey.KAKAO_REST_API_KEY;
        when(siteSettingUseCase.list(any())).thenReturn(List.of(
            new com.greenlink.shopcore.application.sitesetting.dto.SiteSettingItem(kakao, true, "abcd", null)));
        when(siteSettingUseCase.put(any(), eq("KAKAO_REST_API_KEY"), eq("plain-secret-abcd"))).thenReturn(
            new com.greenlink.shopcore.application.sitesetting.dto.SiteSettingItem(kakao, true, "abcd", null));
        when(siteSettingUseCase.test(any(), eq("KAKAO_REST_API_KEY"))).thenReturn(
            new com.greenlink.shopcore.application.sitesetting.dto.SiteSettingTestResult(true, "연결됐어요"));

        mvc.perform(get("/api/admin/site-settings").header("Authorization", superAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].key").value("KAKAO_REST_API_KEY"))
            .andExpect(jsonPath("$[0].provider").value("카카오"))
            .andExpect(jsonPath("$[0].secret").value(true))
            .andExpect(jsonPath("$[0].preview").value("abcd"));
        mvc.perform(put("/api/admin/site-settings/KAKAO_REST_API_KEY").header("Authorization", superAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"value\":\"plain-secret-abcd\"}"))
            .andExpect(status().isOk())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("plain-secret"))));
        mvc.perform(post("/api/admin/site-settings/KAKAO_REST_API_KEY/test").header("Authorization", superAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ok").value(true));
    }

    @Test
    void 사이트_설정은_슈퍼관리자_외에는_막는다() throws Exception {
        mvc.perform(get("/api/admin/site-settings")).andExpect(status().isUnauthorized());
        for (String token : List.of(partnerAdmin(), brandAdmin(), limited())) {
            mvc.perform(get("/api/admin/site-settings").header("Authorization", token)).andExpect(status().isForbidden());
            mvc.perform(put("/api/admin/site-settings/KAKAO_REST_API_KEY").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"value\":\"x\"}")).andExpect(status().isForbidden());
            mvc.perform(post("/api/admin/site-settings/KAKAO_REST_API_KEY/test").header("Authorization", token))
                .andExpect(status().isForbidden());
        }
        verifyNoInteractions(siteSettingUseCase);
    }

    private static com.greenlink.shopcore.application.point.dto.PointSummary pointSummary() {
        return new com.greenlink.shopcore.application.point.dto.PointSummary(4200, 2500, List.of(
            com.greenlink.shopcore.domain.point.model.PointTransaction.adjust(1L, 9L, 500, 4200, "배송 지연 보상", 6L,
                "김관리", LocalDateTime.of(2026, 12, 6, 10, 0))));
    }

    @Test
    void 내_포인트는_회원_토큰으로만_보고_처리자_이름은_빠진다() throws Exception {
        when(customerPointUseCase.myPoints(eq("ai-flower"), argThat(t -> t.customerId() == 9L && t.brandId() == 1L)))
            .thenReturn(pointSummary());

        mvc.perform(get("/api/shop/brands/ai-flower/customers/me/points").header("Authorization", customer(9L, 1L)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.balance").value(4200))
            .andExpect(jsonPath("$.pending").value(2500))
            .andExpect(jsonPath("$.items[0].reason").value("배송 지연 보상"))
            .andExpect(jsonPath("$.items[0].adminName").doesNotExist());
        mvc.perform(get("/api/shop/brands/ai-flower/customers/me/points")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/shop/brands/ai-flower/customers/me/points").header("Authorization", superAdmin()))
            .andExpect(status().isForbidden());
    }

    @Test
    void 관리자_포인트_조회와_지급_차감은_사유가_필요하고_고객_토큰으로는_못_한다() throws Exception {
        when(pointManagementUseCase.history(any(), eq(1L), eq(55L))).thenReturn(pointSummary());
        when(pointManagementUseCase.adjust(any(), eq(1L), eq(55L), eq(-300L), eq("잘못 지급"))).thenReturn(pointSummary());

        mvc.perform(get("/api/brands/1/customers/55/points").header("Authorization", brandAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].adminName").value("김관리"));
        mvc.perform(post("/api/brands/1/customers/55/points/adjust").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":-300,\"reason\":\"잘못 지급\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.balance").value(4200));
        mvc.perform(post("/api/brands/1/customers/55/points/adjust").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":500,\"reason\":\" \"}"))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/api/brands/1/customers/55/points/adjust").header("Authorization", customer(9L, 1L))
                .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":500,\"reason\":\"지급\"}"))
            .andExpect(status().isForbidden());
        verify(pointManagementUseCase).adjust(any(), eq(1L), eq(55L), eq(-300L), eq("잘못 지급"));
        verify(pointManagementUseCase, never()).adjust(any(), anyLong(), anyLong(), eq(500L), any());
    }

    @Test
    void 결제창_설정과_결제_승인은_토큰없이_가능하다() throws Exception {
        when(paymentUseCase.config("ai-flower"))
            .thenReturn(new com.greenlink.shopcore.application.payment.dto.PaymentConfig("test_gck_abc"));
        when(paymentUseCase.confirm(eq("ai-flower"), eq("S-20261202-ABC234"), eq("pk_1"), eq(120000L), anyString()))
            .thenReturn(order());

        mvc.perform(get("/api/shop/brands/ai-flower/payment-config"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.clientKey").value("test_gck_abc"));
        mvc.perform(post("/api/shop/brands/ai-flower/orders/S-20261202-ABC234/payment/confirm")
                .contentType(MediaType.APPLICATION_JSON).content("{\"paymentKey\":\"pk_1\",\"amount\":120000}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.orderNo").value("S-20261202-ABC234"));
        mvc.perform(post("/api/shop/brands/ai-flower/orders/S-20261202-ABC234/payment/confirm")
                .contentType(MediaType.APPLICATION_JSON).content("{\"paymentKey\":\"\",\"amount\":120000}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void 결제_거절_사유는_토스_문구로_내려준다() throws Exception {
        when(paymentUseCase.confirm(eq("ai-flower"), eq("S-1"), eq("pk_1"), eq(1000L), anyString()))
            .thenThrow(new com.greenlink.shopcore.global.exception.ShopBusinessException(
                com.greenlink.shopcore.global.exception.ShopErrorCode.PAYMENT_FAILED, "카드 한도가 초과되었습니다."));

        mvc.perform(post("/api/shop/brands/ai-flower/orders/S-1/payment/confirm")
                .contentType(MediaType.APPLICATION_JSON).content("{\"paymentKey\":\"pk_1\",\"amount\":1000}"))
            .andExpect(status().is(402))
            .andExpect(jsonPath("$.code").value("SHOP_PAY_005"))
            .andExpect(jsonPath("$.message").value("카드 한도가 초과되었습니다."));
    }

    // ── 메뉴 기반 API 권한(#1064) ──

    private void menus(com.greenlink.shopcore.domain.menu.model.ShopMenu... menus) {
        when(shopMenuRepository.findAll()).thenReturn(List.of(menus));
        menuApiAccessCache.onMenusChanged(new com.greenlink.shopcore.application.menu.dto.ShopMenusChangedEvent());
    }

    private static com.greenlink.shopcore.domain.menu.model.ShopMenu menu(long id, String url, Set<ShopRole> roles, String... patterns) {
        return com.greenlink.shopcore.domain.menu.model.ShopMenu.of(id, null, "메뉴" + id, url, null, (int) id, roles, List.of(patterns));
    }

    @Test
    void 메뉴_권한이_있는_역할은_그_메뉴_API를_쓸_수_있다() throws Exception {
        when(customerUseCase.list(any(), eq(1L), any(), any(), eq(0), eq(20))).thenReturn(
            new com.greenlink.shopcore.application.customer.dto.CustomerListView(List.of(), 0, 0, 20));
        menus(menu(12, "/customers", Set.of(ShopRole.BRAND_ADMIN, ShopRole.PARTNER_ADMIN), "/api/brands/*/customers/**", "GET /api/brands/*/customers"));

        mvc.perform(get("/api/brands/1/customers").header("Authorization", brandAdmin())).andExpect(status().isOk());
    }

    @Test
    void 메뉴_권한이_없는_역할은_403이고_서비스를_부르지_않는다() throws Exception {
        menus(menu(12, "/customers", Set.of(ShopRole.PARTNER_ADMIN), "/api/brands/*/customers/**", "/api/brands/*/customers"));

        mvc.perform(get("/api/brands/1/customers").header("Authorization", brandAdmin()))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("SHOP_AUTH_403"));
        mvc.perform(put("/api/brands/1/customers/55/memo").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"memo\":\"x\"}"))
            .andExpect(status().isForbidden());
        verifyNoInteractions(customerUseCase);
    }

    @Test
    void 메뉴_권한을_다시_주면_배포_없이_바로_열린다() throws Exception {
        when(customerUseCase.list(any(), eq(1L), any(), any(), eq(0), eq(20))).thenReturn(
            new com.greenlink.shopcore.application.customer.dto.CustomerListView(List.of(), 0, 0, 20));
        menus(menu(12, "/customers", Set.of(ShopRole.PARTNER_ADMIN), "/api/brands/*/customers"));
        mvc.perform(get("/api/brands/1/customers").header("Authorization", brandAdmin())).andExpect(status().isForbidden());

        menus(menu(12, "/customers", Set.of(ShopRole.PARTNER_ADMIN, ShopRole.BRAND_ADMIN), "/api/brands/*/customers"));
        mvc.perform(get("/api/brands/1/customers").header("Authorization", brandAdmin())).andExpect(status().isOk());
    }

    @Test
    void 슈퍼관리자는_메뉴_권한과_무관하게_통과한다() throws Exception {
        when(customerUseCase.list(any(), eq(1L), any(), any(), eq(0), eq(20))).thenReturn(
            new com.greenlink.shopcore.application.customer.dto.CustomerListView(List.of(), 0, 0, 20));
        menus(menu(12, "/customers", Set.of(ShopRole.PARTNER_ADMIN), "/api/brands/*/customers"));

        mvc.perform(get("/api/brands/1/customers").header("Authorization", superAdmin())).andExpect(status().isOk());
    }

    @Test
    void 메뉴에_없는_API는_미연결_모드가_DENY면_거절하고_기본은_허용한다() throws Exception {
        when(customerUseCase.list(any(), eq(1L), any(), any(), eq(0), eq(20))).thenReturn(
            new com.greenlink.shopcore.application.customer.dto.CustomerListView(List.of(), 0, 0, 20));
        menus(menu(1, "/dashboard", Set.of(ShopRole.BRAND_ADMIN), "/api/brands/*/dashboard"));
        mvc.perform(get("/api/brands/1/customers").header("Authorization", brandAdmin())).andExpect(status().isOk());

        when(siteSettingQuery.value(com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey.MENU_API_UNMAPPED_MODE))
            .thenReturn(java.util.Optional.of("DENY"));
        mvc.perform(get("/api/brands/1/customers").header("Authorization", brandAdmin())).andExpect(status().isForbidden());
    }

    @Test
    void 공통_API는_메뉴와_무관하고_미연결_DENY여도_열려_있다() throws Exception {
        when(siteSettingQuery.value(any())).thenReturn(java.util.Optional.of("DENY"));
        menus(menu(1, "/dashboard", Set.of(ShopRole.SUPER_ADMIN), "/api/brands/*/dashboard"));

        mvc.perform(get("/api/menus").header("Authorization", brandAdmin())).andExpect(status().isOk());
        mvc.perform(get("/api/brands").header("Authorization", brandAdmin())).andExpect(status().isOk());
    }

    @Test
    void 정식_토큰이_아니면_메뉴_권한이_있어도_거절한다() throws Exception {
        menus(menu(12, "/customers", Set.of(ShopRole.PARTNER_ADMIN, ShopRole.BRAND_ADMIN), "/api/brands/*/customers"));
        mvc.perform(get("/api/brands/1/customers").header("Authorization", limited())).andExpect(status().isForbidden());
    }

    @Test
    void 슈퍼_전용_API는_메뉴에서_역할을_줘도_슈퍼만_된다() throws Exception {
        menus(menu(10, "/settings/menus", Set.of(ShopRole.SUPER_ADMIN, ShopRole.PARTNER_ADMIN), "/api/admin/menus/**", "/api/admin/menus"));
        mvc.perform(get("/api/admin/menus").header("Authorization", partnerAdmin())).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/menus").header("Authorization", superAdmin())).andExpect(status().isOk());
    }

    // ── 관리자 현재 상태로 인증(#1066) ──

    private void adminState(long adminId, ShopRole role, ShopAdminStatus status) {
        when(adminAccessState.current(adminId)).thenReturn(java.util.Optional.of(
            new com.greenlink.shopcore.application.access.dto.AdminAccessState(adminId + 100, role, 7L, status, Set.of(1L))));
    }

    @Test
    void 정지된_관리자는_토큰이_남아_있어도_401() throws Exception {
        adminState(5L, ShopRole.PARTNER_ADMIN, ShopAdminStatus.SUSPENDED);
        mvc.perform(get("/api/brands/1/customers").header("Authorization", partnerAdmin())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/members").header("Authorization", partnerAdmin())).andExpect(status().isUnauthorized());
        verifyNoInteractions(customerUseCase);
    }

    @Test
    void 관리자_행이_없어진_토큰은_401() throws Exception {
        when(adminAccessState.current(5L)).thenReturn(java.util.Optional.empty());
        mvc.perform(get("/api/menus").header("Authorization", partnerAdmin())).andExpect(status().isUnauthorized());
    }

    @Test
    void 역할이_바뀌면_토큰이_아니라_현재_역할로_메뉴_권한을_본다() throws Exception {
        when(customerUseCase.list(any(), eq(1L), any(), any(), eq(0), eq(20))).thenReturn(
            new com.greenlink.shopcore.application.customer.dto.CustomerListView(List.of(), 0, 0, 20));
        menus(menu(12, "/customers", Set.of(ShopRole.PARTNER_ADMIN), "/api/brands/*/customers"));
        mvc.perform(get("/api/brands/1/customers").header("Authorization", partnerAdmin())).andExpect(status().isOk());

        adminState(5L, ShopRole.BRAND_ADMIN, ShopAdminStatus.APPROVED);
        mvc.perform(get("/api/brands/1/customers").header("Authorization", partnerAdmin())).andExpect(status().isForbidden());
    }

    @Test
    void 서비스에는_DB_기준_역할과_회사가_전달된다() throws Exception {
        when(adminAccessState.current(5L)).thenReturn(java.util.Optional.of(
            new com.greenlink.shopcore.application.access.dto.AdminAccessState(105L, ShopRole.BRAND_ADMIN, 9L,
                ShopAdminStatus.APPROVED, Set.of(1L))));
        when(customerUseCase.list(any(), eq(1L), any(), any(), eq(0), eq(20))).thenReturn(
            new com.greenlink.shopcore.application.customer.dto.CustomerListView(List.of(), 0, 0, 20));
        mvc.perform(get("/api/brands/1/customers").header("Authorization", partnerAdmin())).andExpect(status().isOk());
        verify(customerUseCase).list(argThat(a -> a.role() == ShopRole.BRAND_ADMIN && Long.valueOf(9L).equals(a.companyId())),
            eq(1L), any(), any(), eq(0), eq(20));
    }

    @Test
    void 슈퍼관리자와_임시_토큰은_상태_조회를_하지_않는다() throws Exception {
        mvc.perform(get("/api/menus").header("Authorization", superAdmin())).andExpect(status().isOk());
        mvc.perform(get("/api/me").header("Authorization", limited())).andExpect(status().isOk());
        verify(adminAccessState, never()).current(1L);
        verify(adminAccessState, never()).current(5L);
    }

    @Test
    void 직원_주문_접수는_새로_만들면_201_같은_고유키_재요청이면_200이고_고유키가_전달된다() throws Exception {
        var details = new com.greenlink.shopcore.domain.order.model.ShopOrderDetails("한빛건설", "025551234", "김현우",
            null, null, "3호실", java.time.LocalDateTime.of(2026, 12, 10, 10, 0), null, null, "장례식장", null, null, null, null);
        var order = com.greenlink.shopcore.domain.order.model.ShopOrder.receive(1L, 7L, "S-20261209-AAA111", details,
            List.of(com.greenlink.shopcore.domain.order.model.ShopOrderItem.direct("근조 바구니", "대", 1, 70000)),
            new com.greenlink.shopcore.domain.order.model.ShopOrderIntake(
                com.greenlink.shopcore.domain.order.model.OrderChannel.PHONE, 5L, "홍길동", null, null, null, "내부",
                null, 0, null, "key-1"),
            java.time.LocalDateTime.of(2026, 12, 9, 15, 0));
        when(intakeUseCase.receive(any(), eq(1L), any(), eq("key-1")))
            .thenReturn(new com.greenlink.shopcore.application.order.usecase.ShopOrderIntakeUseCase.Result(order, true))
            .thenReturn(new com.greenlink.shopcore.application.order.usecase.ShopOrderIntakeUseCase.Result(order, false));
        String body = "{\"channel\":\"PHONE\",\"ordererName\":\"한빛건설\",\"ordererPhone\":\"02-555-1234\","
            + "\"receiverName\":\"김현우\",\"placeName\":\"장례식장\",\"deliveryAt\":\"2026-12-10T10:00:00\","
            + "\"items\":[{\"name\":\"근조 바구니\",\"spec\":\"대\",\"quantity\":1,\"unitPrice\":70000}]}";

        mvc.perform(post("/api/brands/1/orders").header("Authorization", superAdmin()).header("Idempotency-Key", "key-1")
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("NOT_DISPATCHED"))
            .andExpect(jsonPath("$.orderStatus").value("RECEIVED"))
            .andExpect(jsonPath("$.intake.channel").value("PHONE"))
            .andExpect(jsonPath("$.items[0].direct").value(true))
            .andExpect(jsonPath("$.items[0].onurimPrice").doesNotExist());
        mvc.perform(post("/api/brands/1/orders").header("Authorization", superAdmin()).header("Idempotency-Key", "key-1")
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk());

        var cmd = org.mockito.ArgumentCaptor.forClass(com.greenlink.shopcore.application.order.dto.ReceiveOrderCommand.class);
        verify(intakeUseCase, org.mockito.Mockito.times(2)).receive(eq(new ManagementActor(1L, null, ShopRole.SUPER_ADMIN)),
            eq(1L), cmd.capture(), eq("key-1"));
        org.assertj.core.api.Assertions.assertThat(cmd.getValue().items().get(0).isDirect()).isTrue();
        org.assertj.core.api.Assertions.assertThat(cmd.getValue().adjustmentAmount()).isZero();
    }

    @Test
    void 직원_주문_접수는_경로나_상품이_없으면_400이고_서비스를_호출하지_않는다() throws Exception {
        mvc.perform(post("/api/brands/1/orders").header("Authorization", superAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"items\":[{\"name\":\"꽃\",\"quantity\":1}]}"))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/api/brands/1/orders").header("Authorization", superAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"channel\":\"PHONE\",\"items\":[]}"))
            .andExpect(status().isBadRequest());
        verify(intakeUseCase, never()).receive(any(), any(), any(), any());
    }

    // ---- #1121 월말 청구서·사업체 정보 ----

    private static com.greenlink.shopcore.application.deposit.dto.InvoiceView invoiceView() {
        var supplier = com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo.of(1L, "꽃집", "김대표", "1234567890",
            "서울", null, "국민", "123-456", "김대표", null);
        var order = new com.greenlink.shopcore.application.deposit.dto.InvoiceView.Order(5L, "S-5",
            java.time.LocalDate.of(2026, 12, 5), null, "장례식장", "김상주",
            List.of(new com.greenlink.shopcore.application.deposit.dto.InvoiceView.Item("근조화환", "3단", 1, 100000, 100000)),
            0, null, 100000, 70000, 30000);
        return new com.greenlink.shopcore.application.deposit.dto.InvoiceView(java.time.YearMonth.of(2026, 12), "샵",
            supplier, new com.greenlink.shopcore.application.deposit.dto.InvoiceView.Customer(3L, "한빛 상사", "01012345678",
                com.greenlink.shopcore.domain.customer.model.CustomerProfile.EMPTY),
            List.of(order), 100000, 70000, 30000);
    }

    @Test
    void 청구서는_인증_필요하고_월과_주문을_넘기며_엑셀을_내려준다() throws Exception {
        when(invoiceUseCase.invoice(any(), eq(1L), eq(3L), any(), any())).thenReturn(invoiceView());

        mvc.perform(get("/api/brands/1/deposits/customers/3/invoice?month=2026-12")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/deposits/customers/3/invoice?month=2026-12&orderIds=5,6").header("Authorization", partnerAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.month").value("2026-12"))
            .andExpect(jsonPath("$.supplier.businessName").value("꽃집"))
            .andExpect(jsonPath("$.supplier.empty").value(false))
            .andExpect(jsonPath("$.orders[0].items[0].spec").value("3단"))
            .andExpect(jsonPath("$.outstandingTotal").value(30000));
        org.mockito.Mockito.verify(invoiceUseCase).invoice(any(), eq(1L), eq(3L), eq(java.time.YearMonth.of(2026, 12)),
            eq(java.util.Set.of(5L, 6L)));
        mvc.perform(get("/api/brands/1/deposits/customers/3/invoice?month=2026-13").header("Authorization", partnerAdmin()))
            .andExpect(status().isBadRequest());

        mvc.perform(get("/api/brands/1/deposits/customers/3/invoice.xlsx?month=2026-12")).andExpect(status().isUnauthorized());
        byte[] xlsx = mvc.perform(get("/api/brands/1/deposits/customers/3/invoice.xlsx?month=2026-12").header("Authorization", partnerAdmin()))
            .andExpect(status().isOk())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("Content-Type",
                org.hamcrest.Matchers.startsWith("application/vnd.openxmlformats")))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("Content-Disposition",
                org.hamcrest.Matchers.containsString("attachment")))
            .andReturn().getResponse().getContentAsByteArray();
        org.assertj.core.api.Assertions.assertThat(xlsx).isNotEmpty();
    }

    @Test
    void 사업체_정보는_인증_필요하고_입력을_명령으로_넘긴다() throws Exception {
        var info = com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo.empty(1L);
        when(businessInfoUseCase.get(any(), eq(1L))).thenReturn(info);
        when(businessInfoUseCase.update(any(), eq(1L), any())).thenReturn(info);

        mvc.perform(get("/api/brands/1/business-info")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/business-info").header("Authorization", partnerAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.empty").value(true));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/brands/1/business-info")
                .header("Authorization", partnerAdmin()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"businessName\":\"꽃집\",\"bizNo\":\"123-45-67890\"}"))
            .andExpect(status().isOk());
        var captor = org.mockito.ArgumentCaptor.forClass(com.greenlink.shopcore.application.brand.dto.BusinessInfoCommand.class);
        org.mockito.Mockito.verify(businessInfoUseCase).update(any(), eq(1L), captor.capture());
        org.assertj.core.api.Assertions.assertThat(captor.getValue().bizNo()).isEqualTo("123-45-67890");
    }

    @Test
    void 배송사진은_인증_필요하고_관리자에게_사진_목록을_돌려준다() throws Exception {
        when(orderPhotoUseCase.deliveryPhotos(any(), eq(1L), eq(5L))).thenReturn(java.util.List.of(
            new com.greenlink.shopcore.application.order.port.OnurimOrderGateway.DeliveryPhoto(3L,
                "https://b.s3.amazonaws.com/orders/500/a.jpg", "SITE", true, java.time.LocalDateTime.of(2026, 12, 11, 10, 0))));

        mvc.perform(get("/api/brands/1/orders/5/delivery-photos")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/orders/5/delivery-photos").header("Authorization", brandAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].url").value("https://b.s3.amazonaws.com/orders/500/a.jpg"))
            .andExpect(jsonPath("$[0].type").value("SITE"))
            .andExpect(jsonPath("$[0].sentToCustomer").value(true));
    }

    @Test
    void 출력_기록은_인증_필요하고_요청_결과_이력을_돌려준다() throws Exception {
        var log = com.greenlink.shopcore.domain.print.model.PrintLog.request(1L, 5L,
            com.greenlink.shopcore.domain.print.model.PrintDocType.DELIVERY_RECEIPT, 6L, "김직원",
            java.time.LocalDateTime.of(2026, 12, 11, 15, 0), null, false, "왼", "오", null, false);
        when(printUseCase.request(any(), eq(1L), eq(5L), any()))
            .thenReturn(new com.greenlink.shopcore.application.print.dto.PrintRequested(log, 4L));
        when(printUseCase.resolve(any(), eq(1L), eq(5L), eq(9L), eq(false))).thenReturn(log);
        when(printUseCase.history(any(), eq(1L), eq(5L))).thenReturn(java.util.List.of(log));

        mvc.perform(get("/api/brands/1/orders/5/prints")).andExpect(status().isUnauthorized());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/brands/1/orders/5/prints")
                .header("Authorization", brandAdmin()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"docType\":\"DELIVERY_RECEIPT\",\"ribbonRight\":\"근조\",\"applyToOrder\":true,\"expectedVersion\":3}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.print.status").value("REQUESTED"))
            .andExpect(jsonPath("$.print.canResolve").value(true))
            .andExpect(jsonPath("$.orderVersion").value(4));
        var captor = org.mockito.ArgumentCaptor.forClass(com.greenlink.shopcore.application.print.dto.PrintRequestCommand.class);
        org.mockito.Mockito.verify(printUseCase).request(any(), eq(1L), eq(5L), captor.capture());
        org.assertj.core.api.Assertions.assertThat(captor.getValue().ribbonRight()).isEqualTo("근조");
        org.assertj.core.api.Assertions.assertThat(captor.getValue().ribbonLeft()).isNull();
        org.assertj.core.api.Assertions.assertThat(captor.getValue().applyToOrder()).isTrue();

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/brands/1/orders/5/prints")
                .header("Authorization", brandAdmin()).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/brands/1/orders/5/prints/9")
                .header("Authorization", brandAdmin()).contentType(MediaType.APPLICATION_JSON).content("{\"printed\":false}"))
            .andExpect(status().isOk());
        mvc.perform(get("/api/brands/1/orders/5/prints").header("Authorization", partnerAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].docType").value("DELIVERY_RECEIPT"))
            .andExpect(jsonPath("$[0].canResolve").value(false)); // 요청자(6)가 아닌 파트너(5)
    }

    @Test
    void 거래명세표_간이영수증은_로그인한_주문_관리자가_보고_결제_수단을_이름으로_준다_1129() throws Exception {
        var supplier = com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo.of(1L, "한빛꽃집", "김대표",
            "1234567890", "서울", null, null, null, null, java.time.LocalDateTime.of(2026, 12, 12, 9, 0));
        var view = new com.greenlink.shopcore.application.document.dto.OrderDocumentView("샵", supplier,
            new com.greenlink.shopcore.application.document.dto.OrderDocumentView.Buyer(null, "한빛건설", "0255551234", null),
            "S-5", java.time.LocalDate.of(2026, 12, 12), java.time.LocalDateTime.of(2026, 12, 13, 10, 0), "장례식장", "김상주",
            java.util.List.of(new com.greenlink.shopcore.application.document.dto.OrderDocumentView.Item("근조화환", "3단", 1, 70000, 70000)),
            5000, "배송비", 75000,
            java.util.List.of(new com.greenlink.shopcore.application.document.dto.OrderDocumentView.Payment(
                java.time.LocalDate.of(2026, 12, 10), com.greenlink.shopcore.domain.deposit.model.DepositMethod.TRANSFER, 50000)),
            50000, com.greenlink.shopcore.domain.order.model.DeliveryTimeType.BY, null);
        when(documentUseCase.statement(any(), eq(1L), eq(5L))).thenReturn(view);
        when(documentUseCase.simpleReceipt(any(), eq(1L), eq(5L))).thenReturn(view);

        mvc.perform(get("/api/brands/1/orders/5/documents/statement")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/orders/5/documents/simple-receipt")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/orders/5/documents/statement").header("Authorization", brandAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.supplier.businessName").value("한빛꽃집"))
            .andExpect(jsonPath("$.buyer.name").value("한빛건설"))
            .andExpect(jsonPath("$.saleTotal").value(75000));
        mvc.perform(get("/api/brands/1/orders/5/documents/simple-receipt").header("Authorization", partnerAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.payments[0].method").value("TRANSFER"))
            .andExpect(jsonPath("$.paidTotal").value(50000));
    }

    @Test
    void 적립률_API는_인증이_필요하고_설정값과_예상_포인트를_돌려준다() throws Exception {
        mvc.perform(put("/api/brands/1/customers/3/point-rate").contentType(MediaType.APPLICATION_JSON)
            .content("{\"rate\":3}")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/brands/1/products/4/point-policy").contentType(MediaType.APPLICATION_JSON)
            .content("{\"policy\":\"EXCLUDED\"}")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/orders/5/points")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/brands/1/orders/points-preview").contentType(MediaType.APPLICATION_JSON)
            .content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/brands/1/orders/5/points").header("Authorization", limited()))
            .andExpect(status().isForbidden());

        mvc.perform(put("/api/brands/1/customers/point-default-rate").contentType(MediaType.APPLICATION_JSON)
            .content("{\"rate\":1}")).andExpect(status().isUnauthorized());
        when(pointRateUseCase.brandRate(any(), eq(1L))).thenReturn(100);
        mvc.perform(put("/api/brands/1/customers/point-default-rate").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"rate\":1}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.rate").value(1));
        verify(pointRateUseCase).setBrandRate(any(), eq(1L), eq(new java.math.BigDecimal("1")));

        when(pointRateUseCase.customerRates(eq(1L), any())).thenReturn(java.util.Map.of(3L, 350));
        mvc.perform(put("/api/brands/1/customers/3/point-rate").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"rate\":3.5}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.rate").value(3.5));
        verify(pointRateUseCase).setCustomerRate(any(), eq(1L), eq(3L), eq(new java.math.BigDecimal("3.5")));

        when(pointRateUseCase.setProductPolicy(any(), eq(1L), eq(4L),
            eq(com.greenlink.shopcore.domain.point.model.ProductPointPolicy.PRODUCT_RATE), any()))
            .thenReturn(com.greenlink.shopcore.domain.point.model.ProductPointSetting.of(4L,
                com.greenlink.shopcore.domain.point.model.ProductPointPolicy.PRODUCT_RATE, 1000));
        mvc.perform(put("/api/brands/1/products/4/point-policy").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"policy\":\"PRODUCT_RATE\",\"rate\":10}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pointPolicy").value("PRODUCT_RATE"))
            .andExpect(jsonPath("$.pointRate").value(10));

        var plan = new com.greenlink.shopcore.domain.point.model.OrderPointPlan(null, 1L, 3L,
            List.of(new com.greenlink.shopcore.domain.point.model.OrderPointPlan.Line("own:4", "장미", 50000, 50000, 1000,
                com.greenlink.shopcore.domain.point.model.PointRateSource.PRODUCT, 5000)), 5000, "sig");
        when(pointRateUseCase.preview(any(), eq(1L), eq(3L), any(), eq(0L), eq(null))).thenReturn(plan);
        mvc.perform(post("/api/brands/1/orders/points-preview").header("Authorization", brandAdmin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"customerId\":3,\"lines\":[{\"ownProductId\":4,\"name\":\"장미\",\"lineAmount\":50000}]}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.expectedPoints").value(5000))
            .andExpect(jsonPath("$.lines[0].rate").value(10))
            .andExpect(jsonPath("$.lines[0].source").value("PRODUCT"));
    }
}
