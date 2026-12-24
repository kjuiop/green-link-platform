package com.greenlink.shopcore.application.menu;

import com.greenlink.shopcore.application.menu.dto.MenuCommand;
import com.greenlink.shopcore.application.menu.dto.MenuPlacement;
import com.greenlink.shopcore.application.menu.service.MenuManagementService;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.menu.model.ShopMenu;
import com.greenlink.shopcore.domain.menu.port.ShopMenuRepository;
import com.greenlink.shopcore.global.exception.ErrorCode;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MenuManagementServiceTest {

    private static final Set<ShopRole> SUPER = Set.of(ShopRole.SUPER_ADMIN);
    private static final Set<ShopRole> PARTNER = Set.of(ShopRole.PARTNER_ADMIN);

    @Mock com.greenlink.shopcore.application.audit.service.AuditRecorder audit;
    @Mock ShopMenuRepository menuRepository;
    @Mock org.springframework.context.ApplicationEventPublisher eventPublisher;

    private MenuManagementService service;

    @BeforeEach
    void setUp() {
        service = new MenuManagementService(menuRepository, eventPublisher, audit);
    }

    private void assertCode(Runnable call, ErrorCode expected) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(expected));
    }

    private ShopMenu group(Long id) {
        return ShopMenu.of(id, null, "그룹", null, null, 1, Set.of());
    }

    private ShopMenu item(Long id, Long parentId, String url, Set<ShopRole> roles) {
        return ShopMenu.of(id, parentId, "메뉴" + id, url, null, 1, roles);
    }

    private MenuCommand cmd(String name, String url, Long parentId, Integer sortOrder, Set<ShopRole> roles) {
        return new MenuCommand(name, url, null, parentId, sortOrder, roles);
    }

    @Test
    void 최상위_항목을_만든다() {
        given(menuRepository.save(any())).willAnswer(i -> ShopMenu.of(20L, null, "새", "/new", null, 0, PARTNER));

        Long id = service.create(cmd("새", "/new", null, null, PARTNER));

        assertThat(id).isEqualTo(20L);
        ArgumentCaptor<ShopMenu> saved = ArgumentCaptor.forClass(ShopMenu.class);
        verify(menuRepository).save(saved.capture());
        assertThat(saved.getValue().getSortOrder()).isZero();
    }

    @Test
    void 그룹_아래에_항목을_만들_수_있다() {
        given(menuRepository.findById(10L)).willReturn(Optional.of(group(10L)));
        given(menuRepository.save(any())).willAnswer(i -> ShopMenu.of(21L, 10L, "새", "/new", null, 1, PARTNER));

        assertThat(service.create(cmd("새", "/new", 10L, 1, PARTNER))).isEqualTo(21L);
    }

    @Test
    void 항목_아래에는_만들_수_없고_없는_상위는_404다() {
        given(menuRepository.findById(11L)).willReturn(Optional.of(item(11L, null, "/a", PARTNER)));
        given(menuRepository.findById(99L)).willReturn(Optional.empty());

        assertCode(() -> service.create(cmd("새", "/new", 11L, 1, PARTNER)), ShopErrorCode.MENU_INVALID);
        assertCode(() -> service.create(cmd("새", "/new", 99L, 1, PARTNER)), ShopErrorCode.MENU_NOT_FOUND);
        verify(menuRepository, never()).save(any());
    }

    @Test
    void 잘못된_입력은_저장되지_않는다() {
        assertCode(() -> service.create(cmd("새", "no-slash", null, null, PARTNER)), ShopErrorCode.MENU_INVALID);
        assertCode(() -> service.create(cmd("새", "/new", null, null, Set.of())), ShopErrorCode.MENU_INVALID);
        verify(menuRepository, never()).save(any());
    }

    @Test
    void 수정하면_내용이_바뀌고_위치는_유지된다() {
        given(menuRepository.findById(11L)).willReturn(Optional.of(item(11L, 10L, "/a", PARTNER)));

        service.update(11L, cmd("바뀜", "/b", null, null, SUPER));

        ArgumentCaptor<ShopMenu> saved = ArgumentCaptor.forClass(ShopMenu.class);
        verify(menuRepository).save(saved.capture());
        assertThat(saved.getValue().getName()).isEqualTo("바뀜");
        assertThat(saved.getValue().getUrl()).isEqualTo("/b");
        assertThat(saved.getValue().getParentId()).isEqualTo(10L);
    }

    @Test
    void 수정_때_상위와_순서도_함께_바꿀_수_있다() {
        given(menuRepository.findById(11L)).willReturn(Optional.of(item(11L, null, "/a", PARTNER)));
        given(menuRepository.findById(10L)).willReturn(Optional.of(group(10L)));

        service.update(11L, cmd("메뉴", "/a", 10L, 7, PARTNER));

        ArgumentCaptor<ShopMenu> saved = ArgumentCaptor.forClass(ShopMenu.class);
        verify(menuRepository).save(saved.capture());
        assertThat(saved.getValue().getParentId()).isEqualTo(10L);
        assertThat(saved.getValue().getSortOrder()).isEqualTo(7);
    }

    @Test
    void 자기_자신이나_항목을_상위로_옮길_수_없다() {
        given(menuRepository.findById(11L)).willReturn(Optional.of(item(11L, null, "/a", PARTNER)));

        assertCode(() -> service.update(11L, cmd("메뉴", "/a", 11L, null, PARTNER)), ShopErrorCode.MENU_INVALID);
        verify(menuRepository, never()).save(any());
    }

    @Test
    void 그룹은_다른_그룹_아래로_옮길_수_없다() {
        given(menuRepository.findById(10L)).willReturn(Optional.of(group(10L)));

        assertCode(() -> service.update(10L, cmd("그룹", null, 12L, null, Set.of())), ShopErrorCode.MENU_INVALID);
    }

    @Test
    void 보호_메뉴는_url을_바꾸거나_슈퍼관리자_역할을_뺄_수_없다() {
        given(menuRepository.findById(5L)).willReturn(Optional.of(item(5L, 10L, "/settings/menus", SUPER)));

        assertCode(() -> service.update(5L, cmd("메뉴 관리", "/other", null, null, SUPER)), ShopErrorCode.MENU_PROTECTED);
        assertCode(() -> service.update(5L, cmd("메뉴 관리", "/settings/menus", null, null, PARTNER)),
            ShopErrorCode.MENU_PROTECTED);
        verify(menuRepository, never()).save(any());
    }

    @Test
    void 보호_메뉴도_이름과_추가_역할은_바꿀_수_있다() {
        given(menuRepository.findById(5L)).willReturn(Optional.of(item(5L, 10L, "/settings/menus", SUPER)));

        service.update(5L, cmd("메뉴 설정", "/settings/menus", null, null,
            Set.of(ShopRole.SUPER_ADMIN, ShopRole.PARTNER_ADMIN)));

        verify(menuRepository).save(any());
    }

    @Test
    void 없는_메뉴는_수정_삭제할_수_없다() {
        given(menuRepository.findById(99L)).willReturn(Optional.empty());

        assertCode(() -> service.update(99L, cmd("x", "/x", null, null, SUPER)), ShopErrorCode.MENU_NOT_FOUND);
        assertCode(() -> service.delete(99L), ShopErrorCode.MENU_NOT_FOUND);
    }

    @Test
    void 항목과_빈_그룹은_삭제된다() {
        given(menuRepository.findById(11L)).willReturn(Optional.of(item(11L, null, "/a", PARTNER)));
        given(menuRepository.findById(10L)).willReturn(Optional.of(group(10L)));
        given(menuRepository.existsByParentId(10L)).willReturn(false);

        service.delete(11L);
        service.delete(10L);

        verify(menuRepository).deleteById(11L);
        verify(menuRepository).deleteById(10L);
    }

    @Test
    void 하위_항목이_있는_그룹과_보호_메뉴는_삭제할_수_없다() {
        given(menuRepository.findById(10L)).willReturn(Optional.of(group(10L)));
        given(menuRepository.existsByParentId(10L)).willReturn(true);
        given(menuRepository.findById(5L)).willReturn(Optional.of(item(5L, 10L, "/settings/menus", SUPER)));

        assertCode(() -> service.delete(10L), ShopErrorCode.MENU_HAS_CHILDREN);
        assertCode(() -> service.delete(5L), ShopErrorCode.MENU_PROTECTED);
        verify(menuRepository, never()).deleteById(any());
    }

    @Test
    void 순서_변경은_위치를_한_번에_저장한다() {
        given(menuRepository.findAll()).willReturn(List.of(
            group(10L), item(11L, null, "/a", PARTNER), item(12L, 10L, "/b", PARTNER)));

        service.reorder(List.of(new MenuPlacement(11L, 10L, 2), new MenuPlacement(12L, null, 1)));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ShopMenu>> saved = ArgumentCaptor.forClass(List.class);
        verify(menuRepository).saveAll(saved.capture());
        assertThat(saved.getValue()).extracting(ShopMenu::getId, ShopMenu::getParentId, ShopMenu::getSortOrder)
            .containsExactly(org.assertj.core.groups.Tuple.tuple(11L, 10L, 2), org.assertj.core.groups.Tuple.tuple(12L, null, 1));
    }

    @Test
    void 순서_변경에_잘못된_배치가_있으면_아무것도_저장하지_않는다() {
        given(menuRepository.findAll()).willReturn(List.of(
            group(10L), group(13L), item(11L, null, "/a", PARTNER)));

        assertCode(() -> service.reorder(List.of(new MenuPlacement(99L, null, 1))), ShopErrorCode.MENU_NOT_FOUND);
        assertCode(() -> service.reorder(List.of(new MenuPlacement(11L, 99L, 1))), ShopErrorCode.MENU_NOT_FOUND);
        assertCode(() -> service.reorder(List.of(new MenuPlacement(13L, 10L, 1))), ShopErrorCode.MENU_INVALID);
        assertCode(() -> service.reorder(List.of(new MenuPlacement(11L, 11L, 1))), ShopErrorCode.MENU_INVALID);
        verify(menuRepository, never()).saveAll(any());
    }

    // ── API 경로 패턴(#1064) ──

    @Test
    void 수정하면_API_패턴을_저장하고_권한_캐시_갱신을_알린다() {
        ShopMenu current = ShopMenu.of(5L, null, "고객", "/customers", null, 1, PARTNER, java.util.List.of("/api/old"));
        given(menuRepository.findById(5L)).willReturn(java.util.Optional.of(current));

        service.update(5L, new com.greenlink.shopcore.application.menu.dto.MenuCommand("고객", "/customers", null, null, null,
            PARTNER, java.util.List.of("/api/brands/*/customers/**")));

        org.mockito.ArgumentCaptor<ShopMenu> saved = org.mockito.ArgumentCaptor.forClass(ShopMenu.class);
        verify(menuRepository).save(saved.capture());
        assertThat(saved.getValue().getApiPatterns()).containsExactly("/api/brands/*/customers/**");
        verify(eventPublisher).publishEvent(any(com.greenlink.shopcore.application.menu.dto.ShopMenusChangedEvent.class));
    }

    @Test
    void 패턴_없이_수정하면_기존_패턴을_유지한다() {
        ShopMenu current = ShopMenu.of(5L, null, "고객", "/customers", null, 1, PARTNER, java.util.List.of("/api/old"));
        given(menuRepository.findById(5L)).willReturn(java.util.Optional.of(current));

        service.update(5L, new com.greenlink.shopcore.application.menu.dto.MenuCommand("고객 관리", "/customers", null, null, null, PARTNER));

        org.mockito.ArgumentCaptor<ShopMenu> saved = org.mockito.ArgumentCaptor.forClass(ShopMenu.class);
        verify(menuRepository).save(saved.capture());
        assertThat(saved.getValue().getApiPatterns()).containsExactly("/api/old");
    }

    @Test
    void 잘못된_패턴이면_저장하지_않고_알리지도_않는다() {
        ShopMenu current = ShopMenu.of(5L, null, "고객", "/customers", null, 1, PARTNER, java.util.List.of());
        given(menuRepository.findById(5L)).willReturn(java.util.Optional.of(current));

        assertCode(() -> service.update(5L, new com.greenlink.shopcore.application.menu.dto.MenuCommand("고객", "/customers", null, null, null,
            PARTNER, java.util.List.of("/api/auth/login"))), ShopErrorCode.MENU_API_PATTERN_INVALID);
        verify(menuRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }
}
