package com.example.demo.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * Konfiguriert den WebSocket-Message-Broker für die Echtzeit-Kommunikation (Lobby & Spielablauf).
 * Nutzt das STOMP-Protokoll gemäß dem Architektur-Komponentendiagramm.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // Präfix für Nachrichten, die an den Client gesendet werden (Topics)
        config.enableSimpleBroker("/topic");
        // Präfix für Nachrichten, die vom Client an den Server geschickt werden
        config.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // Der WebSocket-Endpunkt, zu dem sich der Frontend StompJS-Client verbindet
        registry.addEndpoint("/ws-quiz").withSockJS();
    }
}