package com.takehome.server.client;

import javax.net.ssl.*;
import java.io.FileInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.KeyStore;
import java.time.Duration;

public class MtlsPatchClient {
    public static void main(String[] args) throws Exception {
        String url = args.length > 0 ? args[0] : "https://localhost:8443/touch";
        String keyStorePath = args.length > 1 ? args[1] : "certs/client-keystore.p12";
        String keyStorePass = args.length > 2 ? args[2] : "changeit";
        String trustStorePath = args.length > 3 ? args[3] : "certs/client-truststore.p12";
        String trustStorePass = args.length > 4 ? args[4] : "changeit";

        SSLContext sslContext = sslContext(keyStorePath, keyStorePass.toCharArray(),
                                           trustStorePath, trustStorePass.toCharArray());

        HttpClient client = HttpClient.newBuilder()
                .sslContext(sslContext)
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .method("PATCH", HttpRequest.BodyPublishers.noBody()) // empty PATCH
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        System.out.println("Status: " + response.statusCode());
        System.out.println("Body: " + response.body());
    }

    private static SSLContext sslContext(String ksPath, char[] ksPass, String tsPath, char[] tsPass) throws Exception {
        KeyStore ks = KeyStore.getInstance("PKCS12");
        try (FileInputStream in = new FileInputStream(ksPath)) {
            ks.load(in, ksPass);
        }
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(ks, ksPass);

        KeyStore ts = KeyStore.getInstance("PKCS12");
        try (FileInputStream in = new FileInputStream(tsPath)) {
            ts.load(in, tsPass);
        }
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(ts);

        SSLContext ctx = SSLContext.getInstance("TLS");
        ctx.init(kmf.getKeyManagers(), tmf.getTrustManagers(), null);
        return ctx;
    }
}
