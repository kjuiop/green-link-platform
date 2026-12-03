package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.ai.dto.EventReadResult;

import java.util.List;
import java.util.Map;

public record ReadEventResponse(String status, Event event) {

    public record Event(String kind, String venueName, String address, String scheduledAt, String targetName,
                        String hostName, List<String> missingFields, Map<String, String> evidence,
                        List<Candidate> scheduleCandidates) {}

    public record Candidate(String label, String value, String evidence) {}

    public static ReadEventResponse from(EventReadResult r) {
        return new ReadEventResponse(r.status().name(), new Event(r.kind().name(), r.venueName(), r.address(),
            r.scheduledAt(), r.targetName(), r.hostName(), r.missingFields(), r.evidence(),
            r.scheduleCandidates().stream().map(c -> new Candidate(c.label(), c.value(), c.evidence())).toList()));
    }
}
