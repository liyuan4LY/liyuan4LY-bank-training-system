package com.example.config;

import com.example.filter.JwtAuthenticationTokenFilter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Spring Security核心配置类
 * 
 * 功能:
 * 1. 配置密码加密器(BCrypt)
 * 2. 配置HTTP安全规则(禁用Session、配置公开路径)
 * 3. 配置JWT过滤器
 * 4. 配置权限注解支持
 */
@Configuration
@EnableWebSecurity  // 启用Spring Security Web安全支持
@EnableGlobalMethodSecurity(prePostEnabled = true)  // 启用方法级别的权限注解(@PreAuthorize等)
public class WebSecurityConfig extends WebSecurityConfigurerAdapter {

    @Autowired
    private UserDetailsService userDetailsService;

    @Autowired
    private JwtAuthenticationTokenFilter jwtAuthenticationTokenFilter;

    /**
     * 配置密码加密器
     * 使用BCrypt算法,更安全
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 暴露AuthenticationManager Bean供其他地方使用
     */
    @Bean
    @Override
    public AuthenticationManager authenticationManagerBean() throws Exception {
        return super.authenticationManagerBean();
    }

    /**
     * 配置用户认证管理器
     */
    @Override
    protected void configure(AuthenticationManagerBuilder auth) throws Exception {
        auth.userDetailsService(userDetailsService)
            .passwordEncoder(passwordEncoder());
    }

    /**
     * 配置HTTP安全规则
     */
    @Override
    protected void configure(HttpSecurity http) throws Exception {
        http
            // 关闭CSRF保护(前后端分离项目不需要)
            .csrf().disable()

            // 启用CORS支持，使CorsConfig的CorsFilter在Security之前生效
            .cors()
            .and()
            
            // 配置Session管理:使用无状态Session(前后端分离+JWT不需要Session)
            .sessionManagement()
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            .and()
            
            // 配置URL访问权限
            .authorizeRequests()
                // 公开路径:登录、注册、忘记密码等认证接口
                .antMatchers(
                    "/api/auth/login",
                    "/api/auth/register",
                    "/api/auth/send-code",
                    "/api/auth/reset-password",
                    "/api/auth/logout"
                ).permitAll()
                
                // 其他所有请求都需要认证
                .anyRequest().authenticated()
            .and()
            
            // 添加JWT过滤器,在UsernamePasswordAuthenticationFilter之前执行
            .addFilterBefore(jwtAuthenticationTokenFilter, UsernamePasswordAuthenticationFilter.class);
    }
}
