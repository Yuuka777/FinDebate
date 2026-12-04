package com.findebate.common.filter;

import com.findebate.common.constant.TraceConstants;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * 追踪号过滤器，为每个请求准备一个追踪号并写入日志上下文。
 */
@Component
public class TraceIdFilter extends OncePerRequestFilter {

    /**
     * 追踪号长度。
     */
    private static final int TRACE_ID_LENGTH = 8;

    /**
     * 为请求准备追踪号，写入响应头与日志上下文，请求结束后清理。
     *
     * @param request     请求
     * @param response    响应
     * @param filterChain 过滤链
     * @throws ServletException 过滤链处理异常
     * @throws IOException      读写异常
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        //优先沿用上游传入的追踪号
        String traceId = request.getHeader(TraceConstants.TRACE_HEADER);
        if (StringUtils.isBlank(traceId)) {
            traceId = UUID.randomUUID().toString().replace("-", "").substring(0, TRACE_ID_LENGTH);
        }
        //写入日志上下文与响应头
        MDC.put(TraceConstants.TRACE_ID, traceId);
        response.setHeader(TraceConstants.TRACE_HEADER, traceId);
        //请求结束后移除，避免线程复用串号
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(TraceConstants.TRACE_ID);
        }
    }
}
