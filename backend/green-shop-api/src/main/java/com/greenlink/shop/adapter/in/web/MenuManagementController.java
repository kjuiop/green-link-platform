package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.AdminMenuResponse;
import com.greenlink.shop.adapter.in.web.dto.CreateMemberResponse;
import com.greenlink.shop.adapter.in.web.dto.MenuOrderRequest;
import com.greenlink.shop.adapter.in.web.dto.MenuRequest;
import com.greenlink.shopcore.application.menu.usecase.MenuManagementUseCase;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/menus")
public class MenuManagementController {

    private final MenuManagementUseCase menuManagementUseCase;

    public MenuManagementController(MenuManagementUseCase menuManagementUseCase) {
        this.menuManagementUseCase = menuManagementUseCase;
    }

    @GetMapping
    public List<AdminMenuResponse> list() {
        return menuManagementUseCase.list().stream().map(AdminMenuResponse::from).toList();
    }

    @PostMapping
    public ResponseEntity<CreateMemberResponse> create(@Valid @RequestBody MenuRequest request) {
        Long id = menuManagementUseCase.create(request.toCommand());
        return ResponseEntity.status(HttpStatus.CREATED).body(new CreateMemberResponse(id));
    }

    @PutMapping("/order")
    public ResponseEntity<Void> reorder(@Valid @RequestBody MenuOrderRequest request) {
        menuManagementUseCase.reorder(request.toPlacements());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> update(@PathVariable Long id, @Valid @RequestBody MenuRequest request) {
        menuManagementUseCase.update(id, request.toCommand());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        menuManagementUseCase.delete(id);
        return ResponseEntity.noContent().build();
    }
}
