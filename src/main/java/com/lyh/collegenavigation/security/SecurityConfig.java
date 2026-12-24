package com.lyh.collegenavigation.security;

import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.boot.web.servlet.FilterRegistrationBean;

@Configuration
public class SecurityConfig {
    @Bean public org.springframework.security.core.userdetails.UserDetailsService filterOnlyUsers(){return username->{throw new org.springframework.security.core.userdetails.UsernameNotFoundException("使用JWT或登录Session认证");};}
    @Bean public SecurityFilterChain security(HttpSecurity http,AuthenticationFilter auth)throws Exception {
        http.csrf().disable().formLogin().disable().httpBasic().disable().logout().disable().requestCache().disable();
        // Never save Authentication in HttpSession; the filter validates current DB status on every request.
        http.securityContext().securityContextRepository(new org.springframework.security.web.context.NullSecurityContextRepository());
        http.sessionManagement().sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED).sessionFixation().none();
        http.authorizeRequests()
            .antMatchers("/admin_*","/api/admin/**","/end_hive_connect").hasRole("ADMIN")
            .antMatchers("/","/error","/favicon.ico","/CN_Web/**","/data/**","/identify","/signin",
                "/china","/tenYearsTestNumb","/majorrate","/majorselectrate","/newtestscore33","/oldtestscore",
                "/start_select","/getquestiones","/sumbit_questiones","/getmajor_ability","/get_comment","/get_goodcomment","/get_badcomment","/get_naturecomment",
                "/init_emotionmodel","/gethot_job_salary","/get_bookdata","/get_classdata","/api/catalog/**").permitAll()
            .anyRequest().authenticated();
        http.exceptionHandling().authenticationEntryPoint((req,res,e)->AuthenticationFilter.failure(res,401,"请先登录"))
            .accessDeniedHandler((req,res,e)->AuthenticationFilter.failure(res,403,"需要管理员身份"));
        http.addFilterBefore(auth,UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
    @Bean public FilterRegistrationBean<AuthenticationFilter> disableContainerRegistration(AuthenticationFilter auth){FilterRegistrationBean<AuthenticationFilter> registration=new FilterRegistrationBean<>(auth);registration.setEnabled(false);return registration;}
}
