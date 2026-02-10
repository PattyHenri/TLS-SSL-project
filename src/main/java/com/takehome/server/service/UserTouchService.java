package com.takehome.server.service;

import com.takehome.server.entity.UserEntity;
import com.takehome.server.repo.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@Service
public class UserTouchService {

    private final UserRepository repo;
    private final UdpBroadcastService udp;

    public UserTouchService(UserRepository repo, UdpBroadcastService udp) {
        this.repo = repo;
        this.udp = udp;
    }

    public void process(String email, String ip, int port) throws Exception {
        UserEntity user = repo.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "User not found"));

        long lastSeenNs = Instant.now().toEpochMilli() * 1_000_000L; // ns unit required
        user.setLastSeen(lastSeenNs);
        user.setIp(ip);
        user.setPort(port);
        repo.save(user);

        udp.broadcast(email, lastSeenNs, ip, port);
    }
}
