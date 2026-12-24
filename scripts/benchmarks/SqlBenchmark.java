import java.sql.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public class SqlBenchmark {
 public static void main(String[] args)throws Exception{
  Properties p=new Properties();Path cfg=Paths.get("runtime/config/local.properties");if(Files.exists(cfg))try(java.io.Reader reader=Files.newBufferedReader(cfg,StandardCharsets.UTF_8)){p.load(reader);}String user=System.getenv().getOrDefault("SPRING_DATASOURCE_USERNAME",p.getProperty("DB_USERNAME","root"));String pass=System.getenv().getOrDefault("SPRING_DATASOURCE_PASSWORD",p.getProperty("DB_PASSWORD",""));
  String url="jdbc:mysql://127.0.0.1:3306/"+args[0]+"?serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true";
  StringBuilder report=new StringBuilder("{\"database\":\""+args[0]+"\",\"warmup\":20,\"samples\":120,\"cases\":[");
  try(Connection connection=DriverManager.getConnection(url,user,pass)){
   List<String> cases=Files.readAllLines(Paths.get(args[1]),StandardCharsets.UTF_8);boolean first=true;
   for(String entry:cases){if(entry.trim().isEmpty())continue;String[] fields=entry.split("\\t",2);String name=fields[0],sql=fields[1];
    try(PreparedStatement statement=connection.prepareStatement(sql)){
     for(int i=0;i<20;i++)run(statement);double[] timings=new double[120];int rows=0;
     for(int i=0;i<120;i++){long start=System.nanoTime();rows=run(statement);timings[i]=(System.nanoTime()-start)/1e6;}
     Arrays.sort(timings);double sum=0;for(double value:timings)sum+=value;
     if(!first)report.append(',');first=false;
     report.append(String.format(Locale.ROOT,"{\"name\":\"%s\",\"rows\":%d,\"mean_ms\":%.5f,\"median_ms\":%.5f,\"p95_ms\":%.5f}",name,rows,sum/timings.length,timings[60],timings[113]));
    }
   }
  }
  report.append("]}");Files.write(Paths.get(args[2]),report.toString().getBytes(StandardCharsets.UTF_8));System.out.println(report);
 }
 static int run(PreparedStatement s)throws SQLException{try(ResultSet rows=s.executeQuery()){int n=0;ResultSetMetaData meta=rows.getMetaData();while(rows.next()){for(int i=1;i<=meta.getColumnCount();i++)rows.getObject(i);n++;}return n;}}
}