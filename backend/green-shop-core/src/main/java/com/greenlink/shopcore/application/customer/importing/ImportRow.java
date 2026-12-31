package com.greenlink.shopcore.application.customer.importing;

import java.util.List;
import java.util.Map;

/**
 * 정리·검증한 한 행. phone 이 null 이면 등록할 수 없는 행(error 에 사유).
 * values 의 날짜는 yyyy-MM-dd, 숫자 칸(포인트·거래건수)은 points·orderCount 로 따로 둔다.
 */
public record ImportRow(int rowNo, String phone, Map<ImportField, String> values, List<String> senders, long points,
                        Integer orderCount, List<String> warnings, String error) {}
