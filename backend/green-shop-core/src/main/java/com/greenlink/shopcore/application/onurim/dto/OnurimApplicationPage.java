package com.greenlink.shopcore.application.onurim.dto;

import java.util.List;

public record OnurimApplicationPage(List<OnurimApplicationDetail> content, int page, int size,
                                    long totalElements, int totalPages) {}
