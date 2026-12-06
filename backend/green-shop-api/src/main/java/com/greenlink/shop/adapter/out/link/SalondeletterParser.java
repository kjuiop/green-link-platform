package com.greenlink.shop.adapter.out.link;

import com.greenlink.shopcore.application.ai.dto.EventReading;
import com.greenlink.shopcore.application.ai.support.KoreanDateTimes;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.greenlink.shop.adapter.out.link.EventPageParser.clean;

/**
 * salondeletter.com 모바일 청첩장. 값마다 var="필드명" 속성이 붙어 있어 그걸로 읽는다.
 * placeName·hallName·placeAddr1(없으면 placeAddrRoad)·weddingDateText·groom/bride Last/FirstName.
 */
@Component
class SalondeletterParser implements EventPageParser {

    @Override
    public String name() {
        return "salondeletter";
    }

    @Override
    public boolean supports(String host) {
        return EventPageParser.isDomain(host, "salondeletter.com");
    }

    @Override
    public EventReading parse(Document doc) {
        String place = field(doc, "placeName");
        String hall = field(doc, "hallName");
        String venue = hall.isEmpty() || place.contains(hall) ? place : (place + " " + hall).trim();
        String address = field(doc, "placeAddr1");
        if (address.isEmpty()) {
            address = field(doc, "placeAddrRoad");
        }
        String dateText = field(doc, "weddingDateText");

        String groom = field(doc, "groomLastName") + field(doc, "groomFirstName");
        String bride = field(doc, "brideLastName") + field(doc, "brideFirstName");
        String target = groom.isEmpty() || bride.isEmpty() ? groom + bride : groom + " ♥ " + bride;

        Map<String, String> evidence = new LinkedHashMap<>();
        evidence.put("venueName", place);
        evidence.put("scheduledAt", dateText);
        return new EventReading("WEDDING", venue, address, KoreanDateTimes.parse(dateText), target, "", List.of(), evidence);
    }

    /** 같은 var 가 여러 번 나오면 값이 있는 첫 요소. */
    private static String field(Document doc, String name) {
        for (Element e : doc.select("[var=" + name + "]")) {
            String text = clean(e.text());
            if (!text.isEmpty()) {
                return text;
            }
        }
        return "";
    }
}
