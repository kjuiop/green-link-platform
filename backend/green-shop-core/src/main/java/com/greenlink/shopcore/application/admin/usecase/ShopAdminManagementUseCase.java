package com.greenlink.shopcore.application.admin.usecase;

import com.greenlink.shopcore.application.admin.dto.CreateMemberCommand;
import com.greenlink.shopcore.application.admin.dto.ShopAdminView;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.member.model.ShopAdminStatus;

import java.util.List;
import java.util.Set;

public interface ShopAdminManagementUseCase {
    List<ShopAdminView> list(ManagementActor actor, ShopAdminStatus status, Long companyId);
    void approve(ManagementActor actor, Long id, ShopRole grantedRole, Set<Long> brandIds);
    void reject(ManagementActor actor, Long id, String reason);
    void changeRole(ManagementActor actor, Long id, ShopRole newRole);
    void assignBrands(ManagementActor actor, Long id, Set<Long> brandIds);
    void suspend(ManagementActor actor, Long id);
    void resume(ManagementActor actor, Long id);
    void remove(ManagementActor actor, Long id);
    Long create(ManagementActor actor, CreateMemberCommand command);
    void reissuePasswordSetup(ManagementActor actor, Long id);
    void changeOnurimAccess(ManagementActor actor, Long id, boolean enabled);
}
