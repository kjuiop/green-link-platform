package com.greenlink.shopcore.domain.customer.model;

import com.greenlink.shopcore.domain.order.model.OrdererRecord;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SenderSuggestionsTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 25, 10, 0);

    private static CustomerContact contact(String name, String phone) {
        return CustomerContact.create(1L, 5L, name, phone, null, NOW);
    }

    private static OrdererRecord order(String name, String phone, int daysAgo) {
        return new OrdererRecord(name, phone, NOW.minusDays(daysAgo));
    }

    @Test
    void 연락처가_먼저_그다음_지난_주문자가_최근_순() {
        List<SenderSuggestion> out = SenderSuggestions.merge(
            List.of(contact("대표번호", "025551234")),
            List.of(order("김대리", "01011112222", 1), order("박과장", "01033334444", 3)), 20);

        assertThat(out).extracting(s -> s.name() + ":" + s.source())
            .containsExactly("대표번호:CONTACT", "김대리:ORDER", "박과장:ORDER");
    }

    @Test
    void 지난_주문의_같은_번호는_가장_최근_이름_하나만() {
        List<SenderSuggestion> out = SenderSuggestions.merge(List.of(),
            List.of(order("김대리", "01011112222", 1), order("김철수", "010-1111-2222", 5)), 20);

        assertThat(out).extracting(SenderSuggestion::name).containsExactly("김대리");
        assertThat(out.get(0).phone()).isEqualTo("01011112222");
    }

    @Test
    void 연락처에_있는_번호는_지난_주문에서_다시_넣지_않는다() {
        List<SenderSuggestion> out = SenderSuggestions.merge(List.of(contact("김대리(총무)", "01011112222")),
            List.of(order("김대리", "01011112222", 1)), 20);

        assertThat(out).extracting(s -> s.name() + ":" + s.source()).containsExactly("김대리(총무):CONTACT");
    }

    @Test
    void 이름이나_번호가_빈_주문은_건너뛰고_최대_개수에서_자른다() {
        List<OrdererRecord> orders = new ArrayList<>();
        orders.add(order(" ", "01000000000", 0));
        orders.add(order("빈번호", null, 0));
        for (int i = 1; i <= 30; i++) {
            orders.add(order("직원" + i, String.format("0101234%04d", i), i));
        }
        List<SenderSuggestion> out = SenderSuggestions.merge(List.of(contact("대표", "025551234")), orders, 20);

        assertThat(out).hasSize(20);
        assertThat(out.get(1).name()).isEqualTo("직원1");
    }

    @Test
    void 연락처끼리_같은_번호면_먼저_등록한_것만() {
        List<SenderSuggestion> out = SenderSuggestions.merge(
            List.of(contact("김대리", "01011112222"), contact("총무팀", "010-1111-2222")), List.of(), 20);

        assertThat(out).extracting(SenderSuggestion::name).containsExactly("김대리");
    }

    @Test
    void 대표번호가_맨_앞이고_같은_번호는_연락처_지난_주문에서_뺀다() {
        List<SenderSuggestion> out = SenderSuggestions.merge("한빛건설", "02-555-1234",
            List.of(contact("대표번호", "025551234"), contact("김대리", "01011112222")),
            List.of(order("한빛", "025551234", 1), order("박과장", "01033334444", 2)), 20);

        assertThat(out).extracting(s -> s.name() + ":" + s.phone() + ":" + s.source()).containsExactly(
            "한빛건설:025551234:PRIMARY", "김대리:01011112222:CONTACT", "박과장:01033334444:ORDER");
    }

    @Test
    void 대표번호가_없으면_넣지_않는다() {
        List<SenderSuggestion> out = SenderSuggestions.merge("카카오회원", null, List.of(),
            List.of(order("김대리", "01011112222", 1)), 20);

        assertThat(out).extracting(SenderSuggestion::source).containsExactly(SenderSuggestion.Source.ORDER);
    }

    @Test
    void 아무것도_없으면_빈_목록() {
        assertThat(SenderSuggestions.merge(List.of(), List.of(), 20)).isEmpty();
    }
}
