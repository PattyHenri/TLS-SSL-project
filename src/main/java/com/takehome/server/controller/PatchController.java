package com.takehome.server.controller;

import com.takehome.server.service.UserTouchService;
import com.takehome.server.util.CertUtils;
import com.takehome.server.util.EmailUtils;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.security.cert.X509Certificate;

@RestController
public class PatchController {

    private final UserTouchService service;

    public PatchController(UserTouchService service) {
        this.service = service;
    }

    @PatchMapping("/touch")
    public ResponseEntity<Void> touch(HttpServletRequest req) throws Exception {
        X509Certificate[] certs =
                (X509Certificate[]) req.getAttribute("jakarta.servlet.request.X509Certificate");

        if (certs == null || certs.length == 0) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Client certificate required");
        }

        String cn = CertUtils.extractCn(certs[0]);
        if (!EmailUtils.isEmail(cn)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CN is not an email");
        }

        String ip = req.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank()) ip = req.getRemoteAddr();
        else ip = ip.split(",")[0].trim();

        int port = req.getRemotePort();
        service.process(cn, ip, port);

        return ResponseEntity.noContent().build(); // 204
    }
}
