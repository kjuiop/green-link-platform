package com.greenlink.admin.adapter.in.web;

import com.greenlink.admin.global.exception.GlobalExceptionHandler;
import com.greenlink.core.application.companyfeature.dto.CompanyFeatureResult;
import com.greenlink.core.application.companyfeature.usecase.GetCompanyFeaturesUseCase;
import com.greenlink.core.application.companyfeature.usecase.UpdateCompanyFeatureUseCase;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.companyfeature.CompanyFeatureErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CompanyFeatureControllerTest {

    private final GetCompanyFeaturesUseCase getUseCase = mock(GetCompanyFeaturesUseCase.class);
    private final UpdateCompanyFeatureUseCase updateUseCase = mock(UpdateCompanyFeatureUseCase.class);

    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new CompanyFeatureController(getUseCase, updateUseCase))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void 기능_목록을_돌려준다() throws Exception {
        given(getUseCase.getFeatures(13L))
                .willReturn(List.of(new CompanyFeatureResult("SHOP_ORDER", "shop 대리 발주", true, true)));

        mvc.perform(get("/api/admin/companies/13/features"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("SHOP_ORDER"))
                .andExpect(jsonPath("$[0].enabled").value(true))
                .andExpect(jsonPath("$[0].available").value(true));
    }

    @Test
    void 기능을_변경한다() throws Exception {
        given(updateUseCase.update(13L, "SHOP_ORDER", true))
                .willReturn(new CompanyFeatureResult("SHOP_ORDER", "shop 대리 발주", true, true));

        mvc.perform(put("/api/admin/companies/13/features/SHOP_ORDER")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true));
    }

    @Test
    void enabled가_없으면_400이고_유스케이스를_호출하지_않는다() throws Exception {
        mvc.perform(put("/api/admin/companies/13/features/SHOP_ORDER")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());

        verify(updateUseCase, never()).update(anyLong(), anyString(), anyBoolean());
    }

    @Test
    void 없는_회사는_404다() throws Exception {
        given(updateUseCase.update(anyLong(), anyString(), anyBoolean()))
                .willThrow(new BusinessException(CompanyFeatureErrorCode.COMPANY_NOT_FOUND));

        mvc.perform(put("/api/admin/companies/99/features/SHOP_ORDER")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":true}"))
                .andExpect(status().isNotFound());
    }
}
