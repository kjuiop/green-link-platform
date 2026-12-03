package com.greenlink.shop.adapter.out.link;

import com.greenlink.shopcore.application.ai.dto.EventReading;
import com.greenlink.shopcore.application.ai.support.KoreanDateTimes;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.greenlink.shop.adapter.out.link.EventPageParser.clean;

/**
 * bojagicard.com 모바일 청첩장. 화면은 JS 로 그리고 정보는 script 의 window.__V5__ = {...} JSON 에만 있다.
 * location{venue,hall,address|mapRoad}, dayOf{date,time}, couple{groom.name,bride.name}.
 * "location" 은 섹션 제목 문자열로도 쓰여서 venue 를 가진 객체를 골라 읽는다.
 */
@Component
class BojagicardParser implements EventPageParser {

    private static final String MARKER = "window.__V5__";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Override
    public String name() {
        return "bojagicard";
    }

    @Override
    public boolean supports(String host) {
        return EventPageParser.isDomain(host, "bojagicard.com");
    }

    @Override
    public EventReading parse(Document doc) {
        JsonNode root = data(doc).orElse(null);
        if (root == null) {
            return new EventReading("WEDDING", "", "", "", "", "", List.of(), Map.of());
        }
        JsonNode location = objectWith(root, "location", "venue");
        JsonNode dayOf = objectWith(root, "dayOf", "date");
        JsonNode couple = objectWith(root, "couple", "groom");

        String place = text(location, "venue");
        String hall = text(location, "hall");
        String venue = hall.isEmpty() || place.isEmpty() ? place : place + " " + hall;
        String address = text(location, "address");
        if (address.isEmpty()) {
            address = text(location, "mapRoad");
        }
        String scheduledAt = KoreanDateTimes.combine(text(dayOf, "date"), text(dayOf, "time"));

        String groom = couple == null ? "" : text(couple.get("groom"), "name");
        String bride = couple == null ? "" : text(couple.get("bride"), "name");
        String target = groom.isEmpty() || bride.isEmpty() ? groom + bride : groom + " ♥ " + bride;

        Map<String, String> evidence = new LinkedHashMap<>();
        evidence.put("venueName", place);
        return new EventReading("WEDDING", venue, address, scheduledAt, target, "", List.of(), evidence);
    }

    private static Optional<JsonNode> data(Document doc) {
        for (Element script : doc.select("script:not([src])")) {
            String body = script.data();
            int marker = body.indexOf(MARKER);
            if (marker < 0) {
                continue;
            }
            int start = body.indexOf('{', marker);
            if (start < 0) {
                continue;
            }
            // 첫 JSON 값만 읽는다. 같은 script 에서 JSON 뒤에 다른 코드가 이어져도 영향이 없다.
            try (JsonParser parser = JSON.createParser(body.substring(start))) {
                JsonNode node = parser.readValueAsTree();
                return Optional.ofNullable(node);
            } catch (RuntimeException e) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    private static JsonNode objectWith(JsonNode root, String key, String child) {
        for (JsonNode node : root.findValues(key)) {
            if (node.isObject() && node.has(child)) {
                return node;
            }
        }
        return null;
    }

    private static String text(JsonNode node, String field) {
        if (node == null || !node.has(field) || !node.get(field).isValueNode()) {
            return "";
        }
        return clean(node.get(field).asString());
    }
}
