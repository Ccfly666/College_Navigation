package com.lyh.collegenavigation;
import com.lyh.collegenavigation.mq.OrderMessaging;
import org.springframework.amqp.core.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class OrderTopologyTest {
 @Test void durableDelayQueueRoutesExpiredMessagesToCloseQueue(){Declarables topology=new OrderMessaging().orderTopology();java.util.List<Queue> queues=topology.getDeclarablesByType(Queue.class);assertEquals(2,queues.size());Queue wait=queues.stream().filter(q->q.getName().equals(OrderMessaging.WAIT)).findFirst().get();assertTrue(wait.isDurable());assertEquals(OrderMessaging.EXCHANGE,wait.getArguments().get("x-dead-letter-exchange"));assertEquals("close",wait.getArguments().get("x-dead-letter-routing-key"));assertEquals(1,topology.getDeclarablesByType(Binding.class).size());}
}
