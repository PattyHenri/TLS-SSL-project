package com.takehome.server.bonus;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.toml.TomlMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

public class UdpBonusListener {

    private static final int DEFAULT_PORT = 6667;
    private static final int MAX_PACKET_SIZE = 65535;

    // ISO timestamp
    private static final DateTimeFormatter TS_FMT =
            DateTimeFormatter.ISO_OFFSET_DATE_TIME.withZone(ZoneOffset.UTC);

    public static void main(String[] args) {
        try {
            Map<String, String> cli = parseArgs(args);
            int port = resolvePort(cli);
            String host = cli.getOrDefault("host", "0.0.0.0");

            System.out.printf("Starting UDP listener on %s:%d%n", host, port);

            try (DatagramSocket socket = new DatagramSocket(port, InetAddress.getByName(host))) {
                byte[] buf = new byte[MAX_PACKET_SIZE];
                while (true) {
                    DatagramPacket packet = new DatagramPacket(buf, buf.length);
                    try {
                        socket.receive(packet);

                        byte[] data = new byte[packet.getLength()];
                        System.arraycopy(packet.getData(), packet.getOffset(), data, 0, packet.getLength());

                        ParsedMessage msg = parseBinary(data);

                        String humanTs = nanosToHuman(msg.lastSeenNs);

                        System.out.println("----- UDP Packet -----");
                        System.out.println("email      : " + msg.email);
                        System.out.println("lastSeen   : " + humanTs + " (ns=" + msg.lastSeenNs + ")");
                        System.out.println("ip         : " + msg.ip);
                        System.out.println("port       : " + msg.port);
                        System.out.println("sourceIp   : " + packet.getAddress().getHostAddress());
                        System.out.println("sourcePort : " + packet.getPort());
                    } catch (MalformedPacketException ex) {
                        // Safe discard (required)
                        System.err.println("[discarded malformed packet] " + ex.getMessage());
                    } catch (Exception ex) {
                        // Keep loop alive
                        System.err.println("[packet processing error] " + ex.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Fatal startup error: " + e.getMessage());
            System.exit(1);
        }
    }

    // ---------- Config resolution ----------
    // Priority: CLI --port > ENV UDP_LISTEN_PORT > config file > default
    private static int resolvePort(Map<String, String> cli) {
        if (cli.containsKey("port")) {
            return parsePort(cli.get("port"), "CLI --port");
        }

        String envPort = System.getenv("UDP_LISTEN_PORT");
        if (envPort != null && !envPort.isBlank()) {
            return parsePort(envPort, "ENV UDP_LISTEN_PORT");
        }

        if (cli.containsKey("config")) {
            Path p = Path.of(cli.get("config"));
            Integer fromFile = readPortFromConfig(p);
            if (fromFile != null) {
                return fromFile;
            }
        }

        return DEFAULT_PORT;
    }

    private static Integer readPortFromConfig(Path path) {
        try {
            if (!Files.exists(path)) {
                throw new IllegalArgumentException("Config file not found: " + path);
            }

            String file = path.getFileName().toString().toLowerCase();
            byte[] bytes = Files.readAllBytes(path);

            JsonNode root;
            if (file.endsWith(".json")) {
                root = new ObjectMapper().readTree(bytes);
            } else if (file.endsWith(".yaml") || file.endsWith(".yml")) {
                root = new YAMLMapper().readTree(bytes);
            } else if (file.endsWith(".toml")) {
                root = new TomlMapper().readTree(bytes);
            } else {
                throw new IllegalArgumentException("Unsupported config extension: " + file);
            }

            JsonNode node = root.get("port");
            if (node != null && node.canConvertToInt()) {
                int p = node.asInt();
                validatePortRange(p, "config file");
                return p;
            }

            return null;
        } catch (Exception e) {
            System.err.println("Config read warning: " + e.getMessage());
            return null;
        }
    }

    private static int parsePort(String value, String source) {
        try {
            int p = Integer.parseInt(value.trim());
            validatePortRange(p, source);
            return p;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid port from " + source + ": " + value);
        }
    }

    private static void validatePortRange(int p, String source) {
        if (p < 1 || p > 65535) {
            throw new IllegalArgumentException("Port out of range from " + source + ": " + p);
        }
    }

    private static Map<String, String> parseArgs(String[] args) {
        Map<String, String> out = new HashMap<>();
        for (String arg : args) {
            if (arg.startsWith("--port=")) {
                out.put("port", arg.substring("--port=".length()));
            } else if (arg.startsWith("--config=")) {
                out.put("config", arg.substring("--config=".length()));
            } else if (arg.startsWith("--host=")) {
                out.put("host", arg.substring("--host=".length()));
            }
        }
        return out;
    }

    // ---------- Binary parsing ----------
    // Expected format (big-endian):
    // int emailLen | emailBytes | long lastSeenNs | int ipLen | ipBytes | int port
    private static ParsedMessage parseBinary(byte[] data) throws MalformedPacketException {
        try {
            ByteBuffer bb = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN);

            int emailLen = bb.getInt();
            if (emailLen < 0 || emailLen > 10_000) {
                throw new MalformedPacketException("Invalid email length: " + emailLen);
            }
            ensureRemaining(bb, emailLen, "email bytes");
            byte[] emailBytes = new byte[emailLen];
            bb.get(emailBytes);
            String email = new String(emailBytes, StandardCharsets.UTF_8);

            long lastSeenNs = bb.getLong();

            int ipLen = bb.getInt();
            if (ipLen < 0 || ipLen > 1_000) {
                throw new MalformedPacketException("Invalid IP length: " + ipLen);
            }
            ensureRemaining(bb, ipLen, "ip bytes");
            byte[] ipBytes = new byte[ipLen];
            bb.get(ipBytes);
            String ip = new String(ipBytes, StandardCharsets.UTF_8);

            int port = bb.getInt();
            if (port < 0 || port > 65535) {
                throw new MalformedPacketException("Invalid payload port: " + port);
            }

            return new ParsedMessage(email, lastSeenNs, ip, port);
        } catch (MalformedPacketException e) {
            throw e;
        } catch (Exception e) {
            throw new MalformedPacketException("Unreadable packet: " + e.getMessage());
        }
    }

    private static void ensureRemaining(ByteBuffer bb, int needed, String field) throws MalformedPacketException {
        if (bb.remaining() < needed) {
            throw new MalformedPacketException("Not enough bytes for " + field + " (need " + needed + ", have " + bb.remaining() + ")");
        }
    }

    private static String nanosToHuman(long ns) {
        long sec = Math.floorDiv(ns, 1_000_000_000L);
        long nanoAdj = Math.floorMod(ns, 1_000_000_000L);
        Instant t = Instant.ofEpochSecond(sec, nanoAdj);
        return TS_FMT.format(t);
    }

    private record ParsedMessage(String email, long lastSeenNs, String ip, int port) {}

    private static class MalformedPacketException extends Exception {
        public MalformedPacketException(String message) {
            super(message);
        }
    }
}
