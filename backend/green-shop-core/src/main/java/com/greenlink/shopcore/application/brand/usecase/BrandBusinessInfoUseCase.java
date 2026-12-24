package com.greenlink.shopcore.application.brand.usecase;

import com.greenlink.shopcore.application.brand.dto.BusinessInfoCommand;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo;

public interface BrandBusinessInfoUseCase {

    /** 없으면 빈 값 */
    BrandBusinessInfo get(ManagementActor actor, Long brandId);

    BrandBusinessInfo update(ManagementActor actor, Long brandId, BusinessInfoCommand command);
}
