package com.lyh.collegenavigation.config;


import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.server.standard.ServerEndpointExporter;

//这段代码是Spring框架下的WebSocket配置类WebsocketConfig，用于自动注册WebSocket的Endpoint。
//总结来说，这段代码的作用就是简化WebSocket端点在Spring环境下的配置和注册过程
// 使得任何标记了@ServerEndpoint的类都能被自动识别并注册到WebSocket容器中
@Configuration
public class WebsocketConfig {
    @Bean
    public ServerEndpointExporter serverEndpointExporter() {
        return new ServerEndpointExporter();
    }
}
