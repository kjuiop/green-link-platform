package com.greenlink.shopcore.domain.order.model;

import com.greenlink.shopcore.domain.order.model.DuplicateOrderRule.Field;
import com.greenlink.shopcore.domain.order.model.DuplicateOrderRule.Subject;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DuplicateOrderRuleTest {

    private static Subject order(String ordererPhone, String recipient, String place, Long productId, String ribbon) {
        return new Subject(ordererPhone, recipient, null, place, "서울 종로구 대학로 101", List.of(productId),
                List.of("근조 3단"), ribbon);
    }

    @Test
    void 받는_분_장소_상품이_같으면_의심() {
        List<Field> m = DuplicateOrderRule.match(
                order("010-1111-2222", "홍길동", "서울대병원 장례식장", 1L, "삼가 고인의 명복을 빕니다"),
                order("010-9999-8888", "홍 길동", "서울대병원장례식장", 1L, "근조"));
        assertThat(m).containsExactlyInAnyOrder(Field.RECIPIENT, Field.PLACE, Field.PRODUCT);
    }

    @Test
    void 주문자_전화는_하이픈_무관하게_비교() {
        List<Field> m = DuplicateOrderRule.match(
                order("010-1111-2222", "갑", "A홀", 1L, "축 결혼"),
                order("01011112222", "을", "A홀", 1L, "축 발전"));
        assertThat(m).containsExactlyInAnyOrder(Field.ORDERER_PHONE, Field.PLACE, Field.PRODUCT);
    }

    @Test
    void 장례식장_상품_리본만_같고_사람이_다르면_의심하지_않는다() {
        List<Field> m = DuplicateOrderRule.match(
                order("010-1111-2222", "홍길동", "서울대병원 장례식장", 1L, "삼가 고인의 명복을 빕니다"),
                order("010-3333-4444", "김철수", "서울대병원 장례식장", 1L, "삼가 고인의 명복을 빕니다"));
        assertThat(m).isEmpty();
    }

    @Test
    void 사람이_같아도_일치_항목이_2개뿐이면_의심하지_않는다() {
        List<Field> m = DuplicateOrderRule.match(
                new Subject("010-1111-2222", "홍길동", null, "A홀", null, List.of(1L), List.of("근조 3단"), null),
                new Subject("010-5555-6666", "홍길동", null, "B홀", null, List.of(2L), List.of("축하 3단"), null));
        assertThat(m).isEmpty();
    }

    @Test
    void 받는_분_전화가_같아도_받는_분_일치() {
        List<Field> m = DuplicateOrderRule.match(
                new Subject(null, "홍길동", "010-1234-5678", "A홀", null, List.of(1L), List.of(), null),
                new Subject(null, "길동이", "01012345678", "A홀", null, List.of(1L), List.of(), null));
        assertThat(m).containsExactlyInAnyOrder(Field.RECIPIENT, Field.PLACE, Field.PRODUCT);
    }

    @Test
    void 상품은_ID가_없어도_이름이_같으면_일치() {
        List<Field> m = DuplicateOrderRule.match(
                new Subject(null, "홍길동", null, "A홀", null, List.of(), List.of("근조 3단"), null),
                new Subject(null, "홍길동", null, "A홀", null, List.of(), List.of("근조3단"), null));
        assertThat(m).contains(Field.PRODUCT);
    }

    @Test
    void 빈_값끼리는_일치로_보지_않는다() {
        List<Field> m = DuplicateOrderRule.match(
                new Subject("", "", "", "", "", List.of(), List.of(), ""),
                new Subject("", "", "", "", "", List.of(), List.of(), ""));
        assertThat(m).isEmpty();
    }
}
