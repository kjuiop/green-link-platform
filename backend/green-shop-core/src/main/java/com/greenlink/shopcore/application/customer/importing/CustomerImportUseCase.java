package com.greenlink.shopcore.application.customer.importing;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment;

import java.util.List;
import java.util.Map;

/** 고객 엑셀 가져오기(#1220). 슈퍼관리자·파트너 관리자만(브랜드 관리자는 SHOP_CUSTOMER_010) */
public interface CustomerImportUseCase {
    /** 정리·합치기·기존 고객 비교까지 하고 저장은 하지 않는다 */
    CustomerImportPreview preview(ManagementActor actor, Long brandId, List<RawImportRow> rows);

    /** 미리보기 고객 목록의 [offset, offset+limit) 를 저장한다. 다시 보내도 같은 고객은 합치기라 두 번 들어가지 않는다 */
    CustomerImportChunkResult commit(ManagementActor actor, Long brandId, String token,
                                     Map<String, ShopCustomerSegment> segmentMap, int offset, int limit);
}
