package com.greenlink.shopcore.domain.member.port;

import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.member.model.ShopAdminMember;
import com.greenlink.shopcore.domain.member.model.ShopAdminStatus;

import java.util.List;
import java.util.Optional;

public interface ShopAdminMemberRepository {
    Optional<ShopAdminMember> findById(Long id);
    List<ShopAdminMember> findAllByIds(java.util.Collection<Long> ids);
    Optional<ShopAdminMember> findByAdminId(Long adminId);
    List<ShopAdminMember> findAll(ShopAdminStatus status);
    List<ShopAdminMember> findAllByCompanyId(Long companyId, ShopAdminStatus status);
    boolean existsApprovedByCompanyId(Long companyId);
    long countApprovedByCompanyIdAndRole(Long companyId, ShopRole role);
    ShopAdminMember save(ShopAdminMember member);
}
