package com.devteria.identity_service.querylog;

import java.time.Clock;
import java.util.List;

import javax.sql.DataSource;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.client.RestClient;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import net.ttddyy.dsproxy.ExecutionInfo;
import net.ttddyy.dsproxy.QueryInfo;
import net.ttddyy.dsproxy.listener.QueryExecutionListener;
import net.ttddyy.dsproxy.support.ProxyDataSource;
import net.ttddyy.dsproxy.support.ProxyDataSourceBuilder;

/**
 * Sends the SQL of each user action (one record per API call) to the log service (log-service/, see its TECHNICAL.md). Only
 * active with {@code app.query-log.enabled: true}; the test configuration turns it off.
 */
@Configuration
@ConditionalOnProperty(prefix = "app.query-log", name = "enabled", havingValue = "true")
public class QueryLogConfig implements WebMvcConfigurer {

    /** Wraps the DataSource; static so it is registered before the DataSource is built. */
    @Bean
    static BeanPostProcessor queryLogDataSourceWrapper(ObjectProvider<QueryCaptureListener> listener) {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                if (bean instanceof DataSource dataSource && !(bean instanceof ProxyDataSource)) {
                    return ProxyDataSourceBuilder.create(dataSource)
                            .name(beanName)
                            .listener(new LazyListener(listener))
                            .build();
                }
                return bean;
            }
        };
    }

    @Bean
    QueryLogBuffer queryLogBuffer(AppQueryLogProperties properties) {
        return new QueryLogBuffer(properties.queueCapacity());
    }

    @Bean
    QueryCaptureListener queryCaptureListener(AppQueryLogProperties properties) {
        return new QueryCaptureListener(properties);
    }

    @Bean
    @ConditionalOnMissingBean
    QueryLogShipper.Sink queryLogSink(RestClient.Builder builder, AppQueryLogProperties properties) {
        return QueryLogShipper.httpSink(builder, properties);
    }

    @Bean(initMethod = "start", destroyMethod = "stop")
    QueryLogShipper queryLogShipper(QueryLogBuffer buffer, AppQueryLogProperties properties, QueryLogShipper.Sink sink,
            Clock clock) {
        return new QueryLogShipper(buffer, properties, sink, clock);
    }

    /** Outermost, so the status is final when the record is sent. */
    @Bean
    FilterRegistrationBean<QueryLogFilter> queryLogFilter(QueryLogBuffer buffer, AppQueryLogProperties properties,
            Clock clock) {
        FilterRegistrationBean<QueryLogFilter> registration = new FilterRegistrationBean<>(
                new QueryLogFilter(buffer, properties, clock));
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registration;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new QueryLogUserInterceptor());
    }

    /** Finds the listener bean on first use, so wrapping the DataSource does not pull other beans in early. */
    private static final class LazyListener implements QueryExecutionListener {
        private final ObjectProvider<QueryCaptureListener> provider;
        private volatile QueryCaptureListener delegate;

        LazyListener(ObjectProvider<QueryCaptureListener> provider) {
            this.provider = provider;
        }

        @Override
        public void beforeQuery(ExecutionInfo execInfo, List<QueryInfo> queryInfoList) {
        }

        @Override
        public void afterQuery(ExecutionInfo execInfo, List<QueryInfo> queryInfoList) {
            QueryCaptureListener listener = delegate;
            if (listener == null) {
                try {
                    listener = provider.getIfAvailable();
                } catch (RuntimeException e) {
                    return; // context still starting or closing
                }
                if (listener == null) {
                    return;
                }
                delegate = listener;
            }
            listener.afterQuery(execInfo, queryInfoList);
        }
    }
}
