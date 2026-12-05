package com.greenlink.shop.adapter.out.link;

import okhttp3.Dns;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;

/**
 * 해석한 주소 중 하나라도 공인 주소가 아니면 접속하지 않는다.
 * OkHttp 는 여기서 돌려준 주소로만 연결하므로, 검사 후 다른 IP 로 바뀌는 DNS 리바인딩도 막힌다.
 */
final class PublicOnlyDns implements Dns {

    private final Dns delegate;

    PublicOnlyDns(Dns delegate) {
        this.delegate = delegate;
    }

    @Override
    public List<InetAddress> lookup(String hostname) throws UnknownHostException {
        List<InetAddress> addresses = delegate.lookup(hostname);
        if (addresses.isEmpty() || !addresses.stream().allMatch(PublicAddressPolicy::isPublic)) {
            throw new UnknownHostException("not a public address");
        }
        return addresses;
    }
}
