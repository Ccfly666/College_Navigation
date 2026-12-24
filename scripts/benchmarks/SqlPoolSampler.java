import com.sun.tools.attach.VirtualMachine;
import javax.management.*;
import javax.management.remote.*;
import java.io.*;
/** Local JMX observation of the existing Hikari pool; no application endpoint added. */
public class SqlPoolSampler {
 public static void main(String[] args)throws Exception {
  VirtualMachine vm=VirtualMachine.attach(args[0]);String url;
  try{url=vm.startLocalManagementAgent();}finally{vm.detach();}
  try(JMXConnector connector=JMXConnectorFactory.connect(new JMXServiceURL(url));PrintWriter out=new PrintWriter(args[1],"UTF-8")) {
   MBeanServerConnection c=connector.getMBeanServerConnection();ObjectName pool=new ObjectName("com.zaxxer.hikari:type=Pool (SqlPerf)");
   out.println("epoch_ms,active,idle,total,awaiting");long end=System.currentTimeMillis()+Long.parseLong(args[2]);
   while(System.currentTimeMillis()<end){out.println(System.currentTimeMillis()+","+c.getAttribute(pool,"ActiveConnections")+","+c.getAttribute(pool,"IdleConnections")+","+c.getAttribute(pool,"TotalConnections")+","+c.getAttribute(pool,"ThreadsAwaitingConnection"));out.flush();Thread.sleep(100);}
  }
 }
}
