package com.starlight.admin.common.interceptor;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.DispatcherType;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.UUID;

/**
 * 给每个请求生成 traceId 写入 MDC（日志格式里通过 %X{traceId} 打印），
 * 同时输出一行 HTTP 访问日志，便于在 ECS 上排查“请求进来了没有、耗时多少、返回什么状态”。
 */
@Slf4j
@Component
public class TraceInterceptor implements HandlerInterceptor {

    public static final String TRACE_ID = "traceId";

    /** 访问日志专用 Logger，对应 logback-spring.xml 中的 ACCESS / access.log */
    private static final Logger ACCESS_LOG = LoggerFactory.getLogger("ACCESS");

    private static final String START_TIME_ATTR = TraceInterceptor.class.getName() + ".startTime";

    private static final int MAX_QUERY_LENGTH = 500;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 错误页转发（/error）不重复生成 traceId / 访问日志，原请求已经记录过
        if (request.getDispatcherType() == DispatcherType.ERROR) {
            return true;
        }
        // 优先取上游网关传入的 traceId，没有就自己生成
        String traceId = request.getHeader(TRACE_ID);
        if (isBlank(traceId)) {
            traceId = request.getHeader("X-Request-Id");
        }
        if (isBlank(traceId)) {
            traceId = UUID.randomUUID().toString().replace("-", "");
        }
        MDC.put(TRACE_ID, traceId);
        response.setHeader(TRACE_ID, traceId);
        request.setAttribute(START_TIME_ATTR, System.nanoTime());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        if (request.getDispatcherType() == DispatcherType.ERROR) {
            return;
        }
        try {
            long costMs = resolveCostMs(request);
            String method = request.getMethod();
            String uri = request.getRequestURI();
            String query = request.getQueryString();
            if (query != null && query.length() > MAX_QUERY_LENGTH) {
                query = query.substring(0, MAX_QUERY_LENGTH) + "...";
            }
            String fullUri = isBlank(query) ? uri : uri + "?" + query;
            String ip = resolveClientIp(request);
            int status = response.getStatus();

            // 健康检查 / 探针调用量大且无业务价值，降到 DEBUG
            boolean probe = uri.endsWith("/ping") || uri.contains("/actuator/");
            if (probe) {
                ACCESS_LOG.debug("{} {} status={} cost={}ms ip={}", method, fullUri, status, costMs, ip);
            } else if (ex != null) {
                ACCESS_LOG.error("{} {} status={} cost={}ms ip={} error={}",
                        method, fullUri, status, costMs, ip, ex.toString(), ex);
            } else if (status >= 500) {
                ACCESS_LOG.error("{} {} status={} cost={}ms ip={}", method, fullUri, status, costMs, ip);
            } else if (status >= 400) {
                ACCESS_LOG.warn("{} {} status={} cost={}ms ip={}", method, fullUri, status, costMs, ip);
            } else if (costMs >= 1000) {
                ACCESS_LOG.warn("{} {} status={} cost={}ms ip={} (slow request)",
                        method, fullUri, status, costMs, ip);
            } else {
                ACCESS_LOG.info("{} {} status={} cost={}ms ip={}", method, fullUri, status, costMs, ip);
            }
        } finally {
            MDC.remove(TRACE_ID);
        }
    }

    private long resolveCostMs(HttpServletRequest request) {
        Object start = request.getAttribute(START_TIME_ATTR);
        if (!(start instanceof Long)) {
            return -1;
        }
        return (System.nanoTime() - (Long) start) / 1_000_000;
    }

    private String resolveClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (!isBlank(ip) && !"unknown".equalsIgnoreCase(ip)) {
            int comma = ip.indexOf(',');
            return comma > 0 ? ip.substring(0, comma).trim() : ip.trim();
        }
        ip = request.getHeader("X-Real-IP");
        if (!isBlank(ip) && !"unknown".equalsIgnoreCase(ip)) {
            return ip.trim();
        }
        return request.getRemoteAddr();
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
