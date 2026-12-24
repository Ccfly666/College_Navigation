package com.lyh.collegenavigation.mq;
import com.lyh.collegenavigation.service.OrderService;
import org.springframework.context.annotation.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
@Configuration
@EnableRabbit
@ConditionalOnProperty(name="backend.rabbit.enabled",havingValue="true")
public class OrderMessaging {
 public static final String WAIT="college.order.wait.v2",CLOSE="college.order.close.v2",EXCHANGE="college.order.close.exchange.v2";
 @Bean public Declarables orderTopology(){DirectExchange exchange=new DirectExchange(EXCHANGE,true,false);Queue wait=QueueBuilder.durable(WAIT).deadLetterExchange(EXCHANGE).deadLetterRoutingKey("close").build();Queue close=QueueBuilder.durable(CLOSE).build();return new Declarables(exchange,wait,close,BindingBuilder.bind(close).to(exchange).with("close"));}
 @Component
 @ConditionalOnProperty(name="backend.rabbit.enabled",havingValue="true")
 public static class Listener {
  private final OrderService orders;
  public Listener(OrderService orders){this.orders=orders;}
  @RabbitListener(queues=CLOSE)
  public void timeout(String number){orders.expire(number);}
 }
}
