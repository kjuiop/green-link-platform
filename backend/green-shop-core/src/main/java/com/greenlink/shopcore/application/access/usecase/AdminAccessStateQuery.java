package com.greenlink.shopcore.application.access.usecase;

import com.greenlink.shopcore.application.access.dto.AdminAccessState;

import java.util.Optional;

public interface AdminAccessStateQuery {

    /** 관리자 현재 상태. shop 관리자 행이 없으면 empty. */
    Optional<AdminAccessState> current(Long adminId);
}
