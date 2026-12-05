package com.greenlink.shopcore.application.ai.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LinkExtractorTest {

    @Test
    void 문구_속_첫_링크를_찾고_끝의_문장부호는_뗀다() {
        assertThat(LinkExtractor.first("부고 확인 https://bugo.example.com/b?seq=NjQ== 입니다")).hasValue("https://bugo.example.com/b?seq=NjQ==");
        assertThat(LinkExtractor.first("(https://bugo.example.com/w/1).")).hasValue("https://bugo.example.com/w/1");
        assertThat(LinkExtractor.first("http://a.example.com/x 그리고 https://b.example.com/y")).hasValue("http://a.example.com/x");
        assertThat(LinkExtractor.first("링크:\nhttps://bugo.example.com/b?code=x\n감사합니다")).hasValue("https://bugo.example.com/b?code=x");
    }

    @Test
    void 링크가_없거나_너무_길면_empty() {
        assertThat(LinkExtractor.first("부고 알립니다. 빈소 서울아산병원")).isEmpty();
        assertThat(LinkExtractor.first("https://a.example.com/" + "a".repeat(1100))).isEmpty();
    }
}
