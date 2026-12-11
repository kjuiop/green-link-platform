package com.greenlink.shopcore.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 주문을 저장하는 곳은 모두 장부를 맞춘다(#1111). 저장 뒤 ledger.sync 가 빠지면 매출·원가가 장부에서 어긋난다.
 * src/main 에서 orderRepository.save( 를 부르는 파일은 ledger.sync( 도 불러야 한다.
 */
class LedgerSyncCoverageTest {

    private static final Path MAIN = Path.of("src/main/java");

    @Test
    void 주문을_저장하는_파일은_모두_장부를_맞춘다() throws IOException {
        List<Path> savers;
        try (Stream<Path> files = Files.walk(MAIN)) {
            savers = files.filter(p -> p.toString().endsWith(".java"))
                .filter(p -> read(p).contains("orderRepository.save("))
                .toList();
        }
        assertThat(savers).as("주문 저장 파일을 찾지 못함 — 경로 확인").isNotEmpty();
        assertThat(savers).allSatisfy(p -> {
            String src = read(p);
            assertThat(count(src, "ledger.sync(")).as(p + " : orderRepository.save 마다 ledger.sync 필요")
                .isGreaterThanOrEqualTo(count(src, "orderRepository.save("));
        });
    }

    private static int count(String s, String token) {
        int n = 0;
        for (int i = s.indexOf(token); i >= 0; i = s.indexOf(token, i + 1)) n++;
        return n;
    }

    private static String read(Path p) {
        try {
            return Files.readString(p);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
