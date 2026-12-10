package com.forestagent.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.context.annotation.Primary;

@Configuration
public class HttpClientConfig {
    @Bean
    @Primary
    public RestClient aiRestClient(@Value("${forest.ai-server-url}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    @Bean
    public RestClient aiWorkRestClient(@Value("${forest.ai-server-url}") String baseUrl) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(100));
        return RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    @Bean(destroyMethod = "shutdownNow")
    public ExecutorService aiWorkExecutor() { return Executors.newVirtualThreadPerTaskExecutor(); }
}
