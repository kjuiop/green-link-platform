package com.greenlink.shopcore.application.place.service;

import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter.Bucket;
import com.greenlink.shopcore.application.place.dto.PlaceCandidate;
import com.greenlink.shopcore.application.place.port.PlaceSearcher;
import com.greenlink.shopcore.application.place.usecase.PlaceSearchUseCase;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** wreath 장소 이름 → 주소 후보. 외부 호출 동안 DB 커넥션을 잡지 않도록 @Transactional 을 두지 않는다. */
@Service
public class PlaceSearchService implements PlaceSearchUseCase {

    static final int MAX_RESULTS = 3;
    static final int MAX_QUERY_LENGTH = 100;
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cntrl}]");
    private static final Pattern SPACES = Pattern.compile("\\s+");

    private final ShopBrandRepository brandRepository;
    private final PlaceSearcher searcher;
    private final SignupRateLimiter rateLimiter;

    public PlaceSearchService(ShopBrandRepository brandRepository, PlaceSearcher searcher,
                              SignupRateLimiter rateLimiter) {
        this.brandRepository = brandRepository;
        this.searcher = searcher;
        this.rateLimiter = rateLimiter;
    }

    @Override
    public List<PlaceCandidate> search(String slug, String query, String clientKey) {
        if (!rateLimiter.tryAcquire(Bucket.PLACE_SEARCH, clientKey)) {
            throw new ShopBusinessException(ShopErrorCode.PLACE_RATE_LIMITED);
        }
        String cleaned = query == null ? "" : SPACES.matcher(CONTROL.matcher(query).replaceAll(" ")).replaceAll(" ").trim();
        if (cleaned.isEmpty() || cleaned.length() > MAX_QUERY_LENGTH) {
            throw new ShopBusinessException(ShopErrorCode.PLACE_QUERY_INVALID);
        }
        String normalizedSlug = slug == null ? "" : slug.trim().toLowerCase(Locale.ROOT);
        brandRepository.findBySlug(normalizedSlug)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND));
        // 주소로 지역을 채우므로 시도·시군구가 없는 결과는 버린다
        return searcher.search(cleaned, MAX_RESULTS).stream()
            .filter(p -> p != null && notBlank(p.name()) && notBlank(p.address()) && notBlank(p.sido()) && notBlank(p.sigungu()))
            .limit(MAX_RESULTS)
            .toList();
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
