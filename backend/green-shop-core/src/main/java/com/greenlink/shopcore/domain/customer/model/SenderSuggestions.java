package com.greenlink.shopcore.domain.customer.model;

import com.greenlink.shopcore.domain.order.model.OrdererRecord;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 주문자 추천 목록 합치기(#1142, C안). 관리자 등록 연락처를 먼저(받은 순서대로), 그다음 지난 주문의 주문자를
 * 최근 순으로 붙인다. 같은 번호는 한 번만 — 연락처끼리는 먼저 등록한 것, 지난 주문은 가장 최근 이름, 연락처에 있는 번호는 다시 넣지 않는다.
 */
public final class SenderSuggestions {

    /** 추천 목록 최대 길이 */
    public static final int MAX = 20;
    /** 지난 주문에서 볼 건수 */
    public static final int RECENT_ORDERS = 50;

    private SenderSuggestions() {}

    /** orderers 는 최근 주문이 앞에 오도록 정렬돼 있어야 한다 */
    public static List<SenderSuggestion> merge(List<CustomerContact> contacts, List<OrdererRecord> orderers, int max) {
        List<SenderSuggestion> out = new ArrayList<>();
        // 화면이 번호를 고르는 값으로 쓰므로 목록 전체에서 번호는 한 번만(연락처끼리 같은 번호면 먼저 등록한 것)
        Set<String> seen = new HashSet<>();
        for (CustomerContact c : contacts) {
            if (out.size() >= max) {
                return out;
            }
            if (seen.add(c.getPhone())) {
                out.add(new SenderSuggestion(c.getName(), c.getPhone(), SenderSuggestion.Source.CONTACT));
            }
        }
        for (OrdererRecord o : orderers) {
            if (out.size() >= max) {
                break;
            }
            String phone = o.phone() == null ? "" : o.phone().replaceAll("\\D", "");
            String name = o.name() == null ? "" : o.name().strip();
            if (phone.isEmpty() || name.isEmpty() || !seen.add(phone)) {
                continue;
            }
            out.add(new SenderSuggestion(name, phone, SenderSuggestion.Source.ORDER));
        }
        return out;
    }
}
