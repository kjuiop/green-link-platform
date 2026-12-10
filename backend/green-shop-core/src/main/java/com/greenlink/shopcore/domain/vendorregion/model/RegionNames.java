package com.greenlink.shopcore.domain.vendorregion.model;

import java.util.Collection;
import java.util.Map;

/**
 * 지역 이름 맞추기. 온우림은 정식 명칭(서울특별시), wreath·카카오는 약칭(서울)이라 shop 은 약칭으로 통일한다.
 * 시군구는 둘 다 시 단위(수원시)라 그대로 쓰고, 세종은 시군구가 하나뿐이라 "전체"로 본다.
 */
public final class RegionNames {

    public static final String ALL_SIGUNGU = "전체";
    private static final String SEJONG = "세종";

    private static final Map<String, String> SIDO = Map.ofEntries(
        Map.entry("서울특별시", "서울"), Map.entry("서울시", "서울"),
        Map.entry("부산광역시", "부산"), Map.entry("대구광역시", "대구"),
        Map.entry("인천광역시", "인천"), Map.entry("광주광역시", "광주"),
        Map.entry("대전광역시", "대전"), Map.entry("울산광역시", "울산"),
        Map.entry("세종특별자치시", SEJONG), Map.entry("세종시", SEJONG),
        Map.entry("경기도", "경기"), Map.entry("강원도", "강원"), Map.entry("강원특별자치도", "강원"),
        Map.entry("충청북도", "충북"), Map.entry("충청남도", "충남"),
        Map.entry("전라북도", "전북"), Map.entry("전북특별자치도", "전북"), Map.entry("전라남도", "전남"),
        Map.entry("경상북도", "경북"), Map.entry("경상남도", "경남"),
        Map.entry("제주특별자치도", "제주"), Map.entry("제주도", "제주"));

    private static final Map<String, String> FULL = Map.ofEntries(
        Map.entry("서울", "서울특별시"), Map.entry("부산", "부산광역시"), Map.entry("대구", "대구광역시"),
        Map.entry("인천", "인천광역시"), Map.entry("광주", "광주광역시"), Map.entry("대전", "대전광역시"),
        Map.entry("울산", "울산광역시"), Map.entry(SEJONG, "세종특별자치시"), Map.entry("경기", "경기도"),
        Map.entry("강원", "강원특별자치도"), Map.entry("충북", "충청북도"), Map.entry("충남", "충청남도"),
        Map.entry("전북", "전북특별자치도"), Map.entry("전남", "전라남도"), Map.entry("경북", "경상북도"),
        Map.entry("경남", "경상남도"), Map.entry("제주", "제주특별자치도"));

    private RegionNames() {}

    /** 약칭 → 온우림 지역 표기(정식 명칭). 정식 명칭·모르는 값은 그대로. */
    public static String fullSido(String sido) {
        String s = normalizeSido(sido);
        return FULL.getOrDefault(s, sido == null ? "" : sido.trim());
    }

    /** 세종(시군구 없음)인가 */
    public static boolean isSejong(String sido) {
        return SEJONG.equals(normalizeSido(sido));
    }

    /** 온우림 시군구 표기. 세종은 '세종시' 하나. */
    public static String onurimSigungu(String sido, String sigungu) {
        if (SEJONG.equals(normalizeSido(sido))) {
            return "세종시";
        }
        return sigungu == null ? "" : sigungu.trim();
    }

    /** 정식 명칭이면 약칭으로, 모르는 표기는 앞뒤 공백만 지운다. null 은 빈 문자열. */
    public static String normalizeSido(String sido) {
        if (sido == null) {
            return "";
        }
        String trimmed = sido.trim();
        return SIDO.getOrDefault(trimmed, trimmed);
    }

    /** 요청 시군구 정리. 세종이거나 비어 있으면 빈 문자열(= 시도 전체에서 찾기). */
    public static String normalizeSigungu(String sido, String sigungu) {
        if (SEJONG.equals(normalizeSido(sido)) || sigungu == null) {
            return "";
        }
        return sigungu.trim();
    }

    /** 온우림 지역 한 줄을 저장용으로. 시도가 비면 null(저장하지 않음). */
    public static VendorRegion normalize(Long vendorCompanyId, String sido, String sigungu) {
        String s = normalizeSido(sido);
        if (s.isEmpty()) {
            return null;
        }
        String g = normalizeSigungu(s, sigungu);
        return new VendorRegion(vendorCompanyId, s, g.isEmpty() ? ALL_SIGUNGU : g);
    }

    /** 같은 시도이고 (꽃집이 시도 전체 | 요청 시군구가 비었음 | 시군구 같음). sido·sigungu 는 정리된 값. */
    public static boolean matches(Collection<VendorRegion> regions, String sido, String sigungu) {
        boolean anySigungu = sigungu == null || sigungu.isEmpty();
        return regions.stream().anyMatch(r -> r.sido().equals(sido)
            && (anySigungu || r.isWholeSido() || r.sigungu().equals(sigungu)));
    }
}
