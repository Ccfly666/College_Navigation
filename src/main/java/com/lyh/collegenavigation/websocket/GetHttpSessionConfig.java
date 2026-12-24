package com.lyh.collegenavigation.websocket;

import javax.servlet.http.HttpSession;
import javax.websocket.HandshakeResponse;
import javax.websocket.server.HandshakeRequest;
import javax.websocket.server.ServerEndpointConfig;

//方法目的:在WebSocket握手阶段能够访问并存储HTTP会话，以便后续在WebSocket通信过程中使用HTTP会话中的数据。
public class GetHttpSessionConfig extends ServerEndpointConfig.Configurator {
    //重写继承类ServerEndpointConfig.Configurator中的modifyHandshake方法
    //该方法会在客户端与WebSocket服务器建立连接前被调用。
    //ServerEndpointConfig sec: 这个参数代表了WebSocket服务器端点的配置信息。
    //包含了与特定WebSocket端点关联的所有配置细节，比如客户端连接时使用的路径、处理WebSocket会话的类以及其他自定义属性等。
    //HandshakeRequest request: 这个参数封装了来自客户端的WebSocket握手请求的相关信息。在WebSocket建立连接的过程中，
    // 这个请求包含了客户端的一些元数据，如HTTP头信息、可能的Cookies以及其他与HTTP会话相关的数据。
    //HandshakeResponse response: 这个参数允许开发者修改或添加到将要发送给客户端的握手响应中的信息。
    @Override
    public void modifyHandshake(ServerEndpointConfig sec, HandshakeRequest request, HandshakeResponse response) {
        //从request中获取HttpSession对象
        HttpSession httpSession = (HttpSession) request.getHttpSession();
        //将httpSession对象保存到sec中的UserProperties(存放用户的配置信息等)
        //getUserProperties() 方法返回的是一个 java.util.Map<String, Object> 类型的对象，这个Map用于存储与WebSocket会话相关的用户自定义属性。
        //put 将httpSession为值
        //HttpSession.class.getName() 获取HttpSession.class的类名称,仅仅固定key值相同
        //httpSession 是从 HandshakeRequest 中获取到的实际的HTTP会话对象，代表了客户端当前在HTTP层面的会话状态。
        sec.getUserProperties().put(HttpSession.class.getName(),httpSession);
        //存储为(key:类名,value(http1,http2,http3...))
    }
}