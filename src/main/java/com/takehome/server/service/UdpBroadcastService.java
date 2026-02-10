package com.takehome.server.service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.net.*;

@Service
public class UdpBroadcastService {

    private DatagramSocket socket;

    @PostConstruct
    public void init() throws Exception {
        socket = new DatagramSocket(new InetSocketAddress("0.0.0.0", 6666)); // required
        socket.setBroadcast(true);
    }

    @PreDestroy
    public void close() {
        if (socket != null && !socket.isClosed()) socket.close();
    }

    public void broadcast(String email, long lastSeen, String ip, int port) throws Exception {
        byte[] payload = encode(email, lastSeen, ip, port);
        DatagramPacket packet = new DatagramPacket(
                payload, payload.length,
                InetAddress.getByName("255.255.255.255"), 6667
        );
        socket.send(packet);
    }

    // Binary format: [int lenEmail][email][long lastSeen][int lenIp][ip][int port]
    private byte[] encode(String email, long lastSeen, String ip, int port) throws Exception {
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
             DataOutputStream dos = new DataOutputStream(bos)) {
            byte[] e = email.getBytes();
            byte[] i = ip.getBytes();
            dos.writeInt(e.length); dos.write(e);
            dos.writeLong(lastSeen);
            dos.writeInt(i.length); dos.write(i);
            dos.writeInt(port);
            dos.flush();
            return bos.toByteArray();
        }
    }
}
