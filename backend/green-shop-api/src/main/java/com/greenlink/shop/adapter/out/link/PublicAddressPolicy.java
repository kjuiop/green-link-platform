package com.greenlink.shop.adapter.out.link;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;

/** 사용자가 준 링크로 접속해도 되는 공인 주소인지 판단한다(SSRF 방어). 내부망·클라우드 메타데이터로 새지 않게 막는다. */
final class PublicAddressPolicy {

    private PublicAddressPolicy() {
    }

    static boolean isPublic(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
            || address.isSiteLocalAddress() || address.isMulticastAddress()) {
            return false;
        }
        byte[] b = address.getAddress();
        if (address instanceof Inet4Address) {
            return isPublicV4(b);
        }
        if (address instanceof Inet6Address) {
            return isPublicV6(b);
        }
        return false;
    }

    private static boolean isPublicV4(byte[] b) {
        int a0 = b[0] & 0xff;
        int a1 = b[1] & 0xff;
        int a2 = b[2] & 0xff;
        return !(a0 == 0                                   // 0.0.0.0/8
            || a0 == 10                                    // 10/8
            || a0 == 127                                   // loopback
            || (a0 == 100 && a1 >= 64 && a1 <= 127)        // 100.64/10 CGNAT
            || (a0 == 169 && a1 == 254)                    // link-local, 메타데이터
            || (a0 == 172 && a1 >= 16 && a1 <= 31)         // 172.16/12
            || (a0 == 192 && a1 == 0 && a2 == 0)           // 192.0.0/24
            || (a0 == 192 && a1 == 0 && a2 == 2)           // TEST-NET-1
            || (a0 == 192 && a1 == 168)                    // 192.168/16
            || (a0 == 198 && (a1 == 18 || a1 == 19))       // 198.18/15
            || (a0 == 198 && a1 == 51 && a2 == 100)        // TEST-NET-2
            || (a0 == 203 && a1 == 0 && a2 == 113)         // TEST-NET-3
            || a0 >= 224);                                 // 멀티캐스트·예약·브로드캐스트
    }

    private static boolean isPublicV6(byte[] b) {
        int first = b[0] & 0xff;
        if ((first & 0xfe) == 0xfc) {                      // fc00::/7 ULA
            return false;
        }
        if (isV4Embedded(b)) {                             // ::ffff:a.b.c.d, ::a.b.c.d, 64:ff9b::/96
            return isPublicV4(new byte[] {b[12], b[13], b[14], b[15]});
        }
        return (first & 0xe0) == 0x20;                     // 2000::/3 전역 유니캐스트만
    }

    private static boolean isV4Embedded(byte[] b) {
        boolean zeroPrefix = true;
        for (int i = 0; i < 10; i++) {
            zeroPrefix &= b[i] == 0;
        }
        boolean mapped = zeroPrefix && ((b[10] == (byte) 0xff && b[11] == (byte) 0xff) || (b[10] == 0 && b[11] == 0));
        boolean nat64 = (b[0] & 0xff) == 0x00 && (b[1] & 0xff) == 0x64 && (b[2] & 0xff) == 0xff && (b[3] & 0xff) == 0x9b;
        return mapped || nat64;
    }
}
