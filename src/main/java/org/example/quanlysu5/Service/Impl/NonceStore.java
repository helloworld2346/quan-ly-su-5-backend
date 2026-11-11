package org.example.quanlysu5.Service.Impl;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class NonceStore {

    private static final long TTL_SECONDS = 60;

    private record Entry(String nonce, Instant expiry) {}

    private final ConcurrentHashMap<String, Entry> store = new ConcurrentHashMap<>();

    /** Lưu nonce cho deviceId, ghi đè nonce cũ nếu có. */
    public void save(String deviceId, String nonce) {
        store.put(deviceId, new Entry(nonce, Instant.now().plusSeconds(TTL_SECONDS)));
    }

    /**
     * Lấy nonce một lần: nếu hợp lệ & chưa hết hạn -> trả nonce và XÓA ngay (one-time).
     * Ngược lại trả null.
     */
    public String consume(String deviceId) {
        Entry entry = store.remove(deviceId); // remove = one-time
        if (entry == null) return null;
        if (Instant.now().isAfter(entry.expiry())) return null; // hết hạn
        return entry.nonce();
    }
}