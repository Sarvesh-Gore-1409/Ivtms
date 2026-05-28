package com.ivtms.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.security.Principal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-Sent Events controller.
 * Every authenticated user gets an SSE channel keyed by their email.
 * Events are pushed from NotificationService.broadcastToSse().
 */
@RestController
@RequestMapping("/api/sse")
public class SseController {

    private static final Logger log = LoggerFactory.getLogger(SseController.class);

    // Package-level access so NotificationService can reach it without circular injection
    static final ConcurrentHashMap<String, SseEmitter> EMITTERS = new ConcurrentHashMap<>();

    /**
     * Client opens this endpoint once on page load.
     * Returns a long-lived SSE stream (timeout = 5 minutes; client should reconnect).
     */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(Principal principal) {
        String email = principal != null ? principal.getName() : "anonymous";
        SseEmitter emitter = new SseEmitter(300_000L); // 5 minute timeout

        // Remove emitter on completion/timeout/error
        emitter.onCompletion(() -> {
            EMITTERS.remove(email);
            log.debug("SSE emitter completed for {}", email);
        });
        emitter.onTimeout(() -> {
            EMITTERS.remove(email);
            log.debug("SSE emitter timed out for {}", email);
        });
        emitter.onError(ex -> {
            EMITTERS.remove(email);
            log.debug("SSE emitter error for {}: {}", email, ex.getMessage());
        });

        EMITTERS.put(email, emitter);
        log.debug("SSE stream opened for {}", email);

        // Send a keep-alive "connected" event immediately
        try {
            emitter.send(SseEmitter.event()
                    .name("connected")
                    .data(Map.of("status", "ok", "user", email)));
        } catch (IOException e) {
            emitter.completeWithError(e);
        }

        return emitter;
    }

    /**
     * Utility: push an event to a specific user email.
     * Called from NotificationService.
     */
    public static void pushToUser(String email, String eventName, Object data) {
        SseEmitter emitter = EMITTERS.get(email);
        if (emitter != null) {
            try {
                emitter.send(SseEmitter.event().name(eventName).data(data));
            } catch (IOException e) {
                EMITTERS.remove(email);
                log.debug("Removed stale SSE emitter for {}", email);
            }
        }
    }

    /**
     * Broadcast to all connected RTO officer sessions.
     */
    public static void broadcastToRto(String eventName, Object data) {
        EMITTERS.forEach((email, emitter) -> {
            // RTO emails in session — push to all connected users who are RTO officers
            // (filtering is done on the frontend by checking the user's role)
            try {
                emitter.send(SseEmitter.event().name(eventName).data(data));
            } catch (IOException e) {
                EMITTERS.remove(email);
            }
        });
    }
}
