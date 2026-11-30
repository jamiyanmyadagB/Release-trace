package com.releasetrace.identity;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.http.HttpMethod;
import org.springframework.web.filter.OncePerRequestFilter;

public class PublicRateLimitFilter extends OncePerRequestFilter {
    static final int DEFAULT_CAPACITY_PER_MINUTE = 20;

    private final ConcurrentMap<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final int capacityPerMinute;

    /**
     * @param capacityPerMinute requests allowed per client address per minute for
     *                          each limited public path. Configurable so load tests
     *                          and end-to-end suites can raise it deliberately;
     *                          production keeps the default 20.
     */
    public PublicRateLimitFilter(int capacityPerMinute) {
        this.capacityPerMinute = capacityPerMinute > 0 ? capacityPerMinute : DEFAULT_CAPACITY_PER_MINUTE;
    }

    public PublicRateLimitFilter() {
        this(DEFAULT_CAPACITY_PER_MINUTE);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (isLimitedPublicEndpoint(request)) {
            String requestPath = request.getRequestURI();
            String bucketPath = requestPath.startsWith("/api/v1/feedback/public/")
                    ? "/api/v1/feedback/public" : requestPath;
            String key = request.getRemoteAddr() + ':' + bucketPath;
            Bucket bucket = buckets.computeIfAbsent(key, ignored -> newBucket());
            if (!bucket.tryConsume(1)) {
                response.setStatus(429);
                response.setHeader("Retry-After", "60");
                response.setContentType("application/json");
                response.getWriter().write("{\"error\":\"rate limit exceeded\"}");
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private boolean isLimitedPublicEndpoint(HttpServletRequest request) {
        String path = request.getRequestURI();
        boolean publicFeedback = path.startsWith("/api/v1/feedback/public/")
                && (HttpMethod.GET.matches(request.getMethod()) || HttpMethod.POST.matches(request.getMethod()));
        if (publicFeedback) {
            return true;
        }
        if (!HttpMethod.POST.matches(request.getMethod())) {
            return false;
        }
        return path.equals("/api/v1/auth/register")
                || path.equals("/api/v1/auth/login")
                || path.equals("/api/v1/auth/refresh")
                || path.equals("/api/v1/webhooks/github");
    }

    private Bucket newBucket() {
        Bandwidth limit = Bandwidth.builder()
                .capacity(capacityPerMinute)
                .refillGreedy(capacityPerMinute, Duration.ofMinutes(1))
                .build();
        return Bucket.builder().addLimit(limit).build();
    }
}
