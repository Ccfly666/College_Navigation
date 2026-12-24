package com.lyh.collegenavigation.security;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;

/** Explicit, idempotent offline migration. Never prints credentials or creates backups. */
public class PasswordMigration {
 public static void main(String[] args)throws Exception {
  boolean apply=Arrays.asList(args).contains("--apply");
  Properties properties=new Properties();
  File local=new File(System.getProperty("college.home",System.getProperty("user.dir")),"runtime/config/local.properties");
  if(local.isFile())try(InputStream in=new FileInputStream(local)){properties.load(in);}
  String url=env("SPRING_DATASOURCE_URL",properties.getProperty("DB_URL","jdbc:mysql://127.0.0.1:3306/college_navigation"));
  String username=env("SPRING_DATASOURCE_USERNAME",properties.getProperty("DB_USERNAME","root"));
  String password=env("SPRING_DATASOURCE_PASSWORD",properties.getProperty("DB_PASSWORD",""));
  Class.forName("com.mysql.cj.jdbc.Driver");
  try(Connection connection=DriverManager.getConnection(url,username,password)) {
   // MySQL DDL commits implicitly: widen only, never shrink or replace existing values.
   if(apply)try(Statement ddl=connection.createStatement()){ddl.execute("ALTER TABLE `user` MODIFY COLUMN password VARCHAR(100) NOT NULL");}
   connection.setAutoCommit(false);int total=0,converted=0,hashed=0;
   BCryptPasswordEncoder encoder=new BCryptPasswordEncoder(10);
   try(Statement query=connection.createStatement();ResultSet users=query.executeQuery("SELECT username,password FROM `user` FOR UPDATE");PreparedStatement update=connection.prepareStatement("UPDATE `user` SET password=? WHERE username=? AND password=?")) {
    while(users.next()) {
     total++;String raw=users.getString(2);
     if(Passwords.isHash(raw)){hashed++;continue;}
     if(raw==null||raw.getBytes(StandardCharsets.UTF_8).length>72)throw new IllegalStateException("存在空值或超过BCrypt字节限制的旧密码，已回滚");
     if(apply){String hash=encoder.encode(raw);if(!encoder.matches(raw,hash))throw new IllegalStateException("哈希校验失败，已回滚");update.setString(1,hash);update.setString(2,users.getString(1));update.setString(3,raw);if(update.executeUpdate()!=1)throw new IllegalStateException("并发修改，已回滚");}
     converted++;
    }
    if(apply)connection.commit();else connection.rollback();
    System.out.println("mode="+(apply?"APPLY":"CHECK")+" total="+total+" already_hashed="+hashed+" "+(apply?"migrated":"plaintext")+"="+converted);
   }catch(Exception e){connection.rollback();throw e;}
  }
 }
 private static String env(String name,String fallback){String value=System.getenv(name);return value==null?fallback:value;}
}
