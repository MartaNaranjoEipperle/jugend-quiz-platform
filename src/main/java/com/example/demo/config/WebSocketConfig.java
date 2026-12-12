package com.example.demo.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * Konfiguriert den STOMP-Message-Broker für die Echtzeit-Kommunikation
 * (Lobby-Updates und Spielablauf) im Quiz "Allein Wohnen".
 */
@Configuration
@EnableScheduling
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // Topics für Broadcasts (z. B. Spielrunden) und Queues für gezielte Nachrichten
        config.enableSimpleBroker("/topic", "/queue");
        // Präfix für Nachrichten an Controller-Methoden (@MessageMapping)
        config.setApplicationDestinationPrefixes("/app");
        // Präfix für nutzerspezifische Ziele
        config.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // SockJS-Endpunkt passend zu new SockJS('/ws') im Frontend
        registry.addEndpoint("/ws").withSockJS();
        // Zusätzlicher Endpunkt für direkte WebSocket-/SockJS-Clients
        registry.addEndpoint("/websocket").withSockJS();
    }
}
