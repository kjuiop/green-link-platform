package com.greenlink.shop.adapter.out.link;

import com.greenlink.shopcore.application.ai.dto.EventReading;
import com.greenlink.shopcore.application.ai.support.KoreanDateTimes;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.greenlink.shop.adapter.out.link.EventPageParser.clean;

/**
 * e-baro.co.kr 모바일 부고. 서버가 그린 HTML 에서 읽는다.
 * 장례식장·주소: 공유 문구(textarea#shareTextarea)의 "장례식장:", "장례식장주소:" 줄.
 * 빈소·입관·발인: li.info_grid 의 strong(라벨) + span(값). 고인: p.name-line. 상주: dt "상 주" 다음 dd.
 */
@Component
class EbaroBugoParser implements EventPageParser {

    private static final Set<String> SCHEDULE_LABELS = Set.of("입관", "발인");

    @Override
    public String name() {
        return "e-baro";
    }

    @Override
    public boolean supports(String host) {
        return EventPageParser.isDomain(host, "e-baro.co.kr");
    }

    @Override
    public EventReading parse(Document doc) {
        Map<String, String> share = shareLines(doc);
        String hall = share.getOrDefault("장례식장", "");
        String address = share.getOrDefault("장례식장주소", "");

        String room = "";
        List<EventReading.Candidate> candidates = new ArrayList<>();
        for (Element li : doc.select("li.info_grid")) {
            String label = clean(li.select("strong").text()).replace(" ", "");
            String value = clean(li.select("span").text());
            if (label.equals("빈소")) {
                room = value;
            } else if (SCHEDULE_LABELS.contains(label)) {
                String at = KoreanDateTimes.parse(value);
                if (!at.isEmpty()) {
                    candidates.add(new EventReading.Candidate(label, at, value));
                }
            }
        }
        String venue = room.isEmpty() || hall.isEmpty() || hall.contains(room) ? hall : hall + " " + room;

        Element nameLine = doc.selectFirst("p.name-line");
        String deceased = nameLine == null ? "" : clean(nameLine.text()).replace("故", "").trim();
        String target = deceased.isEmpty() ? "" : "故 " + deceased;

        String chiefMourner = "";
        for (Element dt : doc.select("dt")) {
            if (clean(dt.text()).replace(" ", "").equals("상주")) {
                Element dd = dt.nextElementSibling();
                chiefMourner = dd == null ? "" : clean(dd.text());
                break;
            }
        }

        Map<String, String> evidence = new LinkedHashMap<>();
        evidence.put("venueName", hall);
        evidence.put("targetName", nameLine == null ? "" : clean(nameLine.text()));
        return new EventReading("FUNERAL", venue, address, "", target, chiefMourner, candidates, evidence);
    }

    private static Map<String, String> shareLines(Document doc) {
        Map<String, String> lines = new LinkedHashMap<>();
        Element share = doc.selectFirst("textarea#shareTextarea");
        if (share == null) {
            return lines;
        }
        for (String line : share.wholeText().split("\\R")) {
            int colon = line.indexOf(':');
            if (colon > 0) {
                lines.putIfAbsent(clean(line.substring(0, colon)).replace(" ", ""), clean(line.substring(colon + 1)));
            }
        }
        return lines;
    }
}
